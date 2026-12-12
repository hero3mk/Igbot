package com.mybot.igreply

import android.app.Notification
import android.app.Person
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.random.Random

class ReplyService : NotificationListenerService() {

    private val handler = Handler(Looper.getMainLooper())
    /** All the thinking (rules, games, storage) runs here so a burst of notifications never blocks the listener. */
    private val work = Executors.newSingleThreadExecutor()
    private val aiExec = Executors.newSingleThreadExecutor()

    private val lastTrig = ConcurrentHashMap<String, Long>()
    private val pending = ConcurrentHashMap<String, MutableList<Runnable>>()
    private val pausedUntil = ConcurrentHashMap<String, Long>()
    private val recentSent = ConcurrentHashMap<String, Long>()
    private val aiLast = ConcurrentHashMap<String, Long>()
    /** One set for every notification: a group summary repeats messages its children already carried. */
    private val seenStamps = LinkedHashSet<String>()   // work thread only

    override fun onCreate() {
        super.onCreate()
        if (Sign.refused(this)) { stopSelf(); return }
        Sec.migrate(this)
    }

    override fun onListenerConnected() {
        inst = this
        if (Store.getB(this, "bridgeOn", false)) BridgeService.start(this)
        Store.setS(this, "listenerAt", System.currentTimeMillis().toString())
    }

    override fun onDestroy() {
        if (inst === this) inst = null
        super.onDestroy()
    }

    companion object {
        /** The live listener, so the checkup screen can read Instagram's notification channels. */
        @Volatile var inst: ReplyService? = null
    }

    override fun onListenerDisconnected() {
        Store.setS(this, "listenerAt", "0")
        try {
            requestRebind(ComponentName(this, ReplyService::class.java))
        } catch (e: Exception) { }
    }

