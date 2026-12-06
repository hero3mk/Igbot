package com.mybot.igreply

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/**
 * Mafia over Instagram DMs, no server. All state lives on this phone.
 *
 * The bot can only answer the chat a notification came from, so secret actions are sent by each
 * player in a private chat with the bot, and public results are shown when anyone sends
 * "!status CODE" (for example inside the group chat).
 */
object MafiaEngine {
    private const val KEY = "replix_mafia_v1"

    private fun lang(c: Context) = Store.getS(c, "lang", "ar")
    private fun t(c: Context, ar: String, en: String) = BotLoc.t(c, ar, en)
    private fun tf(c: Context, ar: String, en: String, vararg a: Any) = BotLoc.f(c, ar, en, *a)

    private fun load(c: Context): JSONObject =
        try { JSONObject(Store.getS(c, KEY, "{}")) } catch (e: Exception) { JSONObject() }

    private fun save(c: Context, o: JSONObject) = Store.setS(c, KEY, o.toString())

    private fun list(a: JSONArray?): MutableList<String> {
        val r = mutableListOf<String>()
        if (a != null) for (i in 0 until a.length()) r.add(a.getString(i))
        return r
    }

    private fun arr(l: List<String>) = JSONArray(l)

    private fun findLobbyOf(all: JSONObject, player: String): String? {
        val it = all.keys()
        var found: String? = null
        while (it.hasNext()) {
            val code = it.next()
            val lb = all.getJSONObject(code)
            if (lb.optString("phase") != "over" && list(lb.optJSONArray("players")).contains(player)) found = code
        }
        return found
    }

    private fun aliveList(lb: JSONObject) = list(lb.optJSONArray("alive"))

    private fun numbered(c: Context, lb: JSONObject): String {
        val players = list(lb.optJSONArray("players"))
        val alive = aliveList(lb)
        return players.mapIndexed { i, p ->
            "${i + 1}. $p" + if (alive.contains(p)) "" else " ☠️"
        }.joinToString("\n")
    }

    fun help(c: Context) = t(c,
        "🕵️ مافيا على إنستجرام\n" +
            "المضيف: ابعت !mafia في رسالة خاصة للبوت عشان تعمل غرفة وتاخد كود.\n" +
            "اللاعبين: ابعتوا !join الكود في رسالة خاصة.\n" +
            "المضيف: !start الكود (من 4 لاعبين).\n" +
            "كل لاعب: !role يعرف دوره في الخاص.\n" +
            "بالليل: المافيا !kill رقم، الدكتور !save رقم، المحقق !check رقم.\n" +
            "بالنهار: الكل !vote رقم في الخاص.\n" +
            "النتيجة للكل: ابعت !status الكود (ينفع في الجروب).",
        "🕵️ Mafia on Instagram\n" +
            "Host: send !mafia in a private chat with the bot to create a room and get a code.\n" +
            "Players: send !join CODE privately.\n" +
            "Host: !start CODE (4 players or more).\n" +
            "Each player: !role to see your role privately.\n" +
            "Night: mafia !kill N, doctor !save N, detective !check N.\n" +
            "Day: everyone !vote N privately.\n" +
            "Public result: send !status CODE (works in the group chat)."
    )

    fun handle(c: Context, sender: String, message: String): String? {
        val parts = message.trim().split(Regex("\\s+"))
        val cmd = parts.firstOrNull()?.lowercase() ?: return null
        if (!cmd.startsWith("!")) return null
        val arg = parts.getOrNull(1)?.uppercase() ?: ""
        val all = load(c)
        return when (cmd) {
            "!mafia" -> if (arg == "HELP" || arg == "؟") help(c) else create(c, all, sender)
            "!join" -> join(c, all, sender, arg)
            "!start" -> start(c, all, sender, arg)
            "!role" -> role(c, all, sender)
            "!kill", "!save", "!check", "!vote" -> act(c, all, sender, cmd, parts.getOrNull(1)?.toIntOrNull())
            "!status" -> status(c, all, sender, arg)
            else -> null
        }
    }

