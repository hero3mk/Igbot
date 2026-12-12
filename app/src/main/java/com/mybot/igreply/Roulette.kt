package com.mybot.igreply

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Elimination roulette, played in a group chat.
 *
 * One round: the bot picks a remaining player at random and mentions them. That player names who
 * goes out. The bot then picks another remaining player at random, and so on until one is left. The
 * player who went out never gets the next turn.
 *
 * Who may eliminate is decided by the sender identity the app was given for that message, never by
 * what the message says. A mention, a typed name, or a claim to be somebody changes nothing unless
 * the app says that sender is the player whose turn it is.
 *
 * That identity has to be a real one, so the game fails closed. A player can only join, and the
 * round can only run, when the route that carried the message gave a sender id the app can trust:
 * the Instagram user id from the Termux bridge. The notification listener only receives the name
 * Instagram shows in the chat, and the screen reader only reads that name off the screen, so on
 * those routes there is no identity to compare and the game refuses to start instead of guessing.
 *
 * Points: 1 for everyone who joined, then 3 for third, 5 for second and 8 for the winner.
 */
object Roulette {
    private const val KEY = "replix_roulette_v1"
    private const val MIN_PLAYERS = 3
    private const val MAX_PLAYERS = 12
    private const val TURN_MS = 10 * 60 * 1000L

    private const val FIRST = 8
    private const val SECOND = 5
    private const val THIRD = 3
    private const val JOINED = 1

    val commands = setOf("!roulette")
    fun isCmd(cmd: String) = cmd in commands

    private fun t(c: Context, ar: String, en: String) = BotLoc.t(c, ar, en)
    private fun tf(c: Context, ar: String, en: String, vararg a: Any) = BotLoc.f(c, ar, en, *a)

    private fun norm(s: String) = s.trim().lowercase().removePrefix("@")
        .replace("أ", "ا").replace("إ", "ا").replace("آ", "ا")
        .replace("ة", "ه").replace("ى", "ي").replace("ـ", "")

    private fun words(s: String) = s.trim().split(Regex("\\s+")).count { it.isNotEmpty() }

    // ---------------------------------------------------------------- storage
    private fun all(c: Context): JSONObject =
        try { JSONObject(Store.getS(c, KEY, "{}")) } catch (e: Exception) { JSONObject() }

    private fun convKey(conv: String) = conv.trim().lowercase().ifBlank { "chat" }

    private fun room(c: Context, conv: String): JSONObject? = all(c).optJSONObject(convKey(conv))

    private fun save(c: Context, conv: String, r: JSONObject?) {
        val a = all(c)
        if (r == null) a.remove(convKey(conv)) else a.put(convKey(conv), r)
        Store.setS(c, KEY, a.toString())
    }

    // ---------------------------------------------------------------- players
    private fun players(r: JSONObject): JSONArray = r.optJSONArray("players") ?: JSONArray()
    private fun outOf(r: JSONObject): JSONArray = r.optJSONArray("out") ?: JSONArray()

    private fun gone(r: JSONObject): Set<String> {
        val s = HashSet<String>()
        val o = outOf(r)
        for (i in 0 until o.length()) s.add(o.optString(i))
        return s
    }

    private fun live(r: JSONObject): List<JSONObject> {
        val g = gone(r)
        val res = ArrayList<JSONObject>()
        val p = players(r)
        for (i in 0 until p.length()) {
            val o = p.optJSONObject(i) ?: continue
            if (o.optString("s") !in g) res.add(o)
        }
        return res
    }

    private fun playerBySid(r: JSONObject, sid: String): JSONObject? {
        if (sid.isBlank()) return null
        val p = players(r)
        for (i in 0 until p.length()) {
            val o = p.optJSONObject(i) ?: continue
            if (o.optString("s") == sid) return o
        }
        return null
    }

    /** The player the text names, by name or by the username they registered. */
    private fun named(c: Context, r: JSONObject, text: String): JSONObject? {
        val n = norm(text)
        if (n.isEmpty()) return null
        val list = live(r)
        val exact = list.filter { norm(it.optString("n")) == n || norm(it.optString("u")) == n }
        if (exact.size == 1) return exact[0]
        if (exact.size > 1) return null          // two players answer to that name: do not guess
        val part = list.filter { norm(it.optString("n")).startsWith(n) }
        return if (part.size == 1) part[0] else null
    }

