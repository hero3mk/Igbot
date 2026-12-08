package com.mybot.igreply

import android.content.Context
import org.json.JSONObject

/**
 * The bot's own text in every language the app ships in.
 *
 * Arabic and English are written at the call site, the same way the screens are. Every other
 * language is a table of English string to translation in assets/i18n/bot/<code>.json. A
 * string with a value in it is written with %1, %2 in the place of the values, so one row
 * covers any number and a language can put the values in its own order. A string that is not
 * in the table falls back to English, so a half-finished language never shows a blank.
 *
 * The language is the one picked for the chat (see Lang.code), which starts as the app's.
 */
object BotLoc {
    private val cache = HashMap<String, Map<String, String>>()

    private fun table(c: Context, code: String): Map<String, String> = synchronized(cache) {
        cache.getOrPut(code) {
            try {
                val text = c.applicationContext.assets.open("i18n/bot/$code.json").bufferedReader().use { it.readText() }
                val j = JSONObject(text)
                val out = HashMap<String, String>(j.length() * 2)
                j.keys().forEach { k -> out[k] = j.optString(k) }
                out
            } catch (t: Throwable) {
                emptyMap()
            }
        }
    }

    fun t(c: Context, ar: String, en: String): String = when (val code = Lang.code(c)) {
        "ar" -> ar
        "en" -> en
        else -> table(c, code)[en]?.takeIf { it.isNotBlank() } ?: en
    }

    /** The app's language, ignoring the per-chat choice: for text that is not a reply in a chat. */
    fun tApp(c: Context, ar: String, en: String): String = when (val code = Store.getS(c, "lang", "ar")) {
        "ar" -> ar
        "en" -> en
        else -> table(c, code)[en]?.takeIf { it.isNotBlank() } ?: en
    }

    fun f(c: Context, ar: String, en: String, vararg a: Any): String {
        val code = Lang.code(c)
        if (code == "ar") return ar
        val tpl = if (code == "en") en else table(c, code)[en]?.takeIf { it.isNotBlank() } ?: en
        var out = tpl
        a.forEachIndexed { i, v -> out = out.replace("%" + (i + 1), v.toString()) }
        return out
    }
}