    private fun create(c: Context, all: JSONObject, sender: String): String {
        var code: String
        do { code = Random.nextInt(1000, 10000).toString() } while (all.has(code))
        val lb = JSONObject().put("host", sender).put("phase", "lobby")
            .put("players", arr(listOf(sender))).put("roles", JSONObject()).put("alive", JSONArray())
            .put("done", JSONArray()).put("kills", JSONObject()).put("save", "").put("votes", JSONObject())
            .put("day", 0).put("ann", "")
        all.put(code, lb); save(c, all)
        return tf(c, "🕵️ تم إنشاء غرفة مافيا. الكود: $code\nخلي اللاعبين يبعتوا: !join $code (في الخاص).\nلما يكملوا ابعت: !start $code", "🕵️ Mafia room created. Code: %1\nTell players to send: !join %2 (privately).\nWhen ready send: !start %3", code, code, code)
    }

    private fun join(c: Context, all: JSONObject, sender: String, code: String): String {
        val lb = all.optJSONObject(code) ?: return t(c, "الكود ده مش موجود.", "That code does not exist.")
        if (lb.optString("phase") != "lobby") return t(c, "اللعبة بدأت بالفعل.", "The game already started.")
        val players = list(lb.optJSONArray("players"))
        if (!players.contains(sender)) { players.add(sender); lb.put("players", arr(players)); save(c, all) }
        return tf(c, "✅ انضميت لغرفة $code. عدد اللاعبين: ${players.size}", "✅ You joined room %1. Players: %2", code, players.size)
    }

    private fun start(c: Context, all: JSONObject, sender: String, code: String): String {
        val lb = all.optJSONObject(code) ?: return t(c, "الكود ده مش موجود.", "That code does not exist.")
        if (lb.optString("host") != sender) return t(c, "المضيف بس هو اللي يبدأ اللعبة.", "Only the host can start the game.")
        if (lb.optString("phase") != "lobby") return t(c, "اللعبة بدأت بالفعل.", "The game already started.")
        val players = list(lb.optJSONArray("players"))
        if (players.size < 4) return tf(c, "محتاجين 4 لاعبين على الأقل. دلوقتي: ${players.size}", "Need at least 4 players. Now: %1", players.size)
        val shuffled = players.shuffled()
        val mafiaCount = maxOf(1, players.size / 4)
        val roles = JSONObject()
        shuffled.forEachIndexed { i, p ->
            val r = when {
                i < mafiaCount -> "mafia"
                i == mafiaCount && players.size >= 5 -> "doctor"
                i == mafiaCount + 1 && players.size >= 5 -> "detective"
                else -> "citizen"
            }
            roles.put(p, r)
        }
        lb.put("roles", roles).put("alive", arr(players)).put("phase", "night").put("day", 1)
            .put("done", JSONArray()).put("kills", JSONObject()).put("save", "").put("votes", JSONObject())
        save(c, all)
        return tf(c, "🌙 اللعبة بدأت! فيها ${players.size} لاعبين، ${mafiaCount} مافيا.\nكل لاعب يبعت !role في الخاص.\nاللاعبين:\n${numbered(c, lb)}", "🌙 Game started! %1 players, %2 mafia.\nEach player send !role privately.\nPlayers:\n%3", players.size, mafiaCount, numbered(c, lb))
    }

    private fun roleName(c: Context, r: String) = when (r) {
        "mafia" -> t(c, "مافيا 🔪", "Mafia 🔪")
        "doctor" -> t(c, "دكتور 💉", "Doctor 💉")
        "detective" -> t(c, "محقق 🔍", "Detective 🔍")
        else -> t(c, "مواطن 🙂", "Citizen 🙂")
    }

    private fun role(c: Context, all: JSONObject, sender: String): String {
        val code = findLobbyOf(all, sender) ?: return t(c, "إنت مش في لعبة مافيا. ابعت !mafia.", "You are not in a Mafia game. Send !mafia.")
        val lb = all.getJSONObject(code)
        if (lb.optString("phase") == "lobby") return t(c, "اللعبة لسه ما بدأتش.", "The game has not started yet.")
        val r = lb.getJSONObject("roles").optString(sender)
        val tip = when (r) {
            "mafia" -> t(c, "بالليل: !kill رقم", "At night: !kill N")
            "doctor" -> t(c, "بالليل: !save رقم", "At night: !save N")
            "detective" -> t(c, "بالليل: !check رقم", "At night: !check N")
            else -> t(c, "اكتشف المافيا وصوّت بالنهار: !vote رقم", "Find the mafia and vote by day: !vote N")
        }
        val mates = if (r == "mafia") {
            val m = list(lb.getJSONObject("roles").names()).filter {
                lb.getJSONObject("roles").optString(it) == "mafia" && it != sender
            }
            if (m.isEmpty()) "" else "\n" + t(c, "زمايلك: ", "Teammates: ") + m.joinToString(", ")
        } else ""
        return tf(c, "🤫 دورك: ${roleName(c, r)} (سري)\n$tip$mates\nاللاعبين:\n${numbered(c, lb)}", "🤫 Your role: %1 (secret)\n%2%3\nPlayers:\n%4", roleName(c, r), tip, mates, numbered(c, lb))
    }

