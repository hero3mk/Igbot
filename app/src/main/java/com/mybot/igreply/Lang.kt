package com.mybot.igreply

import android.content.Context

/**
 * The language the bot answers in. Each chat picks its own, so an Arabic group and an
 * English one can live side by side; a direct chat uses the same setting.
 */
object Lang {
    /** Set by GameEngine before a message is handled: the chat this reply belongs to. */
    // the chat the message being answered came from. It is per thread, so two chats answered at the
    // same time cannot read each other's language.
    private val convLocal = ThreadLocal<String?>()
    var conv: String?
        get() = convLocal.get()
        set(v) { convLocal.set(v) }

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
        if (arg.isNotEmpty()) {
            val pick = when (arg) {
                "عربي", "عربية", "arabic" -> "ar"
                "انجليزي", "إنجليزي", "english" -> "en"
                else -> Loc.ALL.firstOrNull {
                    it.code == arg || it.name.lowercase() == arg || it.native.lowercase() == arg
                }?.code
            } ?: return BotLoc.t(c,
                "مش عارف اللغة دي. جرّب كود من قايمة اللغات في التطبيق، زي ar أو en أو ko.",
                "I do not know that language. Try a code from the app's language list, like ar, en or ko.")
            Store.setS(c, "lang_" + conv.trim().lowercase(), pick)
        }
        val cur = code(c)
        val name = Loc.ALL.firstOrNull { it.code == cur }?.native ?: cur
        return BotLoc.f(c,
            "🌐 لغة الرد في الشات ده: %1\n\nتغييرها: %2 أو %3، أو أي كود لغة موجود في التطبيق\n\nالإعداد ده للشات ده بس، وكل جروب أو خاص بيختار لنفسه.",
            "🌐 Reply language in this chat: %1\n\nTo change it: %2 or %3, or any language code the app has\n\nThis setting is per chat: every group and every direct chat picks its own.",
            name, cmd("!l ar"), cmd("!l en"))
    }
}
