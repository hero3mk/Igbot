package com.mybot.igreply

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Instagram only puts the display name in a notification, never the username.
 * A player registers once with !me USERNAME and from then on the bot shows and
 * mentions the real username. Everything is stored on this phone.
 */
object Users {
    private const val KEY = "replix_users_v1"

    private fun lang(c: Context) = Lang.code(c)
    private fun t(c: Context, ar: String, en: String) = BotLoc.t(c, ar, en)
    private fun tf(c: Context, ar: String, en: String, vararg a: Any) = BotLoc.f(c, ar, en, *a)

    private const val GROUPS = "replix_groups_v1"
    private const val NAMES = "replix_names_v1"

    private fun all(c: Context) = try { JSONObject(Store.getS(c, KEY, "{}")) } catch (e: Exception) { JSONObject() }
    private fun key(name: String) = name.trim().lowercase()

    /** Chat titles seen in group notifications. A chat name must never be treated as a player. */
    fun noteGroup(c: Context, title: String) {
        val n = title.trim()
        if (n.isEmpty()) return
        val set = groups(c)
        if (set.add(n)) Store.setS(c, GROUPS, JSONArray(set).toString())
    }

    private var groupCache: MutableSet<String>? = null

    private fun groups(c: Context): MutableSet<String> = groupCache ?: try {
        val arr = JSONArray(Store.getS(c, GROUPS, "[]"))
        (0 until arr.length()).map { arr.getString(it) }.toMutableSet().also { groupCache = it }
    } catch (e: Exception) { mutableSetOf<String>().also { groupCache = it } }

    fun isGroupTitle(c: Context, name: String): Boolean {
        val n = name.trim()
        if (n.isEmpty()) return false
        return groups(c).any { it.equals(n, ignoreCase = true) }
    }

    /** The key points and games are stored under: the registered username, otherwise the display name. */
    fun key(c: Context, name: String): String = usernameOf(c, name) ?: name.trim()

    fun usernameOf(c: Context, name: String): String? {
        val u = all(c).optString(key(name), "")
        return if (u.isBlank()) null else u
    }

    /**
     * The name a person shows in the chat (display name or the group nickname).
     * Stored per player key so the leaderboard can show it next to the username.
     */
    fun noteName(c: Context, key: String, display: String) {
        val k = key.trim().lowercase()
        val d = display.trim()
        if (k.isEmpty() || d.isEmpty() || d.equals(k, true) || d.startsWith("@")) return
        val o = try { JSONObject(Store.getS(c, NAMES, "{}")) } catch (e: Exception) { JSONObject() }
        val cur = o.optJSONObject(k)
        if (cur != null && cur.optString("n") == d) return
        o.put(k, JSONObject().put("n", d).put("t", System.currentTimeMillis()))
        if (o.length() > 300) {
            val oldest = o.keys().asSequence().minByOrNull { o.optJSONObject(it)?.optLong("t") ?: 0L }
            if (oldest != null) o.remove(oldest)
        }
        Store.setS(c, NAMES, o.toString())
    }

    fun displayOf(c: Context, keyOrName: String): String? {
        val o = try { JSONObject(Store.getS(c, NAMES, "{}")) } catch (e: Exception) { JSONObject() }
        val d = o.optJSONObject(keyOrName.trim().lowercase())?.optString("n", "") ?: ""
        return if (d.isBlank()) null else d
    }

    /** "Display name (@username)" when both are known, "@username" otherwise, exactly as Instagram sent it. */
    fun at(c: Context, name: String): String {
        val n = name.trim()
        if (n.isBlank()) return n
        val u = usernameOf(c, n) ?: n.removePrefix("@")
        val d = displayOf(c, u) ?: displayOf(c, n)
        return if (d != null && !d.equals(u, ignoreCase = true)) "$d (@$u)" else "@$u"
    }

    fun register(c: Context, name: String, raw: String): String {
        val u = raw.trim().removePrefix("@").trim()
        if (u.isEmpty()) return help(c)
        if (!u.matches(Regex("^[A-Za-z0-9._]{1,30}$"))) return t(c,
            "اليوزر بيتكون من حروف إنجليزي وأرقام و . و _ بس، من غير مسافات.\nمثال: !me youssef.emad",
            "A username is letters, numbers, . and _ only, no spaces.\nExample: !me youssef.emad")
        val o = all(c)
        val before = o.optString(key(name), "")
        o.put(key(name), u)
        Store.setS(c, KEY, o.toString())
        // points earned before registering were stored under the display name or nickname: move them over
        val moved = GameEngine.mergeScore(c, name, u)
        return "✅ " + tf(c, "تمام، حفظت يوزرك: @$u\nهيظهر في الترتيب والبروفايل، وهيتعمله منشن في الجروبات.", "Saved: @%1\nIt will show in the leaderboard and your profile, and get a mention in groups.", u) +
            (if (moved > 0) "\n" + tf(c, "نقلت لك $moved نقطة كانت متسجلة باسمك القديم.", "Moved %1 points that were saved under your old name.", moved) else "") +
            (if (before.isNotBlank() && before != u) "\n" + tf(c, "اليوزر القديم كان @$before.", "The old username was @%1.", before) else "")
    }

    fun reset(c: Context, name: String): String {
        val o = all(c)
        if (!o.has(key(name))) return t(c, "انت مش مسجّل يوزر أصلًا.", "You have no username saved.")
        o.remove(key(name))
        Store.setS(c, KEY, o.toString())
        return t(c, "تم المسح. هترجع تظهر باسمك المعروض.", "Cleared. Your display name will show again.")
    }

    fun help(c: Context): String = block(t(c, "👤 تسجيل اليوزر", "👤 Register your username"),
        t(c, "إنستجرام بيبعت في الإشعار الاسم الظاهر بس، مش اليوزر", "A notification only carries the name shown in the chat, not the username"),
        t(c, "وفي الجروبات ده ساعات النيك نيم بتاع الجروب", "In groups that is often the group nickname"),
        t(c, "سجّل يوزرك مرة واحدة وهفضل أفتكره وأعملك منشن بيه", "Register once and I keep it and mention you with it"),
        t(c, "تكتب: ", "Type: ") + cmd("!me your.username"),
        t(c, "تشوف المسجّل: ", "See what is saved: ") + cmd("!me"),
        t(c, "تمسحه: ", "Remove it: ") + cmd("!me reset"),
        "",
        t(c, "في الترتيب هتلاقي اسمك اللي في الشات وبعده اليوزر: مثال «يوسف (@uv.rc)»",
            "In the leaderboard your chat name shows first, then the username: \"Youssef (@uv.rc)\""))
}
