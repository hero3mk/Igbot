package com.mybot.igreply

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject

/**
 * The languages the app ships in.
 *
 * English and Arabic are written into the code itself, the way the screens were built:
 * every screen calls tr(arabic, english). Any other language is a table of English string
 * to translation in assets/i18n/<code>.json, and a string that is not in the table falls
 * back to English, so a half-finished language never shows a blank.
 *
 * The phone's language picks the language on first run. Picking one in Settings writes an
 * override and that sticks; the "follow the phone" row clears it again.
 */
object Loc {

    data class Lang(val code: String, val name: String, val native: String, val flag: String)

    /** Order is the order of the picker. */
    val ALL = listOf(
        Lang("ar", "Arabic", "العربية", "🇪🇬"),
        Lang("en", "English", "English", "🇬🇧"),
        Lang("fr", "French", "Français", "🇫🇷"),
        Lang("es", "Spanish", "Español", "🇪🇸"),
        Lang("de", "German", "Deutsch", "🇩🇪"),
        Lang("pt", "Portuguese", "Português", "🇵🇹"),
        Lang("it", "Italian", "Italiano", "🇮🇹"),
        Lang("ru", "Russian", "Русский", "🇷🇺"),
        Lang("tr", "Turkish", "Türkçe", "🇹🇷"),
        Lang("hi", "Hindi", "हिन्दी", "🇮🇳"),
        Lang("id", "Indonesian", "Indonesia", "🇮🇩"),
        Lang("zh", "Chinese", "中文", "🇨🇳"),
        Lang("ja", "Japanese", "日本語", "🇯🇵"),
        Lang("ko", "Korean", "한국어", "🇰🇷")
    )

    /** Languages written right to left. */
    private val RTL = setOf("ar", "fa", "ur", "he")

    /** The language in use right now. Reading it in a composable recomposes on a change. */
    var current by mutableStateOf("en")
        private set

    /** True when the user has picked a language instead of following the phone. */
    var pinned by mutableStateOf(false)
        private set

    private var table: Map<String, String> = emptyMap()

    fun isRtl(code: String) = RTL.contains(code)

    fun langOf(code: String): Lang = ALL.firstOrNull { it.code == code } ?: ALL[1]

    /** The phone's own language, if the app has it. */
    fun deviceLang(c: Context): String {
        val tag = c.resources.configuration.locales[0]
        val code = tag.language.lowercase()
        return when {
            ALL.any { it.code == code } -> code
            code == "in" -> "id"                 // older Android tag for Indonesian
            code == "iw" -> "he"
            code == "zh" -> if (tag.country.equals("TW", true) || tag.script.equals("Hant", true)) "zh" else "zh"
            else -> "en"
        }
    }

    /** Resolve the stored choice, load its table, and make it the current language. */
    fun apply(c: Context) {
        val pick = Store.getS(c, "langPick", "")
        val code = if (pick.isNotBlank() && ALL.any { it.code == pick }) pick else deviceLang(c)
        pinned = pick.isNotBlank()
        table = read(c, code)
        current = code
        // every other reader (the bot's default reply language, the games, the service) uses "lang"
        Store.setS(c, "lang", code)
    }

    /** A language picked by hand. "" goes back to following the phone. */
    fun pick(c: Context, code: String) {
        Store.setS(c, "langPick", code)
        apply(c)
    }

    /** The translation of an English UI string, or the English itself. */
    fun t(en: String): String = table[en] ?: en

    /**
     * A string that carries a value inside it. The table row is written with %1, %2 in the
     * place of the values, so one row covers any number, and a language can put the values
     * in its own order.
     */
    fun f(ar: String, en: String, vararg args: Any): String {
        val tpl = when (current) {
            "ar" -> ar
            "en" -> en
            else -> table[en] ?: en
        }
        var out = tpl
        args.forEachIndexed { i, a -> out = out.replace("%" + (i + 1), a.toString()) }
        return out
    }

    private fun read(c: Context, code: String): Map<String, String> {
        if (code == "en" || code == "ar") return emptyMap()
        return try {
            val text = c.assets.open("i18n/$code.json").bufferedReader().use { it.readText() }
            val json = JSONObject(text)
            val out = HashMap<String, String>(json.length() * 2)
            json.keys().forEach { k -> out[k] = json.optString(k) }
            out
        } catch (t: Throwable) {
            emptyMap()
        }
    }
}
