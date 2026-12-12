package com.mybot.igreply

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

data class Rule(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val enabled: Boolean = true,
    val matchType: Int = 1,          // 0 all, 1 keywords, 2 exact, 3 similarity, 4 pattern, 5 regex, 6 welcome
    val keywords: String = "",
    val ignoreCase: Boolean = true,
    val replies: List<String> = listOf(""),
    val replyMode: Int = 0,          // 0 one, 1 all, 2 random
    val minDelay: Int = 2,
    val maxDelay: Int = 2,
    val cancelOthers: Boolean = false,
    val recipients: Int = 0,         // 0 individuals, 1 groups, 2 both
    val specific: String = "",
    val ignored: String = "",
    val useTime: Boolean = false,
    val fromMin: Int = 0,
    val toMin: Int = 1439,
    val days: String = "1,2,3,4,5,6,7",
    val useProb: Boolean = false,
    val prob: Int = 100,
    val needScreenOff: Boolean = false,
    val needCharging: Boolean = false,
    val needSilent: Boolean = false,
    val needDnd: Boolean = false,
    val needCar: Boolean = false,
    val afterRule: Boolean = false,
    val afterSec: Int = 60,
    val pauseOn: Boolean = false,
    val pauseSec: Int = 3600,
    val gotoRule: String = ""        // id of a rule that also runs right after this one
)

data class Replacement(val from: String, val to: String)

data class LogEntry(
    val time: Long, val sentAt: Long, val sender: String, val incoming: String,
    val reply: String, val rule: String, val ok: Boolean, val error: String
)

private fun Rule.toJson(): JSONObject = JSONObject()
    .put("id", id).put("name", name).put("enabled", enabled).put("matchType", matchType)
    .put("keywords", keywords).put("ignoreCase", ignoreCase).put("replies", JSONArray(replies))
    .put("replyMode", replyMode).put("minDelay", minDelay).put("maxDelay", maxDelay)
    .put("cancelOthers", cancelOthers).put("recipients", recipients).put("specific", specific)
    .put("ignored", ignored).put("useTime", useTime).put("fromMin", fromMin).put("toMin", toMin)
    .put("days", days).put("useProb", useProb).put("prob", prob)
    .put("needScreenOff", needScreenOff).put("needCharging", needCharging)
    .put("needSilent", needSilent).put("needDnd", needDnd).put("needCar", needCar)
    .put("afterRule", afterRule).put("afterSec", afterSec)
    .put("pauseOn", pauseOn).put("pauseSec", pauseSec).put("gotoRule", gotoRule)

private fun ruleFrom(o: JSONObject): Rule {
    val d = Rule()
    val arr = o.optJSONArray("replies")
    val reps = if (arr == null) d.replies else (0 until arr.length()).map { arr.getString(it) }
    return Rule(
        id = o.optString("id", d.id), name = o.optString("name", ""),
        enabled = o.optBoolean("enabled", true), matchType = o.optInt("matchType", 1),
        keywords = o.optString("keywords", ""), ignoreCase = o.optBoolean("ignoreCase", true),
        replies = reps, replyMode = o.optInt("replyMode", 0),
        minDelay = o.optInt("minDelay", 2), maxDelay = o.optInt("maxDelay", 2),
        cancelOthers = o.optBoolean("cancelOthers", false), recipients = o.optInt("recipients", 0),
        specific = o.optString("specific", ""), ignored = o.optString("ignored", ""),
        useTime = o.optBoolean("useTime", false), fromMin = o.optInt("fromMin", 0),
        toMin = o.optInt("toMin", 1439), days = o.optString("days", d.days),
        useProb = o.optBoolean("useProb", false), prob = o.optInt("prob", 100),
        needScreenOff = o.optBoolean("needScreenOff", false),
        needCharging = o.optBoolean("needCharging", false),
        needSilent = o.optBoolean("needSilent", false), needDnd = o.optBoolean("needDnd", false),
        needCar = o.optBoolean("needCar", false), afterRule = o.optBoolean("afterRule", false),
        afterSec = o.optInt("afterSec", 60), pauseOn = o.optBoolean("pauseOn", false),
        pauseSec = o.optInt("pauseSec", 3600), gotoRule = o.optString("gotoRule", "")
    )
}