    private data class Msg(val sender: String, val text: String, val stamp: Long)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != "com.instagram.android") return
        val n = sbn.notification
        val summary = n.flags and Notification.FLAG_GROUP_SUMMARY != 0
        val ex = n.extras
        val rawTitle = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val title = cleanTitle(rawTitle)
        val isGroup = summary || ex.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false) ||
            !ex.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE).isNullOrBlank()
        val msgs = readMessages(ex, title, n.`when`)
        val action = n.actions?.firstOrNull { it.remoteInputs?.isNotEmpty() == true }
        Store.noteSeen(this, when { msgs.isNotEmpty() -> "parsed"; summary -> "summary"; else -> "no_text" },
            rawTitle, action != null, msgs.size)
        Store.noteSeenEx(this, rawTitle, summary, msgs.size, action != null,
            ex.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty())
        if (msgs.isEmpty()) {
            // a busy group only sent us a counter: look at the other live notifications of the same group
            if (summary) work.execute { sweepGroup(sbn) } else if (action != null) work.execute { groupHint(title, action) }
            return
        }
        Store.noteNotification(this, action != null, isGroup, title)
        if (!Store.getB(this, "enabled", true)) return
        // the listener callback must return fast: hand everything to the worker
        work.execute { handle(sbn.key, title, msgs, isGroup, action, chatIdOf(n)) }
    }

    /** "10 new messages", "٣ رسائل جديدة": Instagram's counter, not something anyone said. */
    private val counterText = Regex("^\\s*[0-9٠-٩]+\\s*(new\\s+messages?|رسائل جديدة|رسالة جديدة|رسائل)\\s*$", RegexOption.IGNORE_CASE)
    /** "Youssef and others", "يوسف وآخرين": the notification title of a busy group, not a person. */
    private val othersTitle = Regex("\\s*(and\\s+([0-9]+\\s+)?others|و\\s*آخرين|وآخرين|و\\s*[0-9٠-٩]+\\s*آخرين)\\s*$", RegexOption.IGNORE_CASE)

    private fun cleanTitle(raw: String): String = othersTitle.replace(raw, "").trim()

    /**
     * Instagram can bundle several messages of a busy chat into one notification.
     * In a big group it sometimes sends only a counter ("10 new messages") with no text at all:
     * then there is nothing to answer, and we record that instead of treating it as a message.
     */
    private fun readMessages(ex: Bundle, title: String, whenMs: Long): List<Msg> {
        val out = ArrayList<Msg>()
        // MessagingStyle keeps older turns in the historic array; they are context, not new messages
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            readBundle(ex.getParcelableArray(Notification.EXTRA_HISTORIC_MESSAGES), title, whenMs, out)
        }
        val arr = ex.getParcelableArray(Notification.EXTRA_MESSAGES)
        if (arr != null) {
            for (p in arr) {
                val b = p as? Bundle ?: continue
                val txt = b.getCharSequence("text")?.toString()?.trim().orEmpty()
                if (txt.isEmpty() || counterText.matches(txt)) continue
                out.add(Msg(senderName(b) ?: title, txt, b.getLong("time", whenMs)))
            }
        }
        if (out.isEmpty()) {
            val txt = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            if (txt.isNotEmpty() && !counterText.matches(txt)) out.add(Msg(title, txt, whenMs))
        }
        return out.sortedBy { it.stamp }
    }

    private fun readBundle(arr: Array<android.os.Parcelable>?, title: String, whenMs: Long, out: MutableList<Msg>) {
        if (arr == null) return
        for (p in arr) {
            val b = p as? Bundle ?: continue
            val txt = b.getCharSequence("text")?.toString()?.trim().orEmpty()
            if (txt.isEmpty() || counterText.matches(txt)) continue
            out.add(Msg(senderName(b) ?: title, txt, b.getLong("time", whenMs)))
        }
    }

    /**
     * The conversation id Android was given for this notification, or null.
     *
     * A StatusBarNotification key identifies one posting of one notification and changes as the
     * notification is replaced, so it is not a chat. The documented conversation-scoped value is
     * the shortcut id of the long-lived conversation shortcut, from API 29. Instagram may not set
     * one; when it does not, the game path refuses to run rather than guess.
     */
    private fun chatIdOf(n: Notification): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) n.shortcutId?.trim()?.takeIf { it.isNotEmpty() } else null

    private fun senderName(b: Bundle): String? {
        b.getCharSequence("sender")?.toString()?.trim()?.let { if (it.isNotEmpty()) return it }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val person = b.getParcelable("sender_person") as? Person
                person?.name?.toString()?.trim()?.let { if (it.isNotEmpty()) return it }
            } catch (e: Exception) { }
        }
        return null
    }

    /**
     * Instagram groups every chat under one group key and posts a child notification per message.
     * When the summary carries no text, the children usually still hold it, so read them straight
     * from the system instead of waiting for their own callbacks.
     */
    private fun sweepGroup(sbn: StatusBarNotification) {
        val gk = sbn.groupKey ?: return
        val live = try { activeNotifications } catch (e: Throwable) { null } ?: return
        for (child in live) {
            if (child.packageName != sbn.packageName || child.groupKey != gk || child.key == sbn.key) continue
            val cn = child.notification
            val ct = cleanTitle(cn.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty())
            val msgs = readMessages(cn.extras, ct, cn.`when`)
            if (msgs.isEmpty()) continue
            val act = cn.actions?.firstOrNull { it.remoteInputs?.isNotEmpty() == true }
            handle(child.key, ct, msgs, true, act, chatIdOf(cn))
        }
    }

    /** Optional: one short line telling the group why the bot cannot answer there. Off by default. */
    private fun groupHint(title: String, action: Notification.Action) {
        if (!Store.getB(this, "groupHint", false)) return
        val k = "hint|" + title.lowercase()
        val now = System.currentTimeMillis()
        if (now - (pausedUntil[k] ?: 0L) < 6 * 3600_000L) return
        pausedUntil[k] = now
        val msg = BotLoc.tApp(this, "الجروب كبير وإنستجرام بيبعتلي عدد الرسايل بس من غير نصها، فمش قادر أرد هنا. اكتبوا الأمر في الخاص وأنا أرد.",
            "This group is busy and Instagram only sends me a message count, so I cannot answer here. Send the command in a direct message.")
        schedule(action, msg, "system", "", "Group hint", "hint", now, 300L, true)
    }

    private fun handle(key: String, title: String, msgs: List<Msg>, isGroup: Boolean, action: Notification.Action?, chatId: String?) {
        val set = seenStamps
        val nowMs = System.currentTimeMillis()
        val fresh = msgs.filter {
            val at = if (it.stamp <= 0L) nowMs else it.stamp
            nowMs - at < 180_000L && set.add(it.sender + "|" + it.stamp + "|" + it.text.hashCode())
        }
        while (set.size > 400) set.remove(set.first())
        if (fresh.isEmpty()) return
        if (isGroup) Users.noteGroup(this, title)
        if (action == null) Store.bumpMany(this, "notifNoAction", "notifNoAction_" + Store.today())
        // a flood in a big group can carry a long bundle; answer the newest few and drop the stale ones
        fresh.takeLast(3).forEach { m ->
            val (who, what) = if (isGroup) splitGroup(m.sender, m.text, title) else (m.sender to m.text)
            val player = who.ifBlank { "Unknown" }
            // remember the name this person shows in the chat, so the leaderboard can show it next to the username
            Users.noteName(this, Users.key(this, player), player)
            process(player, what, isGroup, action, if (isGroup) title.ifBlank { who } else who, chatId)
        }
    }

    /** In a group Instagram often writes "Name: message" into the text; recover the real sender from it. */
    private fun splitGroup(sender: String, text: String, title: String): Pair<String, String> {
        if (sender != title) return sender to text
        val i = text.indexOf(": ")
        if (i in 1..40) {
            val name = text.substring(0, i).trim()
            if (name.isNotEmpty() && name.count { it == ' ' } <= 3) return name to text.substring(i + 2).trim()
        }
        return sender to text
    }

    /** Snooze and quiet hours: nothing is answered while either one is on. */
    private fun pausedNow(): Boolean {
        val now = System.currentTimeMillis()
        val snooze = Store.getS(this, "snoozeUntil", "0").toLongOrNull() ?: 0L
        if (snooze > now) return true
        if (!Store.getB(this, "quietOn", false)) return false
        val from = Store.getI(this, "quietFrom", 23 * 60)
        val to = Store.getI(this, "quietTo", 7 * 60)
        val cal = java.util.Calendar.getInstance()
        val m = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
        return if (from <= to) m >= from && m < to else m >= from || m < to
    }

    /** Reply speed setting: 0 fast, 1 normal, 2 relaxed. */
    private fun speedFactor(): Double = when (Store.getI(this, "speed", 1)) { 0 -> 0.5; 2 -> 2.0; else -> 1.0 }

    private fun delayOf(r: Rule): Int =
        if (r.maxDelay > r.minDelay) Random.nextInt(r.minDelay, r.maxDelay + 1) else r.minDelay

    private fun process(sender: String, text: String, isGroup: Boolean, action: Notification.Action?, conv: String, chatId: String?) {
        Store.noteIncoming(this, sender)
        val isNew = !Store.seenHas(this, sender)
        Store.seenAdd(this, sender)
        if (Engine.contactMatch(Store.getS(this, "ignoredGlobal", ""), sender)) return
        if (pausedNow()) return
        if (Engine.contactMatch(Store.getS(this, "muteChats", ""), sender) ||
            Engine.contactMatch(Store.getS(this, "muteChats", ""), conv)) return

        val now = System.currentTimeMillis()
        recentSent.entries.removeAll { now - it.value > 300_000L }

        // never answer our own replies
        val sentAt = recentSent["$sender|$text"]
        if (sentAt != null && now - sentAt < 120_000L) return

        // Explicit mini-game commands are handled before ordinary auto-reply rules.
        // a notification carries the name shown in the chat and no sender id; the conversation id
        // is Android's shortcut id for the chat, which is not the notification key
        val gameReply = try { GameEngine.handle(this, sender, text, conv, chatId) }
            catch (e: Throwable) { Crash.note(this, "reply", e); null }
        if (gameReply != null) {
            if (action == null) {
                Store.addLog(this, LogEntry(now, 0L, sender, text, gameReply, "Games", false, "NO_REPLY_ACTION"))
                Store.incResult(this, false, "games")
            } else {
                schedule(action, gameReply, sender, text, "Games", "games", now, 200L, isGroup)
            }
            return
        }
        val rules = Store.rules(this)
        val first = Engine.candidates(this, rules, text, sender, isGroup, isNew, lastTrig, false)
            .firstOrNull { (pausedUntil["$sender|${it.id}"] ?: 0L) <= now }
            ?: run {
                // say so instead of staying silent: an empty rules list is the usual reason
                Store.addLog(this, LogEntry(now, 0L, sender, text, "", if (rules.isEmpty()) "No rules" else "No match", false, "NO_RULE"))
                Store.incResult(this, false, "norule")
                aiFallback(sender, text, isGroup, action, now); return
            }
        val firstReplies = Engine.buildReplies(this, first, sender, text)
        if (firstReplies.isEmpty()) return

        if (action == null) {
            val label = first.name.ifBlank { first.keywords.take(20) }
            Store.addLog(this, LogEntry(now, 0L, sender, text, firstReplies.first(), label, false, "NO_REPLY_ACTION"))
            Store.incResult(this, false, first.id)
            return
        }

        if (first.cancelOthers) {
            val list = pending[sender]
            if (list != null) synchronized(list) { list.forEach { handler.removeCallbacks(it) }; list.clear() }
        }
        lastTrig[sender] = now
        if (first.pauseOn) pausedUntil["$sender|${first.id}"] = now + first.pauseSec * 1000L

        // run the rule, then follow "go to rule" links (max 8 rules, no loops)
        val byId = rules.associateBy { it.id }
        val visited = HashSet<String>()
        var cur: Rule? = first
        var t = (delayOf(first) * 1000.0 * speedFactor()).toLong()
        while (cur != null && visited.size < 8 && visited.add(cur.id)) {
            val rule: Rule = cur
            val label = rule.name.ifBlank { rule.keywords.take(20) }
            val rs = if (rule === first) firstReplies else Engine.buildReplies(this, rule, sender, text)
            rs.forEachIndexed { i, rep ->
                schedule(action, rep, sender, text, label, rule.id, now, t + i * 900L, isGroup)
            }
            t += (rs.size * 900L * speedFactor()).toLong()
            val next = if (rule.gotoRule.isNotEmpty()) byId[rule.gotoRule] else null
            cur = if (next != null && next.enabled) next else null
            if (cur != null) t += (delayOf(cur) * 1000.0 * speedFactor()).toLong()
        }
    }

    // no rule matched: let the AI answer (if enabled)
    private fun aiFallback(sender: String, text: String, isGroup: Boolean, action: Notification.Action?, now: Long) {
        if (!Store.getB(this, "aiOn", false)) return
        if (isGroup && !Store.getB(this, "replyGrp", true)) return
        if (!isGroup && !Store.getB(this, "replyInd", true)) return
        if (action == null) {
            Store.addLog(this, LogEntry(now, 0L, sender, text, "", "AI", false, "NO_REPLY_ACTION"))
            Store.incResult(this, false, "ai")
            return
        }
        if (!Ai.hasKey(this)) {
            Store.addLog(this, LogEntry(now, 0L, sender, text, "", "AI", false, "AI_NO_KEY"))
            return
        }
        if (!Ai.underLimit(this)) {
            Store.addLog(this, LogEntry(now, 0L, sender, text, "", "AI", false, "AI_LIMIT"))
            return
        }
        val prev = aiLast[sender] ?: 0L
        if (now - prev < 3000L) return
        aiLast[sender] = now
        Ai.bumpDaily(this)
        aiExec.execute {
            val res = Ai.chat(this, sender, text)
            if (res.ok) {
                val delayMs = Store.getI(this, "aiDelay", 2).coerceIn(0, 120) * 1000L
                schedule(action, res.text, sender, text, "AI", "ai", now, delayMs, isGroup)
            } else {
                Store.addLog(this, LogEntry(now, 0L, sender, text, "", "AI", false, res.error))
                Store.incResult(this, false, "ai")
            }
        }
    }

    private fun schedule(
        action: Notification.Action, reply: String, sender: String, incoming: String,
        label: String, ruleId: String, recvAt: Long, afterMs: Long, isGroup: Boolean
    ) {
        // every reply leaves through here, so one wrap keeps commands LTR inside Arabic text
        val safe = bidiFix(reply)
        val run = Runnable { send(action, safe, sender, incoming, label, ruleId, recvAt, isGroup) }
        pending.getOrPut(sender) { mutableListOf() }.let { list -> synchronized(list) { list.add(run) } }
        handler.postDelayed({ work.execute(run) }, afterMs)
    }

    private fun send(
        action: Notification.Action, reply: String, sender: String, incoming: String,
        label: String, ruleId: String, recvAt: Long, isGroup: Boolean
    ) {
        try {
            val inputs = action.remoteInputs ?: throw IllegalStateException("NO_REPLY_ACTION")
            val intent = Intent()
            val bundle = Bundle()
            inputs.forEach { bundle.putCharSequence(it.resultKey, reply) }
            RemoteInput.addResultsToIntent(inputs, intent, bundle)
            recentSent["$sender|$reply"] = System.currentTimeMillis()
            action.actionIntent.send(this, 0, intent)
            Store.addLog(this, LogEntry(recvAt, System.currentTimeMillis(), sender, incoming, reply, label, true, ""))
            Store.incResult(this, true, ruleId)
            Store.incSent(this, sender, isGroup)
        } catch (e: Exception) {
            Store.addLog(this, LogEntry(recvAt, 0L, sender, incoming, reply, label, false, e.message ?: "ERROR"))
            Store.incResult(this, false, ruleId)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        work.execute { seenStamps.remove(sbn.key) }
    }
}