    private fun mention(c: Context, p: JSONObject) = Users.at(c, p.optString("n"))

    /** A player needs a sender id the app was given; a display name alone is not identity. */
    private fun addPlayer(c: Context, r: JSONObject, sender: String, sid: String): Boolean {
        if (sid.isBlank()) return false
        if (playerBySid(r, sid) != null) return false
        if (players(r).length() >= MAX_PLAYERS) return false
        players(r).put(
            JSONObject()
                .put("n", sender.trim())
                .put("s", sid)
                .put("u", Users.usernameOf(c, sender) ?: "")
        )
        return true
    }

    private fun noIdentity(c: Context) = t(c,
        "🎡 روليت الإقصاء محتاجة أعرف مين بيبعت الرسالة بالظبط، وإنستجرام مش بيبعتلي هوية المرسل في الإشعارات، فاللعبة دي مش هتشتغل من هنا.",
        "🎡 Elimination roulette needs to know exactly who sent each message, and Instagram does not send me a sender id with notifications, so this game cannot run from here.")

    // ---------------------------------------------------------------- entry
    fun handle(c: Context, sender: String, sid: String, conv: String, message: String): String? {
        val msg = Short.expand(message).trim()
        if (msg.isEmpty()) return null
        val head = msg.split(Regex("\\s+")).first().lowercase()
        val rest = msg.substringAfter(" ", "").trim()

        // a bare name, so the player whose turn it is can answer with one word
        if (head !in commands) return bare(c, sender, sid, conv, msg)

        val r = room(c, conv)
        timeout(c, conv, r)?.let { return it }

        val word = rest.lowercase()
        return when {
            word.isEmpty() -> when {
                r == null -> open(c, sender, sid, conv)
                r.optString("phase") == "lobby" -> join(c, sender, sid, conv, r)
                else -> status(c, conv, r)
            }
            word in setOf("join", "انضم", "اشترك", "سجل") ->
                if (r == null) open(c, sender, sid, conv) else join(c, sender, sid, conv, r)
            word in setOf("start", "go", "ابدأ", "ابدا", "يلا") -> start(c, sender, sid, conv, r)
            word in setOf("stop", "quit", "end", "وقف", "الغاء", "إلغاء") -> stop(c, sender, sid, conv, r)
            word in setOf("status", "حالة", "الحالة", "مين", "who") ->
                if (r == null) noGame(c) else status(c, conv, r)
            word in setOf("help", "شرح", "how") -> intro(c)
            else -> if (r == null) noGame(c) else pick(c, sender, sid, conv, r, rest)
        }
    }

    private fun noGame(c: Context) = tf(c, "مفيش لعبة شغالة. ابدأ بـ %1", "No game running. Start one with %1", cmd("!ro"))

    // ---------------------------------------------------------------- lobby
    private fun openRoom(c: Context, sender: String, sid: String): JSONObject? {
        if (sid.isBlank()) return null
        val r = JSONObject()
            .put("phase", "lobby")
            .put("opener", sid)
            .put("players", JSONArray())
            .put("out", JSONArray())
            .put("turn", "")
            .put("at", System.currentTimeMillis())
        addPlayer(c, r, sender, sid)
        return r
    }

    private fun open(c: Context, sender: String, sid: String, conv: String): String {
        val r = openRoom(c, sender, sid) ?: return noIdentity(c)
        save(c, conv, r)
        return tf(c,
            "🎡 روليت الإقصاء بدأت. البوت بيختار لاعب بالقرعة ويمنشنه، واللي يتختار يختار مين يطلع، وبعدها البوت بيختار لاعب تاني بالقرعة، لحد ما يفضل واحد.\n\nاللي عايز يشارك يكتب %1\nولما تخلصوا اكتبوا %2 (3 لاعبين على الأقل)",
            "🎡 Elimination roulette is open. The bot picks a player at random and mentions them, that player names who goes out, then the bot picks another player at random, until one is left.\n\nTo join, send %1\nWhen everyone is in, send %2 (three players at least)",
            cmd("!ro"), cmd("!ro ابدأ"))
    }

