package com.mybot.igreply

import android.content.Context

/**
 * The language the bot answers in. Each chat picks its own, so an Arabic group and an
 * English one can live side by side; a direct chat uses the same setting.
 */
object Lang {
    /** Set by GameEngine before a message is handled: the chat this reply belongs to. */
    @Volatile var conv: String? = null

    fun code(c: Context): String {
        val k = conv
        if (k != null && k.isNotBlank()) {
            val v = Store.getS(c, "lang_" + k.trim().lowercase(), "")
            if (v.isNotBlank()) return v
        }
        return Store.getS(c, "lang", "ar")
    }

    private fun t(c: Context, ar: String, en: String) = BotLoc.t(c, ar, en)
    private fun tf(c: Context, ar: String, en: String, vararg a: Any) = BotLoc.f(c, ar, en, *a)

    fun isCmd(cmd: String) = cmd == "!lang" || cmd == "!language" || cmd == "!لغه" || cmd == "!لغة"

    fun handle(c: Context, conv: String, message: String): String? {
        val text = message.trim()
        val cmd = text.split(Regex("\\s+")).first().lowercase()
        if (!isCmd(cmd)) return null
        val arg = text.substringAfter(" ", "").trim().lowercase()
        when (arg) {
            "ar", "arabic", "عربي", "عربية" -> { Store.setS(c, "lang_" + conv.trim().lowercase(), "ar"); return "تمام، من هنا ورايح برد بالعربي في الشات ده. 🤍" }
            "en", "english", "انجليزي", "إنجليزي" -> { Store.setS(c, "lang_" + conv.trim().lowercase(), "en"); return "Done. I will answer in English in this chat from now on." }
        }
        val cur = code(c)
        return t(c,
            "🌐 لغة الرد في الشات ده: " + (if (cur == "ar") "عربي" else "إنجليزي") + "\n\n" +
                "تغييرها:\n" + cmd("!l ar") + "  عربي\n" + cmd("!l en") + "  إنجليزي\n\n" +
                "الإعداد ده للشات ده بس، وكل جروب أو خاص بيختار لنفسه.",
            "🌐 Reply language in this chat: " + (if (cur == "ar") "Arabic" else "English") + "\n\n" +
                "To change it:\n" + cmd("!l ar") + "  Arabic\n" + cmd("!l en") + "  English\n\n" +
                "This setting is per chat: every group and every direct chat picks its own.")
    }
}