    private fun act(c: Context, all: JSONObject, sender: String, cmd: String, n: Int?): String {
        val code = findLobbyOf(all, sender) ?: return t(c, "إنت مش في لعبة مافيا.", "You are not in a Mafia game.")
        val lb = all.getJSONObject(code)
        val phase = lb.optString("phase")
        if (phase == "lobby") return t(c, "اللعبة لسه ما بدأتش.", "The game has not started yet.")
        val players = list(lb.optJSONArray("players"))
        val alive = aliveList(lb)
        if (!alive.contains(sender)) return t(c, "إنت خرجت من اللعبة ☠️", "You are out of the game ☠️")
        if (n == null || n !in 1..players.size) return t(c, "ابعت رقم لاعب صحيح.", "Send a valid player number.")
        val target = players[n - 1]
        if (!alive.contains(target)) return t(c, "اللاعب ده خرج بالفعل.", "That player is already out.")
        val myRole = lb.getJSONObject("roles").optString(sender)
        val done = list(lb.optJSONArray("done"))
        var reply: String
        if (cmd == "!vote") {
            if (phase != "day") return t(c, "التصويت بالنهار بس.", "Voting is only by day.")
            lb.getJSONObject("votes").put(sender, target)
            reply = tf(c, "🗳️ صوتّ ضد $target.", "🗳️ You voted for %1.", target)
            if (lb.getJSONObject("votes").length() >= alive.size) reply += "\n" + resolveDay(c, all, code, lb)
        } else {
            if (phase != "night") return t(c, "الأوامر دي بالليل بس.", "That command is only for the night.")
            val need = when (cmd) { "!kill" -> "mafia"; "!save" -> "doctor"; else -> "detective" }
            if (myRole != need) return t(c, "الأمر ده مش لدورك.", "That command is not for your role.")
            if (done.contains(sender)) return t(c, "إنت خلصت حركتك الليلة دي.", "You already acted tonight.")
            reply = when (cmd) {
                "!kill" -> { lb.getJSONObject("kills").put(sender, target); tf(c, "🔪 اخترت $target.", "🔪 You chose %1.", target) }
                "!save" -> { lb.put("save", target); tf(c, "💉 هتحمي $target.", "💉 You will protect %1.", target) }
                else -> {
                    val isM = lb.getJSONObject("roles").optString(target) == "mafia"
                    tf(c, "🔍 $target ${if (isM) "مافيا!" else "مش مافيا."}", "🔍 %1 is %2", target, if (isM) "MAFIA!" else "not mafia.")
                }
            }
            done.add(sender); lb.put("done", arr(done))
            if (nightComplete(lb)) reply += "\n" + resolveNight(c, all, code, lb)
        }
        save(c, all)
        return reply
    }

    private fun nightComplete(lb: JSONObject): Boolean {
        val roles = lb.getJSONObject("roles")
        val done = list(lb.optJSONArray("done"))
        return aliveList(lb).filter { roles.optString(it) != "citizen" }.all { done.contains(it) }
    }

