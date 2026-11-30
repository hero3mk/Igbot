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
import kotlin.random.Random

class ReplyService : NotificationListenerService() {

    private val handler = Handler(Looper.getMainLooper())
    private val lastHandled = HashMap<String, String>()
    private val lastTrig = HashMap<String, Long>()
    private val pending = HashMap<String, MutableList<Runnable>>()
    private val pausedUntil = HashMap<String, Long>()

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
        if (lastHandled[sbn.key] == text) return
        lastHandled[sbn.key] = text

        process(sender, text, ex.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false), action)
    }

    private fun process(sender: String, text: String, isGroup: Boolean, action: Notification.Action?) {
        Store.incRecv(this)
        val isNew = !Store.seenHas(this, sender)
        Store.seenAdd(this, sender)
        if (Engine.contactMatch(Store.getS(this, "ignoredGlobal", ""), sender)) return

        val now = System.currentTimeMillis()
        val rule = Engine.candidates(this, Store.rules(this), text, sender, isGroup, isNew, lastTrig, false)
            .firstOrNull { (pausedUntil["$sender|${it.id}"] ?: 0L) <= now } ?: return
        val label = rule.name.ifBlank { rule.keywords.take(20) }
        val replies = Engine.buildReplies(this, rule, sender)
        if (replies.isEmpty()) return

        if (action == null) {
            Store.addLog(this, LogEntry(now, 0L, sender, text, replies.first(), label, false, "NO_REPLY_ACTION"))
            Store.incResult(this, false, rule.id)
            return
        }

        if (rule.cancelOthers) {
            pending[sender]?.forEach { handler.removeCallbacks(it) }
            pending[sender]?.clear()
        }
        lastTrig[sender] = now
        if (rule.pauseOn) pausedUntil["$sender|${rule.id}"] = now + rule.pauseSec * 1000L

        val d = if (rule.maxDelay > rule.minDelay) Random.nextInt(rule.minDelay, rule.maxDelay + 1) else rule.minDelay
        replies.forEachIndexed { i, rep ->
            val run = Runnable { send(action, rep, sender, text, label, rule.id, now) }
            pending.getOrPut(sender) { mutableListOf() }.add(run)
            handler.postDelayed(run, d * 1000L + i * 1500L)
        }
    }

    private fun send(
        action: Notification.Action, reply: String, sender: String, incoming: String,
        label: String, ruleId: String, recvAt: Long
    ) {
        try {
            val inputs = action.remoteInputs ?: throw IllegalStateException("NO_REPLY_ACTION")
            val intent = Intent()
            val bundle = Bundle()
            inputs.forEach { bundle.putCharSequence(it.resultKey, reply) }
            RemoteInput.addResultsToIntent(inputs, intent, bundle)
            action.actionIntent.send(this, 0, intent)
            Store.addLog(this, LogEntry(recvAt, System.currentTimeMillis(), sender, incoming, reply, label, true, ""))
            Store.incResult(this, true, ruleId)
        } catch (e: Exception) {
            Store.addLog(this, LogEntry(recvAt, 0L, sender, incoming, reply, label, false, e.message ?: "ERROR"))
            Store.incResult(this, false, ruleId)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        lastHandled.remove(sbn.key)
    }
}
