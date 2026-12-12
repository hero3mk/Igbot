package com.mybot.igreply

import android.content.Context

/**
 * One place where an incoming message becomes a reply, whatever brought it in:
 * a notification, the screen reader, or the direct bridge from Termux.
 *
 * Kept free of side effects on purpose: the caller logs and sends.
 */
object Pipe {

    fun answer(c: Context, who: String, text: String, conv: String, isGroup: Boolean, chatId: String? = null): String? {
        if (!Store.getB(c, "enabled", true)) return null
        if (Engine.contactMatch(Store.getS(c, "ignoredGlobal", ""), who)) return null
        if (Engine.contactMatch(Store.getS(c, "muteChats", ""), who)) return null
        if (Engine.contactMatch(Store.getS(c, "muteChats", ""), conv)) return null
        val snooze = Store.getS(c, "snoozeUntil", "0").toLongOrNull() ?: 0L
        if (snooze > System.currentTimeMillis()) return null

        val game = try {
            GameEngine.handle(c, who, text, conv, chatId)
        } catch (t: Throwable) {
            Crash.note(c, "pipe", t); null
        }
        if (!game.isNullOrBlank()) return game

        val rules = Store.rules(c)
        if (rules.isNotEmpty()) {
            val r = try {
                Engine.candidates(c, rules, text, who, isGroup, false, emptyMap(), false).firstOrNull()
            } catch (t: Throwable) {
                Crash.note(c, "pipe", t); null
            }
            if (r != null) {
                val rep = try { Engine.buildReplies(c, r, who, text).firstOrNull() } catch (t: Throwable) { null }
                if (!rep.isNullOrBlank()) return rep
            }
        }

        if (!Store.getB(c, "aiOn", false)) return null
        if (isGroup && !Store.getB(c, "replyGrp", true)) return null
        if (!isGroup && !Store.getB(c, "replyInd", true)) return null
        if (!Ai.hasKey(c) || !Ai.underLimit(c)) return null
        Ai.bumpDaily(c)
        val res = try { Ai.chat(c, who, text) } catch (t: Throwable) { Crash.note(c, "pipe", t); null }
        return if (res != null && res.ok && res.text.isNotBlank()) res.text else null
    }
}