object Store {
    private fun p(c: Context) = c.getSharedPreferences("replix", Context.MODE_PRIVATE)

    /**
     * The key a game's state is stored under: the chat it is played in plus the player, so the same
     * person can be in a game in one group and another in a second group without the two colliding.
     */
    fun gameKey(chatId: String?, sender: String): String? {
        // no conversation id means we cannot tell one chat from another, so there is no key at all
        val chat = chatId?.trim()?.lowercase().orEmpty()
        if (chat.isEmpty()) return null
        return chat + "|" + sender.trim().lowercase()
    }

    fun getS(c: Context, k: String, d: String) = p(c).getString(k, d) ?: d
    fun setS(c: Context, k: String, v: String) = p(c).edit().putString(k, v).apply()
    fun getI(c: Context, k: String, d: Int) = p(c).getInt(k, d)
    fun setI(c: Context, k: String, v: Int) = p(c).edit().putInt(k, v).apply()
    fun getB(c: Context, k: String, d: Boolean) = p(c).getBoolean(k, d)
    /** The developer-handle fields are gone from the app; clear what an older build stored. */
    fun purgeDev(c: Context) {
        val p = p(c)
        if (p.getBoolean("devPurged", false)) return
        p.edit().remove("devIg").remove("devTt").remove("devDc").putBoolean("devPurged", true).apply()
    }
    fun setB(c: Context, k: String, v: Boolean) = p(c).edit().putBoolean(k, v).apply()

    // ---------- rules ----------
    private var cacheKey: String = ""
    private var cacheVal: List<Rule> = emptyList()

    fun rules(c: Context): List<Rule> {
        val raw = getS(c, "rules2", "")
        if (raw == cacheKey) return cacheVal
        val s = Sec.read(c, "rules2", "[]")
        val parsed = try {
            val arr = JSONArray(s)
            (0 until arr.length()).map { ruleFrom(arr.getJSONObject(it)) }
        } catch (e: Exception) { emptyList() }
        cacheKey = raw
        cacheVal = parsed
        return parsed
    }

    fun saveRules(c: Context, list: List<Rule>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        Sec.write(c, "rules2", arr.toString())
        cacheKey = getS(c, "rules2", "")
        cacheVal = list
    }

    // replace = true: swap everything; false: add new rules and update rules with the same id
    fun mergeRules(c: Context, incoming: List<Rule>, replace: Boolean): Int {
        if (replace) { saveRules(c, incoming); return incoming.size }
        val cur = rules(c).toMutableList()
        val idx = HashMap<String, Int>()
        cur.forEachIndexed { i, r -> idx[r.id] = i }
        incoming.forEach { r ->
            val i = idx[r.id]
            if (i != null) cur[i] = r else { idx[r.id] = cur.size; cur.add(r) }
        }
        saveRules(c, cur)
        return incoming.size
    }

    // ---------- backup (JSON) ----------
    fun exportJson(c: Context): String {
        val o = JSONObject()
        o.put("app", "Replix")
        o.put("version", 1)
        val arr = JSONArray()
        rules(c).forEach { arr.put(it.toJson()) }
        o.put("rules", arr)
        val rp = JSONArray()
        replacements(c).forEach { rp.put(JSONObject().put("f", it.from).put("t", it.to)) }
        o.put("replacements", rp)
        o.put("ignoredGlobal", getS(c, "ignoredGlobal", ""))
        return o.toString(2)
    }

    // returns null if the text is not a Replix backup
    fun parseBackup(text: String): Pair<List<Rule>, List<Replacement>>? {
        return try {
            val o = JSONObject(text)
            val arr = o.optJSONArray("rules") ?: return null
            val rules = (0 until arr.length()).map { ruleFrom(arr.getJSONObject(it)) }
            val ra = o.optJSONArray("replacements")
            val repl = if (ra == null) emptyList() else (0 until ra.length()).map {
                val x = ra.getJSONObject(it)
                Replacement(x.optString("f"), x.optString("t"))
            }
            Pair(rules, repl)
        } catch (e: Exception) { null }
    }

