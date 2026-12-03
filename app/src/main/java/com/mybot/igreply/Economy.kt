package com.mybot.igreply

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import kotlin.random.Random

/**
 * Points economy and player identity: shop with titles, achievements, personal stats,
 * the daily quest and 1v1 challenges. Everything lives on the phone, nothing is paid.
 */
object Economy {
    private const val TITLES = "eco_titles_v1"
    private const val OWNED = "eco_owned_v1"
    private const val STATS = "eco_stats_v1"
    private const val BADGES = "eco_badges_v1"
    private const val QUEST = "eco_quest_v1"
    private const val CHAL = "eco_chal_v1"

    private fun lang(c: Context) = Store.getS(c, "lang", "ar")
    private fun t(c: Context, ar: String, en: String) = if (lang(c) == "ar") ar else en

    private fun obj(c: Context, key: String) = try { JSONObject(Store.getS(c, key, "{}")) } catch (e: Exception) { JSONObject() }
    private fun save(c: Context, key: String, o: JSONObject) = Store.setS(c, key, o.toString())
    private fun me(c: Context, name: String) = Users.key(c, name).trim().lowercase()

    data class Title(val ar: String, val en: String, val price: Int)
    val titles = listOf(
        Title("ملك الألعاب 👑", "Game king 👑", 150),
        Title("أسطورة 🌟", "Legend 🌟", 120),
        Title("محقق 🕵️", "Detective 🕵️", 60),
        Title("سريع ⚡", "Speedster ⚡", 40),
        Title("لاعب شاطر ⭐", "Sharp player ⭐", 25),
        Title("مبتدئ لطيف 🌱", "Friendly rookie 🌱", 10)
    )

    private data class Badge(val id: String, val ar: String, val en: String, val need: Int, val kind: String)
    private val badges = listOf(
        Badge("first", "أول فوز 🎖", "First win 🎖", 1, "wins"),
        Badge("w10", "10 انتصارات 🥇", "10 wins 🥇", 10, "wins"),
        Badge("w50", "50 انتصار 🏅", "50 wins 🏅", 50, "wins"),
        Badge("p50", "50 لعبة 🎯", "50 games 🎯", 50, "plays"),
        Badge("streak7", "7 أيام متتالية 🔥", "7 day streak 🔥", 7, "streak")
    )

    // ------------------------------------------------------------------ stats
    private fun statsAll(c: Context) = obj(c, STATS)
    private fun statOf(c: Context, name: String): JSONObject =
        statsAll(c).optJSONObject(me(c, name)) ?: JSONObject()

    private fun putStat(c: Context, name: String, o: JSONObject) {
        val all = statsAll(c)
        all.put(me(c, name), o)
        save(c, STATS, all)
    }

    fun recordPlay(c: Context, name: String, game: String) {
        if (game.isBlank()) return
        val s = statOf(c, name)
        s.put("plays", s.optInt("plays") + 1)
        s.put("last", game)
        val g = s.optJSONObject("games") ?: JSONObject()
        g.put(game, g.optInt(game) + 1)
        s.put("games", g)
        putStat(c, name, s)
    }

    fun recordWin(c: Context, name: String) {
        val s = statOf(c, name)
        s.put("wins", s.optInt("wins") + 1)
        val streak = s.optInt("streak") + 1
        s.put("streak", streak)
        s.put("best", maxOf(streak, s.optInt("best")))
        putStat(c, name, s)
        checkBadges(c, name, s)
    }

    private fun checkBadges(c: Context, name: String, s: JSONObject) {
        val got = obj(c, BADGES)
        val mine = got.optJSONArray(me(c, name)) ?: JSONArray()
        val list = (0 until mine.length()).map { mine.getString(it) }.toMutableList()
        var changed = false
        badges.forEach { b ->
            val v = when (b.kind) {
                "wins" -> s.optInt("wins")
                "plays" -> s.optInt("plays")
                else -> s.optInt("best")
            }
            if (v >= b.need && !list.contains(b.id)) { list.add(b.id); changed = true }
        }
        if (changed) {
            got.put(me(c, name), JSONArray(list))
            save(c, BADGES, got)
        }
    }

    private fun myBadges(c: Context, name: String): List<String> {
        val a = obj(c, BADGES).optJSONArray(me(c, name)) ?: return emptyList()
        return (0 until a.length()).map { a.getString(it) }
    }

