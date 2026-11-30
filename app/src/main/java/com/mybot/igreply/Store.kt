package com.mybot.igreply

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class Rule(
    val id: String = UUID.randomUUID().toString(),
    val keywords: String,
    val reply: String,
    val exact: Boolean = false,
    val enabled: Boolean = true
)

object Store {
    private fun p(c: Context) = c.getSharedPreferences("bot", Context.MODE_PRIVATE)

    fun enabled(c: Context) = p(c).getBoolean("enabled", true)
    fun setEnabled(c: Context, v: Boolean) = p(c).edit().putBoolean("enabled", v).apply()

    fun defaultReply(c: Context) = p(c).getString("default", "") ?: ""
    fun setDefaultReply(c: Context, v: String) = p(c).edit().putString("default", v).apply()

    fun delaySec(c: Context) = p(c).getInt("delay", 2)
    fun setDelaySec(c: Context, v: Int) = p(c).edit().putInt("delay", v).apply()

    fun cooldownMin(c: Context) = p(c).getInt("cooldown", 0)
    fun setCooldownMin(c: Context, v: Int) = p(c).edit().putInt("cooldown", v).apply()

    fun ignoreGroups(c: Context) = p(c).getBoolean("ignoreGroups", true)
    fun setIgnoreGroups(c: Context, v: Boolean) = p(c).edit().putBoolean("ignoreGroups", v).apply()

    fun rules(c: Context): List<Rule> {
        val arr = JSONArray(p(c).getString("rules", "[]"))
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Rule(o.getString("id"), o.getString("k"), o.getString("r"), o.getBoolean("x"), o.getBoolean("e"))
        }
    }

    fun saveRules(c: Context, list: List<Rule>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("id", it.id).put("k", it.keywords).put("r", it.reply)
                .put("x", it.exact).put("e", it.enabled))
        }
        p(c).edit().putString("rules", arr.toString()).apply()
    }

    fun log(c: Context): List<String> {
        val arr = JSONArray(p(c).getString("log", "[]"))
        return (0 until arr.length()).map { arr.getString(it) }
    }

    fun addLog(c: Context, line: String) {
        val cur = log(c).toMutableList()
        cur.add(0, line)
        val arr = JSONArray(cur.take(50))
        p(c).edit().putString("log", arr.toString()).apply()
    }

    fun clearLog(c: Context) = p(c).edit().putString("log", "[]").apply()
}