    fun mergeReplacements(c: Context, incoming: List<Replacement>, replace: Boolean) {
        if (replace) { saveReplacements(c, incoming); return }
        val cur = replacements(c).toMutableList()
        incoming.forEach { if (!cur.contains(it)) cur.add(it) }
        saveReplacements(c, cur)
    }

    // ---------- replacements ----------
    fun replacements(c: Context): List<Replacement> {
        return try {
            val arr = JSONArray(getS(c, "repl", "[]"))
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Replacement(o.optString("f"), o.optString("t"))
            }
        } catch (e: Exception) { emptyList() }
    }

    fun saveReplacements(c: Context, list: List<Replacement>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("f", it.from).put("t", it.to)) }
        setS(c, "repl", arr.toString())
    }

    // ---------- history ----------
    // The log used to be re-read and re-written from disk on every single message, which is what made
    // the bot feel slow. It now lives in memory and only the (already trimmed) list is written back.
    private val logLock = Any()
    private var logCache: MutableList<LogEntry>? = null

    private fun loadLogs(c: Context): MutableList<LogEntry> {
        val parsed = try {
            val arr = JSONArray(getS(c, "log2", "[]"))
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                LogEntry(o.optLong("t"), o.optLong("s"), o.optString("n"), o.optString("i"),
                    o.optString("r"), o.optString("u"), o.optBoolean("ok"), o.optString("e"))
            }.toMutableList()
        } catch (e: Exception) { mutableListOf() }
        return parsed
    }

    fun logs(c: Context): List<LogEntry> = synchronized(logLock) {
        val cur = logCache ?: loadLogs(c).also { logCache = it }
        ArrayList(cur)
    }

    fun addLog(c: Context, e: LogEntry) = synchronized(logLock) {
        val cur = logCache ?: loadLogs(c).also { logCache = it }
        cur.add(0, e)
        while (cur.size > 300) cur.removeAt(cur.size - 1)
        val arr = JSONArray()
        cur.forEach {
            arr.put(JSONObject().put("t", it.time).put("s", it.sentAt).put("n", it.sender)
                .put("i", it.incoming).put("r", it.reply).put("u", it.rule)
                .put("ok", it.ok).put("e", it.error))
        }
        setS(c, "log2", arr.toString())
    }

    fun clearLogs(c: Context) = synchronized(logLock) {
        logCache = mutableListOf()
        setS(c, "log2", "[]")
    }

    // ---------- statistics ----------
    private fun dayKey(offset: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -offset)
        return SimpleDateFormat("yyyyMMdd", Locale.US).format(cal.time)
    }

    fun today(): String = dayKey(0)

    fun bump(c: Context, key: String) = bumpMany(c, key)

    /** One preferences write for several counters instead of one write each. */
    fun bumpMany(c: Context, vararg keys: String) {
        val prefs = p(c)
        val e = prefs.edit()
        keys.forEach { k -> e.putInt(k, prefs.getInt(k, 0) + 1) }
        e.apply()
    }

    // a successful reply to a contact (individual or group)
    fun incSent(c: Context, sender: String, isGroup: Boolean) =
        bumpMany(c, "pc_" + sender, if (isGroup) "okGrp" else "okInd")

    fun incRecv(c: Context) = bumpMany(c, "recv", "recv_" + dayKey(0))

    /** One message arrived: all the receive counters in a single write. */
    fun noteIncoming(c: Context, sender: String) =
        bumpMany(c, "recv", "recv_" + dayKey(0), "rc_" + sender)

    // ---------- the bridge's data counter ----------
    /** Bytes the Termux bridge moved today, as the script measured them on the phone's connection. */
    fun noteStats(c: Context, day: String, rx: Long, tx: Long) {
        if (day.isBlank()) return
        p(c).edit()
            .putString("statDay", day)
            .putLong("statRx", rx)
            .putLong("statTx", tx)
            .putString("statAt", System.currentTimeMillis().toString())
            .apply()
    }

    /** day, bytes received, bytes sent, as of the script's last report. */
    fun stats(c: Context): Triple<String, Long, Long> =
        Triple(getS(c, "statDay", ""), p(c).getLong("statRx", 0L), p(c).getLong("statTx", 0L))

    /** Diagnostics: what the last notification looked like, so the app can show why a reply did or did not happen. */
    fun noteNotification(c: Context, replyable: Boolean, group: Boolean, title: String) {
        p(c).edit()
            .putString("lastNotif", System.currentTimeMillis().toString())
            .putBoolean("replyable", replyable)
            .putBoolean("lastGroup", group)
            .putString("lastTitle", title.take(80))
            .apply()
    }

    /** Every Instagram notification we see, and what we made of it: the fastest way to tell
     *  "nothing is arriving" from "it arrived and we could not read it". */
    fun noteSeen(c: Context, stage: String, title: String, replyable: Boolean, parsed: Int) {
        p(c).edit()
            .putString("seenStage", stage)
            .putString("seenTitle", title.take(60))
            .putBoolean("seenReplyable", replyable)
            .putInt("seenParsed", parsed)
            .putString("seenAt", System.currentTimeMillis().toString())
            .putInt("seenN", p(c).getInt("seenN", 0) + 1)
            .putInt("seen_" + stage, p(c).getInt("seen_" + stage, 0) + 1)
            .apply()
    }

    /** The last few Instagram notifications with what they contained: the only way to see what Instagram gives a big group. */
    fun noteSeenEx(c: Context, title: String, summary: Boolean, msgs: Int, replyable: Boolean, text: String) {
        val arr = try { JSONArray(getS(c, "seenEx", "[]")) } catch (e: Exception) { JSONArray() }
        val list = ArrayList<JSONObject>()
        for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { list.add(it) }
        list.add(0, JSONObject()
            .put("t", System.currentTimeMillis())
            .put("n", title.take(40))
            .put("s", summary)
            .put("m", msgs)
            .put("a", replyable)
            .put("x", text.take(60)))
        while (list.size > 20) list.removeAt(list.size - 1)
        val out = JSONArray()
        list.forEach { out.put(it) }
        setS(c, "seenEx", out.toString())
    }

    fun seenEx(c: Context): List<JSONObject> {
        val arr = try { JSONArray(getS(c, "seenEx", "[]")) } catch (e: Exception) { JSONArray() }
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
    }

    fun incResult(c: Context, ok: Boolean, ruleId: String) {
        val k = if (ok) "ok" else "fail"
        val prefs = p(c)
        val e = prefs.edit()
        e.putInt(k, prefs.getInt(k, 0) + 1)
        val dk = k + "_" + dayKey(0)
        e.putInt(dk, prefs.getInt(dk, 0) + 1)
        if (ok) {
            val o = try { JSONObject(getS(c, "ruleUse", "{}")) } catch (ex: Exception) { JSONObject() }
            o.put(ruleId, o.optInt(ruleId, 0) + 1)
            e.putString("ruleUse", o.toString())
        }
        e.apply()
    }

    fun ruleUse(c: Context): Map<String, Int> {
        val o = try { JSONObject(getS(c, "ruleUse", "{}")) } catch (e: Exception) { JSONObject() }
        val m = HashMap<String, Int>()
        o.keys().forEach { m[it] = o.optInt(it, 0) }
        return m
    }

    fun lastDays(c: Context, prefix: String, n: Int): List<Int> =
        (0 until n).map { getI(c, prefix + dayKey(it), 0) }

    // ---------- contacts already seen (for welcome rules) ----------
    private val seenLock = Any()
    private var seenCache: MutableSet<String>? = null

    private fun seen(c: Context): MutableSet<String> =
        seenCache ?: HashSet(p(c).getStringSet("seen", emptySet()) ?: emptySet()).also { seenCache = it }

    fun seenHas(c: Context, name: String): Boolean = synchronized(seenLock) { seen(c).contains(name) }

    fun seenAdd(c: Context, name: String) = synchronized(seenLock) {
        val s = seen(c)
        if (s.add(name)) p(c).edit().putStringSet("seen", HashSet(s)).apply()
    }

    fun resetAll(c: Context) {
        synchronized(logLock) { logCache = null }
        synchronized(seenLock) { seenCache = null }
        p(c).edit().clear().apply()
    }
}
