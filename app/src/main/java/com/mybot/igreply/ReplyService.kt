package com.mybot.igreply

import android.app.Notification
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.Executors
import kotlin.random.Random

class ReplyService : NotificationListenerService() {

    private val handler = Handler(Looper.getMainLooper())
    private val lastHandled = HashMap<String, String>()
    private val lastTrig = HashMap<String, Long>()
    private val pending = HashMap<String, MutableList<Runnable>>()
    private val pausedUntil = HashMap<String, Long>()
    private val recentSent = HashMap<String, Long>()
    private val aiLast = HashMap<String, Long>()
    private val aiExec = Executors.newSingleThreadExecutor()

    override fun onListenerDisconnected() {
        try {
            requestRebind(ComponentName(this, ReplyService::class.java))
        } catch (e: Exception) { }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != "com.instagram.android") return
        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val ex = n.extras
        val sender = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
        var text = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        if (text.isNullOrBlank()) {
            val last = ex.getParcelableArray(Notification.EXTRA_MESSAGES)?.lastOrNull() as? Bundle
            text = last?.getCharSequence("text")?.toString()
        }
        if (text.isNullOrBlank()) return

        val action = n.actions?.firstOrNull { it.remoteInputs?.isNotEmpty() == true }
        Store.setS(this, "lastNotif", System.currentTimeMillis().toString())
        Store.setB(this, "replyable", action != null)

        if (!Store.getB(this, "enabled", true)) return

        // the same message may be posted several times; a new message has a new timestamp
        val stamp = text + "|" + n.`when`
        if (lastHandled[sbn.key] == stamp) return
        lastHandled[sbn.key] = stamp

        // never answer our own replies
        val sentAt = recentSent["$sender|$text"]
        if (sentAt != null && System.currentTimeMillis() - sentAt < 120_000L) return

        process(sender, text, ex.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false), action)
    }

    private fun delayOf(r: Rule): Int =
        if (r.maxDelay > r.minDelay) Random.nextInt(r.minDelay, r.maxDelay + 1) else r.minDelay

    private fun process(sender: String, text: String, isGroup: Boolean, action: Notification.Action?) {
        Store.incRecv(this)
        Store.bump(this, "rc_$sender")
        val isNew = !Store.seenHas(this, sender)
        Store.seenAdd(this, sender)
        if (Engine.contactMatch(Store.getS(this, "ignoredGlobal", ""), sender)) return

        val now = System.currentTimeMillis()
        recentSent.entries.removeAll { now - it.value > 300_000L }

        // Explicit mini-game commands are handled before ordinary auto-reply rules.
        val gameReply = GameEngine.handle(this, sender, text)
        if (gameReply != null) {
            if (action == null) {
                Store.addLog(this, LogEntry(now, 0L, sender, text, gameReply, "Games", false, "NO_REPLY_ACTION"))
                Store.incResult(this, false, "games")
            } else {
                schedule(action, gameReply, sender, text, "Games", "games", now, 700L, isGroup)
            }
            return
        }

        val rules = Store.rules(this)
        val first = Engine.candidates(this, rules, text, sender, isGroup, isNew, lastTrig, false)
            .firstOrNull { (pausedUntil["$sender|${it.id}"] ?: 0L) <= now }
            ?: run { aiFallback(sender, text, isGroup, action, now); return }
        val firstReplies = Engine.buildReplies(this, first, sender, text)
        if (firstReplies.isEmpty()) return

        if (action == null) {
            val label = first.name.ifBlank { first.keywords.take(20) }
            Store.addLog(this, LogEntry(now, 0L, sender, text, firstReplies.first(), label, false, "NO_REPLY_ACTION"))
            Store.incResult(this, false, first.id)
            return
        }

        if (first.cancelOthers) {
            pending[sender]?.forEach { handler.removeCallbacks(it) }
            pending[sender]?.clear()
        }
        lastTrig[sender] = now
        if (first.pauseOn) pausedUntil["$sender|${first.id}"] = now + first.pauseSec * 1000L

        // run the rule, then follow "go to rule" links (max 8 rules, no loops)
        val byId = rules.associateBy { it.id }
        val visited = HashSet<String>()
        var cur: Rule? = first
        var t = delayOf(first) * 1000L
        while (cur != null && visited.size < 8 && visited.add(cur.id)) {
            val rule: Rule = cur
            val label = rule.name.ifBlank { rule.keywords.take(20) }
            val rs = if (rule === first) firstReplies else Engine.buildReplies(this, rule, sender, text)
            rs.forEachIndexed { i, rep ->
                schedule(action, rep, sender, text, label, rule.id, now, t + i * 1500L, isGroup)
            }
            t += rs.size * 1500L
            val next = if (rule.gotoRule.isNotEmpty()) byId[rule.gotoRule] else null
            cur = if (next != null && next.enabled) next else null
            if (cur != null) t += delayOf(cur) * 1000L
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
            handler.post {
                if (res.ok) {
                    val delayMs = Store.getI(this, "aiDelay", 2).coerceIn(0, 120) * 1000L
                    schedule(action, res.text, sender, text, "AI", "ai", now, delayMs, isGroup)
                } else {
                    Store.addLog(this, LogEntry(now, 0L, sender, text, "", "AI", false, res.error))
                    Store.incResult(this, false, "ai")
                }
            }
        }
    }

    private fun schedule(
        action: Notification.Action, reply: String, sender: String, incoming: String,
        label: String, ruleId: String, recvAt: Long, afterMs: Long, isGroup: Boolean
    ) {
        val run = Runnable { send(action, reply, sender, incoming, label, ruleId, recvAt, isGroup) }
        pending.getOrPut(sender) { mutableListOf() }.add(run)
        handler.postDelayed(run, afterMs)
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
        lastHandled.remove(sbn.key)
    }
}
