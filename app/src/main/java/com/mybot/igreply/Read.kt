package com.mybot.igreply

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.concurrent.Executors

/**
 * Optional screen reader, OFF by default.
 *
 * Instagram sometimes never sends the message text at all: a busy group gets one notification
 * that says "10 new messages" and nothing else. No notification API can recover text that was
 * never sent, so the only fallback is to read the chat off the screen while it is open.
 *
 * Rules this file follows, on purpose:
 *  - only the Instagram package is ever touched (see res/xml/accessibility_service_config.xml)
 *  - only text nodes of the open chat are read, nothing else on the screen
 *  - nothing is stored except the message being answered and the reply, in the normal log
 *  - the service does nothing at all unless the in-app switch ("accRead") is on
 */
class Read : AccessibilityService() {

    private val main = Handler(Looper.getMainLooper())
    private val work = Executors.newSingleThreadExecutor()
    private var lastScan = 0L
    private var lastReplyAt = 0L
    private var lastReply = ""
    private var primedConv: String? = null
    private val seen = LinkedHashSet<String>()

    companion object {
        private const val PKG = "com.instagram.android"

        @Volatile
        var inst: Read? = null

        /** The user turned the switch on. */
        fun wanted(c: Context): Boolean = Store.getB(c, "accRead", false)

        /** The system has the service switched on. */
        fun enabled(c: Context): Boolean {
            return try {
                val flat = ComponentName(c, Read::class.java).flattenToString()
                val short = ComponentName(c, Read::class.java).flattenToShortString()
                val on = Settings.Secure.getInt(c.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0) == 1
                val list = Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
                on && list.split(':').any { it.equals(flat, true) || it.equals(short, true) }
            } catch (e: Throwable) {
                false
            }
        }

        /** Reading right now: switch on and the system has it on. */
        fun on(c: Context): Boolean = wanted(c) && enabled(c)
    }

    override fun onServiceConnected() {
        inst = this
        Store.setS(this, "readAt", System.currentTimeMillis().toString())
    }

    override fun onDestroy() {
        if (inst === this) inst = null
        super.onDestroy()
    }