    private fun join(c: Context, sender: String, sid: String, conv: String, r: JSONObject): String {
        if (r.optString("phase") != "lobby") return status(c, conv, r)
        if (!addPlayer(c, r, sender, sid)) {
            return if (playerBySid(r, sid) != null)
                t(c, "إنت داخل اللعبة خلاص.", "You are already in.")
            else if (sid.isBlank()) noIdentity(c)
            else tf(c, "اللعبة كاملة (%1 لاعب). استنوا الجولة الجاية.", "The game is full (%1 players). Wait for the next one.", MAX_PLAYERS)
        }
        save(c, conv, r)
        val names = ArrayList<String>()
        val p = players(r)
        for (i in 0 until p.length()) names.add(mention(c, p.optJSONObject(i) ?: continue))
        return tf(c,
            "✅ دخلت. اللاعبين (%1): %2\n\nمحتاجين 3 على الأقل. لما تخلصوا: %3",
            "✅ You are in. Players (%1): %2\n\nThree players at least. When everyone is in: %3",
            players(r).length(), names.joinToString(" · "), cmd("!ro ابدأ"))
    }

    // ---------------------------------------------------------------- play
    private fun start(c: Context, sender: String, sid: String, conv: String, r: JSONObject?): String {
        if (r == null) return noGame(c)
        if (r.optString("phase") != "lobby") return status(c, conv, r)
        if (sid.isBlank() || playerBySid(r, sid) == null) return noIdentity(c)
        val list = live(r)
        if (list.size < MIN_PLAYERS) {
            return tf(c, "لسه %1 لاعب بس. محتاجين %2 على الأقل.", "Only %1 players so far. %2 at least.", list.size, MIN_PLAYERS)
        }
        val first = list.random()
        r.put("phase", "play").put("turn", first.optString("s")).put("at", System.currentTimeMillis())
        save(c, conv, r)
        return tf(c,
            "🎡 القرعة اختارت %1\n\n%1، اختار مين يطلع: اكتب %2 وبعدها الاسم، أو اكتب الاسم لوحده.",
            "🎡 The roulette picked %1\n\n%1, name who goes out: send %2 and then the name, or just the name on its own.",
            mention(c, first), cmd("!ro"))
    }

    /** Only the player whose turn it is can eliminate, and the sender id decides who that is. */
    private fun pick(c: Context, sender: String, sid: String, conv: String, r: JSONObject, text: String): String? {
        if (r.optString("phase") != "play") return status(c, conv, r)
        if (sid.isBlank()) return noIdentity(c)
        val me = playerBySid(r, sid)
        val turn = playerBySid(r, r.optString("turn"))
        if (me == null || turn == null || me.optString("s") != turn.optString("s")) {
            if (words(text) > 3) return null
            return if (turn == null) t(c, "مش عارف الدور على مين. اكتب " + cmd("!ro") + " للحالة.", "I cannot tell whose turn it is. Send " + cmd("!ro") + " for the status.")
            else tf(c, "مش دورك. الدور على %1.", "It is not your turn. %1 picks now.", mention(c, turn))
        }
        val target = named(c, r, text)
        if (target == null) {
            val names = live(r).filter { it.optString("s") != sid }.map { mention(c, it) }
            return tf(c, "اكتب اسم واحد من اللي لسه في اللعبة: %1", "Name one player who is still in: %1", names.joinToString(" · "))
        }
        if (target.optString("s") == sid) {
            return t(c, "متقدرش تطلع نفسك. اختار لاعب تاني.", "You cannot pick yourself. Name another player.")
        }
        return eliminate(c, conv, r, target)
    }