    /** Title and badge next to a name, for the leaderboard and results. */
    fun decor(c: Context, name: String): String {
        val title = titleOf(c, name)
        val badge = myBadges(c, name).lastOrNull()?.let { id -> badges.firstOrNull { it.id == id } }
        val mark = badge?.let { if (lang(c) == "ar") it.ar else it.en }?.substringAfterLast(" ")
        return listOfNotNull(title?.let { if (lang(c) == "ar") it.ar else it.en }, mark).joinToString(" ")
    }

    fun titleOf(c: Context, name: String): Title? {
        val id = obj(c, TITLES).optInt(me(c, name), -1)
        return titles.getOrNull(id)
    }

    // ------------------------------------------------------------------ shop
    private fun shop(c: Context, name: String): String {
        val pts = GameEngine.score(c, name)
        val owned = obj(c, OWNED).optJSONArray(me(c, name))?.let { a -> (0 until a.length()).map { a.getInt(it) } } ?: emptyList()
        val current = obj(c, TITLES).optInt(me(c, name), -1)
        val rows = titles.mapIndexed { i, ti ->
            val tag = when {
                i == current -> t(c, "مِلبوس", "wearing")
                owned.contains(i) -> t(c, "مملوك", "owned")
                else -> "${ti.price} " + t(c, "نقطة", "points")
            }
            "${i + 1}) " + (if (lang(c) == "ar") ti.ar else ti.en) + " — " + tag
        }
        return t(c, "🛍 متجر الألقاب", "🛍 Title shop") + "\n\n" +
            t(c, "نقاطك: $pts", "Your points: $pts") + "\n\n" +
            rows.joinToString("\n") + "\n\n" +
            t(c, "للشراء: ", "To buy: ") + cmd("!buy 2") + "\n" +
            t(c, "لخلع اللقب: ", "To remove it: ") + cmd("!title off")
    }

    private fun buy(c: Context, name: String, idx: Int): String {
        val ti = titles.getOrNull(idx) ?: return t(c, "مفيش لقب بالرقم ده. ابعت !shop.", "No title with that number. Send !shop.")
        val pts = GameEngine.score(c, name)
        val ownedAll = obj(c, OWNED)
        val mine = ownedAll.optJSONArray(me(c, name))?.let { a -> (0 until a.length()).map { a.getInt(it) }.toMutableList() } ?: mutableListOf()
        if (!mine.contains(idx)) {
            if (pts < ti.price) return t(c, "محتاج ${ti.price} نقطة وعندك $pts. العب شوية كمان.",
                "You need ${ti.price} points and you have $pts. Play a bit more.")
            GameEngine.award(c, name, -ti.price)
            mine.add(idx)
            ownedAll.put(me(c, name), JSONArray(mine))
            save(c, OWNED, ownedAll)
        }
        val tAll = obj(c, TITLES)
        tAll.put(me(c, name), idx)
        save(c, TITLES, tAll)
        val label = if (lang(c) == "ar") ti.ar else ti.en
        return "✅ " + t(c, "اتلبس اللقب: $label\nهيظهر جنب اسمك في الترتيب.", "Wearing: $label\nIt shows next to your name in the leaderboard.")
    }

    private fun unwear(c: Context, name: String): String {
        val o = obj(c, TITLES)
        o.remove(me(c, name))
        save(c, TITLES, o)
        return t(c, "شلت اللقب. هيظهر اسمك بس.", "Title removed. Just your name now.")
    }

    // ------------------------------------------------------------------ quest
    private fun today(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }

    private fun quest(c: Context, name: String): String {
        val all = obj(c, QUEST)
        val mine = all.optJSONObject(me(c, name)) ?: JSONObject()
        val d = today()
        if (mine.optInt("day") != d) {
            val row = GameBanks.trivia[Random.nextInt(GameBanks.trivia.size)]
            mine.put("day", d).put("i", GameBanks.trivia.indexOf(row)).put("done", false)
            all.put(me(c, name), mine)
            save(c, QUEST, all)
            return t(c, "🗓 تحدي النهارده", "🗓 Today's challenge") + "\n\n" +
                t(c, "جاوب صح وخد 3 نقاط. مرة واحدة كل يوم.", "Answer right for 3 points. Once a day.") + "\n\n" +
                if (lang(c) == "ar") row[0] else row[3]
        }
        if (mine.optBoolean("done")) return t(c, "خلصت تحدي النهارده ✅ تعالى بكرة.", "You already did today's challenge ✅ Come back tomorrow.")
        val row = GameBanks.trivia[mine.optInt("i")]
        return t(c, "🗓 تحدي النهارده", "🗓 Today's challenge") + "\n\n" +
            (if (lang(c) == "ar") row[0] else row[3])
    }