    override fun onInterrupt() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (pkg != PKG) return
        if (!wanted(this)) return
        val now = System.currentTimeMillis()
        if (now - lastScan < 1200L) return
        lastScan = now
        try {
            scan()
        } catch (t: Throwable) {
            Crash.note(this, "read", t)
        }
    }

    // ---------- reading the screen ----------

    private data class Line(val text: String, val top: Int, val left: Int)

    private fun scan() {
        val root = rootInActiveWindow ?: return
        val w = resources.displayMetrics.widthPixels
        val h = resources.displayMetrics.heightPixels
        val lines = ArrayList<Line>()
        collect(root, lines, 0)
        if (lines.isEmpty()) return

        val conv = lines.firstOrNull { it.top < h / 8 && it.text.length in 1..40 }?.text
            ?: Store.getS(this, "readConv", "")
        if (conv.isNotEmpty()) Store.setS(this, "readConv", conv)

        val incoming = lines
            .filter { it.top > h / 8 && it.left < w * 0.45 }
            .map { it.text }
            .distinct()
        if (incoming.isEmpty()) return

        val fresh = ArrayList<String>()
        for (txt in incoming) if (seen.add(conv + "|" + txt.hashCode())) fresh.add(txt)
        while (seen.size > 600) seen.remove(seen.first())

        if (primedConv != conv) {
            // first look at this chat: everything on screen is history, not a new message.
            // The one exception is a command typed straight into the box, which is unambiguous.
            primedConv = conv
            val last = incoming.last()
            if (!last.startsWith("!")) return
            ask(conv, last)
            return
        }
        if (fresh.isEmpty()) return
        val text = fresh.last().trim()
        if (text.isEmpty() || text == lastReply) return
        if (System.currentTimeMillis() - lastReplyAt < 4000L) return
        ask(conv, text)
    }

    private fun collect(n: AccessibilityNodeInfo, out: MutableList<Line>, depth: Int) {
        if (depth > 40) return
        val cls = n.className?.toString().orEmpty()
        if (cls.contains("EditText") || n.isEditable) return
        val t = n.text?.toString()?.trim().orEmpty()
        if (t.isNotEmpty() && t.length <= 1200) {
            val r = Rect()
            n.getBoundsInScreen(r)
            if (r.width() > 0 && r.height() > 0) out.add(Line(t, r.top, r.left))
        }
        for (i in 0 until n.childCount) {
            val ch = try { n.getChild(i) } catch (e: Throwable) { null } ?: continue
            collect(ch, out, depth + 1)
        }
    }

    // ---------- answering ----------

    private fun ask(conv: String, text: String) {
        val who = conv.ifBlank { "Instagram" }
        work.execute {
            try {
                val reply = answer(who, text) ?: return@execute
                lastReply = reply
                lastReplyAt = System.currentTimeMillis()
                Store.addLog(this, LogEntry(lastReplyAt, 0L, who, text, reply, "Screen", false, "SCREEN"))
                main.post { type(reply) }
            } catch (t: Throwable) {
                Crash.note(this, "read", t)
            }
        }
    }

    private fun answer(who: String, text: String): String? {
        val c: Context = this
        if (!Store.getB(c, "enabled", true)) return null
        if (Engine.contactMatch(Store.getS(c, "ignoredGlobal", ""), who)) return null
        if (Engine.contactMatch(Store.getS(c, "muteChats", ""), who)) return null
        val snooze = Store.getS(c, "snoozeUntil", "0").toLongOrNull() ?: 0L
        if (snooze > System.currentTimeMillis()) return null

        val game = try { GameEngine.handle(c, who, text, who) } catch (t: Throwable) { Crash.note(c, "read", t); null }
        if (!game.isNullOrBlank()) return game

        val rules = Store.rules(c)
        if (rules.isNotEmpty()) {
            val r = Engine.candidates(c, rules, text, who, false, false, emptyMap(), false).firstOrNull()
            if (r != null) {
                val rep = Engine.buildReplies(c, r, who, text).firstOrNull()
                if (!rep.isNullOrBlank()) return rep
            }
        }

        if (!Store.getB(c, "aiOn", false)) return null
        if (!Store.getB(c, "replyInd", true)) return null
        if (!Ai.hasKey(c) || !Ai.underLimit(c)) return null
        Ai.bumpDaily(c)
        val res = Ai.chat(c, who, text)
        return if (res.ok && res.text.isNotBlank()) res.text else null
    }

    // ---------- typing the reply into the open chat ----------

    private fun type(reply: String) {
        val root = rootInActiveWindow ?: return
        val edit = findEdit(root, 0) ?: return
        edit.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle()
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, reply)
        var ok = try { edit.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args) } catch (t: Throwable) { false }
        if (!ok) {
            // some Instagram builds refuse ACTION_SET_TEXT: paste instead, the clipboard is ours to set
            try {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("reply", reply))
                edit.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
                ok = edit.performAction(AccessibilityNodeInfo.ACTION_PASTE)
            } catch (t: Throwable) {
                Crash.note(this, "read", t)
            }
        }
        if (!ok) return
        main.postDelayed({ clickSend() }, 450L)
    }

    private fun findEdit(n: AccessibilityNodeInfo, depth: Int): AccessibilityNodeInfo? {
        if (depth > 40) return null
        val cls = n.className?.toString().orEmpty()
        if (cls.contains("EditText") || n.isEditable) return n
        for (i in 0 until n.childCount) {
            val ch = try { n.getChild(i) } catch (e: Throwable) { null } ?: continue
            findEdit(ch, depth + 1)?.let { return it }
        }
        return null
    }

    private fun clickSend() {
        val root = rootInActiveWindow ?: return
        val h = resources.displayMetrics.heightPixels
        val w = resources.displayMetrics.widthPixels
        val found = findSend(root, 0, w, h) ?: return
        try { found.performAction(AccessibilityNodeInfo.ACTION_CLICK) } catch (t: Throwable) { Crash.note(this, "read", t) }
    }

    private val sendWords = setOf("send", "إرسال", "ارسال", "send message", "إرسال الرسالة")

    private fun findSend(n: AccessibilityNodeInfo, depth: Int, w: Int, h: Int): AccessibilityNodeInfo? {
        if (depth > 40) return null
        val label = (n.contentDescription?.toString() ?: n.text?.toString()).orEmpty().trim().lowercase()
        val r = Rect()
        n.getBoundsInScreen(r)
        // the send button sits in the bottom strip of the chat, on the right
        val nearComposer = r.top > h * 0.78 && r.left > w * 0.72
        if (n.isClickable && ((label.isNotEmpty() && label in sendWords) || nearComposer)) return n
        for (i in 0 until n.childCount) {
            val ch = try { n.getChild(i) } catch (e: Throwable) { null } ?: continue
            findSend(ch, depth + 1, w, h)?.let { return it }
        }
        return null
    }
}