    private fun eliminate(c: Context, conv: String, r: JSONObject, target: JSONObject): String {
        outOf(r).put(target.optString("s"))
        val rest = live(r)
        if (rest.size <= 1) return finish(c, conv, r, rest.firstOrNull())
        // the player who went out never picks next: the bot picks a remaining player at random
        val next = rest.random()
        r.put("turn", next.optString("s")).put("at", System.currentTimeMillis())
        save(c, conv, r)
        return tf(c,
            "🚪 %1 خرج من اللعبة.\n\nالقرعة اختارت %2. %2، اختار مين يطلع: %3 وبعده الاسم.",
            "🚪 %1 is out.\n\nThe roulette picked %2. %2, name who goes out: %3 then the name.",
            mention(c, target), mention(c, next), cmd("!ro"))
    }

    private fun finish(c: Context, conv: String, r: JSONObject, winner: JSONObject?): String {
        val order = ArrayList<String>()
        val o = outOf(r)
        for (i in 0 until o.length()) order.add(o.optString(i))
        save(c, conv, null)

        val rows = ArrayList<String>()
        fun award(sid: String, points: Int, medal: String) {
            val p = playerBySid(r, sid) ?: return
            val name = p.optString("n")
            if (!Users.isGroupTitle(c, name)) GameEngine.award(c, name, points)
            rows.add(medal + " " + mention(c, p) + "  +" + points)
        }
        winner?.let { award(it.optString("s"), FIRST, "🥇") }
        if (order.size >= 1) award(order[order.size - 1], SECOND, "🥈")
        if (order.size >= 2) award(order[order.size - 2], THIRD, "🥉")
        if (order.size >= 3) order.subList(0, order.size - 2).forEach { award(it, JOINED, "👏") }

        val head = if (winner != null)
            tf(c, "🎡 خلصت. الفايز: %1", "🎡 Over. The winner is %1", mention(c, winner))
        else t(c, "🎡 خلصت.", "🎡 Over.")
        return head + "\n\n" + rows.joinToString("\n") +
            "\n\n" + tf(c, "النقاط: الأول +%1، التاني +%2، التالت +%3، وأي حد شارك +%4",
            "Points: first +%1, second +%2, third +%3, everyone who joined +%4", FIRST, SECOND, THIRD, JOINED)
    }

    // ---------------------------------------------------------------- the rest
    private fun status(c: Context, conv: String, r: JSONObject): String {
        val l = live(r)
        val names = l.joinToString(" · ") { mention(c, it) }
        if (r.optString("phase") == "lobby") {
            return tf(c, "🎡 اللعبة مفتوحة (%1 لاعب): %2\n\nللانضمام: %3 · للبدء: %4",
                "🎡 Game open (%1 players): %2\n\nTo join: %3 · to start: %4",
                l.size, names, cmd("!ro"), cmd("!ro ابدأ"))
        }
        val cur = playerBySid(r, r.optString("turn"))
        val goneList = ArrayList<String>()
        val o = outOf(r)
        for (i in 0 until o.length()) playerBySid(r, o.optString(i))?.let { goneList.add(mention(c, it)) }
        val outTxt = if (goneList.isEmpty()) "" else "\n" + tf(c, "خرجوا: %1", "Out: %1", goneList.joinToString(" · "))
        val turnTxt = if (cur == null) "" else "\n" + tf(c, "الدور على %1", "It is %1's turn", mention(c, cur))
        return tf(c, "🎡 لسه في اللعبة (%1): %2", "🎡 Still in (%1): %2", l.size, names) + outTxt + turnTxt
    }

    private fun stop(c: Context, sender: String, sid: String, conv: String, r: JSONObject?): String {
        if (r == null) return t(c, "مفيش لعبة شغالة.", "No game running.")
        if (sid.isBlank() || sid != r.optString("opener")) {
            return t(c, "اللي فتح اللعبة بس هو اللي يقدر يوقفها.", "Only the player who opened the game can stop it.")
        }
        save(c, conv, null)
        return t(c, "🛑 وقفت اللعبة، ومفيش نقاط المرة دي.", "🛑 Game stopped. No points this time.")
    }