    private fun questAnswer(c: Context, name: String, text: String): String? {
        val all = obj(c, QUEST)
        val mine = all.optJSONObject(me(c, name)) ?: return null
        if (mine.optInt("day") != today() || mine.optBoolean("done")) return null
        val row = GameBanks.trivia.getOrNull(mine.optInt("i")) ?: return null
        val ans = if (lang(c) == "ar") row[1] else row[4]
        if (norm(text) != norm(ans)) return null
        mine.put("done", true)
        all.put(me(c, name), mine)
        save(c, QUEST, all)
        GameEngine.award(c, name, 3)
        return "✅ " + t(c, "صح! +3 نقاط من تحدي النهارده.", "Correct! +3 points from today's challenge.")
    }

    private fun norm(s: String) = s.trim().lowercase()
        .replace("أ", "ا").replace("إ", "ا").replace("آ", "ا").replace("ة", "ه").replace("ى", "ي")

    // ------------------------------------------------------------------ stats page
    private fun myStats(c: Context, name: String): String {
        val s = statOf(c, name)
        val plays = s.optInt("plays")
        val wins = s.optInt("wins")
        val games = s.optJSONObject("games")
        val top = games?.keys()?.asSequence()?.map { it to games.optInt(it) }?.sortedByDescending { it.second }?.firstOrNull()
        val rate = if (plays == 0) 0 else (wins * 100) / plays
        val title = titleOf(c, name)?.let { if (lang(c) == "ar") it.ar else it.en } ?: "-"
        return t(c, "📈 إحصائياتك", "📈 Your stats") + "\n\n" +
            t(c, "• نقاطك: ${GameEngine.score(c, name)}", "• Points: ${GameEngine.score(c, name)}") + "\n" +
            t(c, "• لقبك: $title", "• Title: $title") + "\n" +
            t(c, "• ألعاب لعبتها: $plays", "• Games played: $plays") + "\n" +
            t(c, "• انتصارات: $wins — نسبة الفوز $rate%", "• Wins: $wins — win rate $rate%") + "\n" +
            t(c, "• أحسن سلسلة فوز: ${s.optInt("best")}", "• Best win streak: ${s.optInt("best")}") + "\n" +
            (top?.let { t(c, "• أكتر لعبة: ${it.first} (${it.second} مرة)", "• Favourite game: ${it.first} (${it.second} times)") } ?: t(c, "• لسه ما لعبتش حاجة", "• No games yet"))
    }

    private fun badgeList(c: Context, name: String): String {
        val mine = myBadges(c, name)
        val rows = badges.map { b ->
            val got = mine.contains(b.id)
            (if (got) "✅ " else "🔒 ") + (if (lang(c) == "ar") b.ar else b.en)
        }
        return t(c, "🎖 شاراتك", "🎖 Badges") + "\n\n" + rows.joinToString("\n") + "\n\n" +
            t(c, "الشارات بتتفتح لوحدها مع اللعب.", "Badges unlock on their own as you play.")
    }

    // ------------------------------------------------------------------ challenge
    private fun chalKey(conv: String) = "g:" + conv

    private fun challenge(c: Context, from: String, conv: String, target: String): String {
        val to = target.trim().removePrefix("@").trim()
        if (to.isEmpty()) return t(c, "اكتب اسم الخصم: !challenge @اسم", "Name the opponent: !challenge @name")
        if (norm(to) == norm(from)) return t(c, "مش هتحدي نفسك 🙂", "You cannot challenge yourself 🙂")
        val all = obj(c, CHAL)
        val stake = 5
        all.put(chalKey(conv), JSONObject().put("from", from).put("to", to).put("stake", stake).put("phase", "wait"))
        save(c, CHAL, all)
        return t(c, "⚔️ تحدي من $from لـ $to\nعلى $stake نقاط.\n\n$to يكتب !accept للموافقة، أو !refuse للرفض.",
            "⚔️ $from challenged $to\nFor $stake points.\n\n$to sends !accept to play, or !refuse to decline.")
    }