    private fun winCheck(c: Context, all: JSONObject, lb: JSONObject): String? {
        val roles = lb.getJSONObject("roles")
        val alive = aliveList(lb)
        val m = alive.count { roles.optString(it) == "mafia" }
        val others = alive.size - m
        val mafiaWin = m > 0 && m >= others
        val townWin = m == 0
        if (!mafiaWin && !townWin) return null
        lb.put("phase", "over")
        val winners = roles.keys().asSequence().filter {
            (roles.optString(it) == "mafia") == mafiaWin
        }.toList()
        winners.forEach { GameEngine.addScore(c, it, 3) }
        val reveal = list(lb.optJSONArray("players")).joinToString("\n") { "$it: ${roleName(c, roles.optString(it))}" }
        return (if (mafiaWin) t(c, "🔪 المافيا كسبت! (+3 نقاط لكل فايز)", "🔪 The mafia wins! (+3 points each)")
        else t(c, "🎉 المواطنين كسبوا! (+3 نقاط لكل فايز)", "🎉 The town wins! (+3 points each)")) + "\n" + reveal
    }

    private fun resolveNight(c: Context, all: JSONObject, code: String, lb: JSONObject): String {
        val kills = lb.getJSONObject("kills")
        val tally = HashMap<String, Int>()
        kills.keys().forEach { k -> val v = kills.getString(k); tally[v] = (tally[v] ?: 0) + 1 }
        val victim = tally.maxByOrNull { it.value }?.key
        val saved = lb.optString("save")
        var msg: String
        if (victim != null && victim != saved) {
            lb.put("alive", arr(aliveList(lb).filter { it != victim }))
            msg = tf(c, "☀️ الصبح: $victim اتقتل الليلة دي.", "☀️ Morning: %1 was killed last night.", victim)
        } else {
            msg = t(c, "☀️ الصبح: محدش اتقتل الليلة دي.", "☀️ Morning: nobody was killed last night.")
        }
        val win = winCheck(c, all, lb)
        if (win != null) msg += "\n$win" else {
            lb.put("phase", "day").put("votes", JSONObject()).put("done", JSONArray())
            msg += "\n" + t(c, "صوّتوا بالخاص: !vote رقم\n", "Vote privately: !vote N\n") + numbered(c, lb)
        }
        lb.put("ann", msg); save(c, all)
        return msg
    }

    private fun resolveDay(c: Context, all: JSONObject, code: String, lb: JSONObject): String {
        val votes = lb.getJSONObject("votes")
        val tally = HashMap<String, Int>()
        votes.keys().forEach { k -> val v = votes.getString(k); tally[v] = (tally[v] ?: 0) + 1 }
        val top = tally.values.maxOrNull() ?: 0
        val leaders = tally.filter { it.value == top }.keys
        var msg: String
        if (leaders.size == 1) {
            val out = leaders.first()
            lb.put("alive", arr(aliveList(lb).filter { it != out }))
            msg = tf(c, "⚖️ التصويت طلّع $out برا. كان ${roleName(c, lb.getJSONObject("roles").optString(out))}.", "⚖️ The vote removed %1. They were %2.", out, roleName(c, lb.getJSONObject("roles").optString(out)))
        } else {
            msg = t(c, "⚖️ تعادل في التصويت، محدش خرج.", "⚖️ Vote tied, nobody is out.")
        }
        val win = winCheck(c, all, lb)
        if (win != null) msg += "\n$win" else {
            lb.put("phase", "night").put("day", lb.optInt("day") + 1).put("done", JSONArray())
                .put("kills", JSONObject()).put("save", "")
            msg += "\n🌙 " + t(c, "الليل بدأ. أصحاب الأدوار يبعتوا حركاتهم في الخاص.", "Night falls. Role holders send their moves privately.")
        }
        lb.put("ann", msg); save(c, all)
        return msg
    }

    private fun status(c: Context, all: JSONObject, sender: String, argCode: String): String {
        val code = if (all.has(argCode)) argCode else findLobbyOf(all, sender)
            ?: return t(c, "ابعت !status والكود.", "Send !status with the room code.")
        val lb = all.getJSONObject(code)
        val phase = lb.optString("phase")
        val head = "🕵️ $code"
        return when (phase) {
            "lobby" -> head + "\n" + t(c, "في انتظار اللاعبين:", "Waiting for players:") + "\n" + numbered(c, lb)
            "over" -> head + "\n" + lb.optString("ann")
            else -> head + " • " + (if (phase == "night") t(c, "ليل 🌙", "Night 🌙") else t(c, "نهار ☀️", "Day ☀️")) +
                " ${lb.optInt("day")}\n" + (lb.optString("ann").takeIf { it.isNotBlank() }?.let { it + "\n" } ?: "") + numbered(c, lb)
        }
    }
}
