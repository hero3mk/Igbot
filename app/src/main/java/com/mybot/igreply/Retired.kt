package com.mybot.igreply

import android.content.Context

/** Games and tools that were cut in 2.6 to keep the list short. They answer once, then point at !games. */
object Retired {
    val games = setOf(
        "!emoji", "!truefalse", "!tf", "!seq", "!capital", "!quiz", "!sticks", "!duel",
        "!odd", "!missing", "!count", "!typing", "!reverse", "!sort", "!clock")
    val tools = setOf(
        "!zodiac", "!flip", "!upper", "!lower", "!len", "!wc", "!rate", "!ship",
        "!lucky", "!quote", "!tip", "!stats", "!ping", "!uuid")

    fun isRetired(cmd: String) = cmd in games || cmd in tools

    fun msg(c: Context): String {
        val ar = Lang.code(c) == "ar"
        return if (ar) "الأمر ده اتشال في النسخة الجديدة عشان القايمة تبقى أقصر.\nشوف الباقي: " + cmd("!games")
        else "That one was removed to keep the list short.\nSee what is left: " + cmd("!games")
    }
}
