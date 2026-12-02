package com.mybot.igreply

import android.app.NotificationManager
import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.media.AudioManager
import android.os.BatteryManager
import android.os.PowerManager
import java.util.Calendar
import kotlin.random.Random

object Engine {

    fun split(s: String): List<String> =
        s.split(",", "،", "\n", "//").map { it.trim() }.filter { it.isNotEmpty() }

    fun contactMatch(list: String, sender: String): Boolean =
        split(list).any { it.equals(sender, true) || sender.contains(it, true) }

    // ---------- text matching ----------
    fun textMatches(r: Rule, msg: String, isNew: Boolean): Boolean {
        if (r.matchType == 0) return true
        if (r.matchType == 6) return isNew
        val m = msg.trim()
        val items = if (r.matchType == 5)
            r.keywords.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        else split(r.keywords)
        return items.any { k -> one(r, m, k) }
    }

    private fun one(r: Rule, m: String, k: String): Boolean {
        val a = if (r.ignoreCase) m.lowercase() else m
        val b = if (r.ignoreCase) k.lowercase() else k
        return when (r.matchType) {
            1 -> a.contains(b)
            2 -> a == b
            3 -> similarity(a, b) >= 0.75 || a.split(" ").any { w -> similarity(w, b) >= 0.8 }
            4 -> wildcard(b).matches(a)
            5 -> try {
                Regex(k, if (r.ignoreCase) setOf(RegexOption.IGNORE_CASE) else emptySet()).matches(m)
            } catch (e: Exception) { false }
            else -> false
        }
    }

    private fun wildcard(p: String): Regex {
        val sb = StringBuilder()
        p.forEach { ch ->
            when (ch) {
                '*' -> sb.append(".*")
                '?' -> sb.append(".")
                else -> sb.append(Regex.escape(ch.toString()))
            }
        }
        return Regex(sb.toString(), setOf(RegexOption.DOT_MATCHES_ALL))
    }

    fun similarity(a: String, b: String): Double {
        if (a.isEmpty() && b.isEmpty()) return 1.0
        return 1.0 - lev(a, b).toDouble() / maxOf(a.length, b.length)
    }

    private fun lev(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            prev = cur
        }
        return prev[b.length]
    }

    // ---------- full check: returns null if the rule fires, otherwise a reason code ----------
    fun check(
        c: Context, r: Rule, msg: String, sender: String, isGroup: Boolean, isNew: Boolean,
        lastTrig: Map<String, Long>, test: Boolean
    ): String? {
        if (!r.enabled) return "off"
        // global switches (rules screen / settings) apply to every rule
        if (isGroup && !Store.getB(c, "replyGrp", true)) return "recipients"
        if (!isGroup && !Store.getB(c, "replyInd", true)) return "recipients"
        // per rule: 0 = follow global, 1 = groups only, 2 = both, 3 = individuals only
        if (r.recipients == 1 && !isGroup) return "recipients"
        if (r.recipients == 3 && isGroup) return "recipients"
        if (contactMatch(r.ignored, sender)) return "ignored"
        if (r.specific.isNotBlank() && !contactMatch(r.specific, sender)) return "contact"
        if (!textMatches(r, msg, isNew)) return "text"
        if (r.useTime) {
            val cal = Calendar.getInstance()
            val day = cal.get(Calendar.DAY_OF_WEEK).toString()
            val min = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            if (!split(r.days).contains(day)) return "time"
            val inside = if (r.fromMin <= r.toMin) min in r.fromMin..r.toMin
            else (min >= r.fromMin || min <= r.toMin)
            if (!inside) return "time"
        }
        if (r.needScreenOff) {
            val pm = c.getSystemService(Context.POWER_SERVICE) as PowerManager
            if (pm.isInteractive) return "screen"
        }
        if (r.needCharging) {
            val bm = c.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            if (!bm.isCharging) return "charging"
        }
        if (r.needSilent) {
            val am = c.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (am.ringerMode == AudioManager.RINGER_MODE_NORMAL) return "silent"
        }
        if (r.needDnd) {
            val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL) return "dnd"
        }
        if (r.needCar) {
            val um = c.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
            if (um.currentModeType != Configuration.UI_MODE_TYPE_CAR) return "car"
        }
        if (r.afterRule && !test) {
            val t = lastTrig[sender] ?: 0L
            if (System.currentTimeMillis() - t > r.afterSec * 1000L) return "after"
        }
        if (r.useProb && !test && Random.nextInt(100) >= r.prob) return "prob"
        return null
    }

    fun candidates(
        c: Context, rules: List<Rule>, msg: String, sender: String, isGroup: Boolean,
        isNew: Boolean, lastTrig: Map<String, Long>, test: Boolean
    ): List<Rule> = rules.filter { check(c, it, msg, sender, isGroup, isNew, lastTrig, test) == null }

    // ---------- replies ----------
    fun captureGroups(r: Rule, msg: String): List<String> {
        if (r.matchType != 5) return emptyList()
        val m = msg.trim()
        for (k in r.keywords.split("\n").map { it.trim() }.filter { it.isNotEmpty() }) {
            try {
                val mr = Regex(k, if (r.ignoreCase) setOf(RegexOption.IGNORE_CASE) else emptySet()).matchEntire(m)
                if (mr != null) return mr.groupValues
            } catch (e: Exception) { }
        }
        return emptyList()
    }

    fun applyVars(c: Context, s: String, name: String, msg: String = "", groups: List<String> = emptyList()): String {
        var t = s
        if (t.contains('%')) {
            t = try { Vars.apply(c, t, name, msg, groups) } catch (e: Exception) { t }
        }
        Store.replacements(c).forEach { if (it.from.isNotEmpty()) t = t.replace(it.from, it.to) }
        return t
    }

    fun buildReplies(c: Context, r: Rule, name: String, msg: String = ""): List<String> {
        val list = r.replies.map { it.trim() }.filter { it.isNotEmpty() }
        if (list.isEmpty()) return emptyList()
        val chosen = when (r.replyMode) {
            1 -> list
            2 -> listOf(list.random())
            else -> listOf(list.first())
        }
        val groups = captureGroups(r, msg)
        return chosen.map { applyVars(c, it, name, msg, groups) }
    }

    fun preview(c: Context, r: Rule): String {
        val s = r.replies.firstOrNull { it.isNotBlank() } ?: return ""
        return applyVars(c, s, "Ahmed Ali", "hi")
    }
}