    /** A bare name, so the player whose turn it is can answer with one word. */
    private fun bare(c: Context, sender: String, sid: String, conv: String, text: String): String? {
        val r = room(c, conv) ?: return null
        timeout(c, conv, r)?.let { return it }
        if (r.optString("phase") != "play") return null
        if (words(text) > 3) return null
        val target = named(c, r, text) ?: return null
        if (sid.isBlank()) return noIdentity(c)
        val me = playerBySid(r, sid)
        val turn = playerBySid(r, r.optString("turn"))
        if (me == null || turn == null || me.optString("s") != turn.optString("s")) {
            return if (turn == null) null
            else tf(c, "مش دورك. الدور على %1.", "It is not your turn. %1 picks now.", mention(c, turn))
        }
        if (target.optString("s") == sid) return null
        return eliminate(c, conv, r, target)
    }

    /**
     * Ten minutes with no pick, and the roulette hands the turn to a different remaining player.
     * Nothing is eliminated by the timer: it only moves the turn on. The check runs on the next
     * message in that chat, because a bot on a phone has no timer of its own.
     */
    private fun timeout(c: Context, conv: String, r: JSONObject?): String? {
        if (r == null || r.optString("phase") != "play") return null
        val at = r.optLong("at", 0L)
        if (at <= 0L || System.currentTimeMillis() - at < TURN_MS) return null
        val cur = r.optString("turn")
        val others = live(r).filter { it.optString("s") != cur }
        if (others.isEmpty()) return null
        val next = others.random()
        r.put("turn", next.optString("s")).put("at", System.currentTimeMillis())
        save(c, conv, r)
        return tf(c, "⏱ عدت 10 دقايق من غير اختيار، فالقرعة نقلت الدور لـ %1. %1، اختار مين يطلع: %2 وبعده الاسم.",
            "⏱ Ten minutes with no pick, so the roulette moved the turn to %1. %1, name who goes out: %2 then the name.",
            mention(c, next), cmd("!ro"))
    }

    // ---------------------------------------------------------------- read only
    /** The name of the player whose turn it is in this chat, null when no game is running. */
    fun turn(c: Context, conv: String): String? {
        val r = room(c, conv) ?: return null
        val s = r.optString("turn")
        if (s.isBlank()) return null
        return playerBySid(r, s)?.optString("n")
    }

    fun phase(c: Context, conv: String): String = room(c, conv)?.optString("phase") ?: ""

    /** The players still in, in the order they joined. */
    fun stillIn(c: Context, conv: String): List<String> =
        room(c, conv)?.let { r -> live(r).map { it.optString("n") } } ?: emptyList()

    fun intro(c: Context): String = block(
        t(c, "🎡 روليت الإقصاء", "🎡 Elimination roulette"),
        t(c, "لعبة جروب من 3 لـ 12 لاعب", "A group game for 3 to 12 players"),
        tf(c, "البداية: %1 وبعدها كل واحد يكتب %2", "Start: %1 then everyone sends %2", cmd("!ro"), cmd("!ro انضم")),
        tf(c, "البدء: %1", "Begin: %1", cmd("!ro ابدأ")),
        t(c, "البوت يختار لاعب بالقرعة ويمنشنه، واللي يتختار يختار مين يطلع", "The bot picks a player at random and mentions them, and that player names who goes out"),
        t(c, "بعد كل خروج البوت يختار لاعب تاني بالقرعة، واللي خرج مبياخدش دور تاني", "After each exit the bot picks another player at random, and the one who went out never gets the next turn"),
        t(c, "النقاط: +8 للأول، +5 للتاني، +3 للتالت، +1 لأي حد شارك", "Points: +8 first, +5 second, +3 third, +1 for everyone who joined"),
        t(c, "مش دورك؟ متعملش حاجة، البوت بيسمع من صاحب الدور بس", "Not your turn? Nothing happens: the bot listens to the player whose turn it is only"),
        t(c, "اللعبة محتاجة هوية مرسل مؤكدة، فبتشتغل بس على المسار اللي بيوصل معاه رقم المستخدم", "The game needs a confirmed sender identity, so it only runs on the route that carries the user id"),
        tf(c, "الإيقاف: %1", "Stop: %1", cmd("!ro وقف"))
    )
}
