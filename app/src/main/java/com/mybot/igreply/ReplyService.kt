package com.mybot.igreply

import android.app.Notification
import android.app.RemoteInput
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class ReplyService : NotificationListenerService() {

    private val handler = Handler(Looper.getMainLooper())
    private val lastHandled = HashMap<String, String>()
    private val lastReplyAt = HashMap<String, Long>()

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!Store.enabled(this)) return
        if (sbn.packageName != "com.instagram.android") return

        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val extras = n.extras

        if (Store.ignoreGroups(this) && extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)) return

        val sender = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
        var text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        if (text.isNullOrBlank()) {
            val msgs = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            val last = msgs?.lastOrNull() as? Bundle
            text = last?.getCharSequence("text")?.toString()
        }
        if (text.isNullOrBlank()) return

        if (lastHandled[sbn.key] == text) return
        lastHandled[sbn.key] = text

        val action = n.actions?.firstOrNull { it.remoteInputs?.isNotEmpty() == true } ?: return
        val reply = findReply(text) ?: return

        val cool = Store.cooldownMin(this) * 60_000L
        val now = System.currentTimeMillis()
        if (cool > 0 && now - (lastReplyAt[sender] ?: 0L) < cool) return
        lastReplyAt[sender] = now

        handler.postDelayed({ send(action, reply, sender, text) }, Store.delaySec(this) * 1000L)
    }

    private fun findReply(msg: String): String? {
        val m = msg.trim().lowercase()
        for (r in Store.rules(this)) {
            if (!r.enabled) continue
            val words = r.keywords.split(",", "،", "\n").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
            val hit = words.any { w ->
                w == "*" || if (r.exact) m == w else m.contains(w)
            }
            if (hit) return r.reply
        }
        return Store.defaultReply(this).ifBlank { null }
    }

    private fun send(action: Notification.Action, reply: String, sender: String, incoming: String) {
        try {
            val inputs = action.remoteInputs ?: return
            val intent = Intent()
            val bundle = Bundle()
            inputs.forEach { bundle.putCharSequence(it.resultKey, reply) }
            RemoteInput.addResultsToIntent(inputs, intent, bundle)
            action.actionIntent.send(this, 0, intent)
            Store.addLog(this, "$sender: «$incoming» ← «$reply»")
        } catch (e: Exception) {
            Store.addLog(this, "فشل الرد على $sender: ${e.message}")
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        lastHandled.remove(sbn.key)
    }
}