    private fun accept(c: Context, who: String, conv: String): String? {
        val all = obj(c, CHAL)
        val ch = all.optJSONObject(chalKey(conv)) ?: return null
        if (ch.optString("phase") != "wait") return null
        if (norm(ch.optString("to")) != norm(who)) return t(c, "التحدي ده مش ليك.", "That challenge is not for you.")
        val row = GameBanks.trivia[Random.nextInt(GameBanks.trivia.size)]
        ch.put("phase", "q").put("i", GameBanks.trivia.indexOf(row))
        all.put(chalKey(conv), ch)
        save(c, CHAL, all)
        return t(c, "⚔️ بدأ التحدي!\nسؤال لـ $who:", "⚔️ Challenge on!\nQuestion for $who:") + "\n\n" +
            (if (lang(c) == "ar") row[0] else row[3]) + "\n\n" +
            t(c, "لو جاوبت صح في أول رسالة تكسب، ولو غلط الخصم يكسب.", "Answer right in your next message to win. A wrong answer gives the win to your opponent.")
    }

    private fun answer(c: Context, who: String, conv: String, text: String): String? {
        val all = obj(c, CHAL)
        val ch = all.optJSONObject(chalKey(conv)) ?: return null
        if (ch.optString("phase") != "q") return null
        if (norm(ch.optString("to")) != norm(who)) return null
        val row = GameBanks.trivia.getOrNull(ch.optInt("i")) ?: return null
        val ans = if (lang(c) == "ar") row[1] else row[4]
        val stake = ch.optInt("stake", 5)
        val from = ch.optString("from")
        val ok = norm(text) == norm(ans)
        val winner = if (ok) who else from
        val loser = if (ok) from else who
        all.remove(chalKey(conv))
        save(c, CHAL, all)
        val pay = minOf(stake, maxOf(GameEngine.score(c, loser), 0))
        if (pay > 0) GameEngine.award(c, loser, -pay)
        GameEngine.award(c, winner, pay)
        return t(c, "🏆 الفايز: $winner\nخد $pay نقطة من $loser.\nالإجابة كانت: $ans",
            "🏆 Winner: $winner\nTakes $pay points from $loser.\nThe answer was: $ans")
    }

    private fun refuse(c: Context, who: String, conv: String): String? {
        val all = obj(c, CHAL)
        val ch = all.optJSONObject(chalKey(conv)) ?: return null
        if (norm(ch.optString("to")) != norm(who)) return null
        all.remove(chalKey(conv))
        save(c, CHAL, all)
        return t(c, "تم رفض التحدي. مفيش نقاط اتغيرت.", "Challenge declined. No points moved.")
    }

    // ------------------------------------------------------------------ developer card
    fun devCard(c: Context): String {
        val ig = Store.getS(c, "devIg", "uv.rs")
        val tt = Store.getS(c, "devTt", ig)
        val dc = Store.getS(c, "devDc", "okv_")
        return block(t(c, "👨‍💻 المطور", "👨‍💻 Developer"),
            t(c, "إنستجرام: ", "Instagram: ") + "@$ig",
            t(c, "تيك توك: ", "TikTok: ") + "@$tt",
            t(c, "ديسكورد: ", "Discord: ") + dc,
            t(c, "تابعني لو التطبيق عجبك 🙂", "Say hi if you like the app 🙂"))
    }

    // ------------------------------------------------------------------ entry
    val commands = setOf("!shop", "!buy", "!title", "!mystats", "!badges", "!quest", "!challenge", "!accept", "!refuse", "!dev", "!developer")
    fun isCmd(cmd: String) = cmd in commands

    fun handle(c: Context, sender: String, conv: String, message: String): String? {
        val text = message.trim()
        if (text.isEmpty()) return null
        val cmd = text.split(Regex("\\s+")).first().lowercase()
        val rest = text.substringAfter(" ", "").trim()
        if (!cmd.startsWith("!")) return questAnswer(c, sender, text)
        when (cmd) {
            "!shop" -> return shop(c, sender)
            "!buy" -> return buy(c, sender, (rest.toIntOrNull() ?: 0) - 1)
            "!title" -> return if (rest.lowercase() == "off" || rest == "مسح") unwear(c, sender)
                else titleOf(c, sender)?.let { t(c, "لقبك الحالي: ", "Your title: ") + (if (lang(c) == "ar") it.ar else it.en) } ?: t(c, "مفيش لقب. ابعت !shop.", "No title yet. Send !shop.")
            "!mystats" -> return myStats(c, sender)
            "!badges" -> return badgeList(c, sender)
            "!quest" -> return quest(c, sender)
            "!challenge" -> return challenge(c, sender, conv, rest)
            "!accept" -> return accept(c, sender, conv) ?: t(c, "مفيش تحدي مستني موافقتك.", "No challenge waiting for you.")
            "!refuse" -> return refuse(c, sender, conv) ?: t(c, "مفيش تحدي مستني موافقتك.", "No challenge waiting for you.")
            "!dev", "!developer" -> return devCard(c)
        }
        return null
    }
}
