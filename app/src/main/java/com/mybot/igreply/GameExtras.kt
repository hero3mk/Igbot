package com.mybot.igreply

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.TimeZone
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * More solo and group games, how-to texts, the games menu and the points system.
 * Everything is stored on the phone (SharedPreferences). No server.
 */
object GameExtras {
    private const val STATE_KEY = "replix_extra_states_v1"
    private const val PARTY_KEY = "replix_party_v1"
    private const val DAILY_KEY = "replix_daily_v1"

    private fun lang(c: Context) = Store.getS(c, "lang", "ar")
    private fun t(c: Context, ar: String, en: String) = if (lang(c) == "ar") ar else en

    // ---------------------------------------------------------------- points
    fun allScores(c: Context): Map<String, Int> {
        val o = try { JSONObject(Store.getS(c, "replix_game_scores_v2", "{}")) } catch (e: Exception) { JSONObject() }
        val m = HashMap<String, Int>()
        val it = o.keys()
        while (it.hasNext()) {
            val k = it.next()
            // never list a chat name as a player
            if (!k.startsWith("__") && !Users.isGroupTitle(c, k)) m[k] = o.optInt(k, 0)
        }
        return m
    }

    fun level(points: Int) = 1 + sqrt(points / 2.0).toInt()

    /** The leaderboard shows the registered @username, or the display name when nobody registered it. */
    private fun at(c: Context, name: String) = Users.at(c, name)

    fun title(c: Context, lvl: Int) = when {
        lvl >= 12 -> t(c, "أسطورة 👑", "Legend 👑")
        lvl >= 8 -> t(c, "محترف 🔥", "Pro 🔥")
        lvl >= 5 -> t(c, "لاعب شاطر ⭐", "Skilled ⭐")
        lvl >= 3 -> t(c, "لاعب 🎮", "Player 🎮")
        else -> t(c, "مبتدئ 🌱", "Rookie 🌱")
    }

    private fun profile(c: Context, sender: String): String {
        val all = allScores(c)
        val p = all[sender] ?: 0
        val lvl = level(p)
        val needed = 2 * lvl * lvl - p
        val rank = all.values.count { it > p } + 1
        val streak = daily(c).optJSONObject(sender)?.optInt("streak", 0) ?: 0
        return t(c,
            "👤 ${at(c, sender)}\n🏆 النقاط: $p\n📈 المستوى: $lvl (${title(c, lvl)})\n⬆️ باقي $needed نقطة للمستوى الجاي\n🥇 ترتيبك: $rank من ${maxOf(all.size, 1)}\n🔥 أيام متتالية: $streak",
            "👤 ${at(c, sender)}\n🏆 Points: $p\n📈 Level: $lvl (${title(c, lvl)})\n⬆️ $needed points to the next level\n🥇 Rank: $rank of ${maxOf(all.size, 1)}\n🔥 Daily streak: $streak")
    }

    private fun top(c: Context): String {
        val l = allScores(c).entries.sortedByDescending { it.value }.take(10)
        if (l.isEmpty()) return t(c, "لسه مفيش نقاط. ابعت !games وابدأ.", "No points yet. Send !games to start.")
        val medals = listOf("🥇", "🥈", "🥉")
        return t(c, "🏆 المتصدرين\n", "🏆 Leaderboard\n") + l.mapIndexed { i, e ->
            "${medals.getOrElse(i) { "${i + 1}." }} ${Economy.decor(c, e.key).let { d -> if (d.isBlank()) "" else "$d " }}${at(c, e.key)} — ${e.value} (Lv ${level(e.value)})"
        }.joinToString("\n")
    }

    private fun daily(c: Context): JSONObject =
        try { JSONObject(Store.getS(c, DAILY_KEY, "{}")) } catch (e: Exception) { JSONObject() }

    private fun today(): Long {
        val now = System.currentTimeMillis()
        return (now + TimeZone.getDefault().getOffset(now)) / 86_400_000L
    }

    private fun claimDaily(c: Context, sender: String): String {
        val all = daily(c)
        val me = all.optJSONObject(sender) ?: JSONObject()
        val last = me.optLong("day", -10)
        val d = today()
        if (last == d) return t(c, "خدت مكافأة النهارده. تعالى بكرة 🎁", "You already claimed today. Come back tomorrow 🎁")
        val streak = if (last == d - 1) me.optInt("streak", 0) + 1 else 1
        val bonus = minOf(2 + streak, 10)
        me.put("day", d).put("streak", streak)
        all.put(sender, me)
        Store.setS(c, DAILY_KEY, all.toString())
        GameEngine.addScore(c, sender, bonus)
        return t(c, "🎁 مكافأة يومية: +$bonus نقطة! أيام متتالية: $streak", "🎁 Daily bonus: +$bonus points! Streak: $streak days")
    }

    // ---------------------------------------------------------------- menus
    /** One small card per game: goal, how to play, reward, and the exact command. */
    private fun hc(head: String, vararg rows: String) = block(head, *rows)

    fun menu(c: Context, page: String = ""): String {
        val pg = page.trim().lowercase().removePrefix("!")
        return when (pg) {
            "solo", "1" -> cmdPage(t(c, "👤 ألعاب فردية", "👤 Solo games"), listOf(
                "!guess" to t(c, "خمّن الرقم اللي في دماغي", "guess my number"),
                "!rps" to t(c, "حجر ورقة مقص", "rock paper scissors"),
                "!trivia" to t(c, "سؤال معلومات عامة", "general knowledge"),
                "!emoji" to t(c, "فك شفرة الإيموجي", "guess the emoji"),
                "!scramble" to t(c, "رتب الحروف المبعثرة", "unscramble the word"),
                "!math" to t(c, "مسألة حساب سريعة", "quick math"),
                "!truefalse" to t(c, "صح ولا غلط", "true or false"),
                "!wordchain" to t(c, "سلسلة كلمات", "word chain"),
                "!xo" to t(c, "إكس أو ضد البوت", "tic tac toe"),
                "!hangman" to t(c, "المشنقة، عربي أو إنجليزي", "hangman, Arabic or English"),
                "!riddle" to t(c, "لغز", "riddle"),
                "!hilo" to t(c, "أعلى ولا أقل", "higher or lower"),
                "!seq" to t(c, "كمّل المتتالية", "finish the sequence"),
                "!capital" to t(c, "عواصم الدول", "country capitals"),
                "!quiz" to t(c, "أسئلة ورا بعض", "quiz streak"),
                "!sticks" to t(c, "21 عود", "21 sticks"),
                "!duel" to t(c, "مبارزة أرقام", "number duel"),
                "!flags" to t(c, "اعرف الدولة من علمها", "name the flag"),
                "!odd" to t(c, "المختلف في الإيموجي", "odd one out"),
                "!missing" to t(c, "الحرف الناقص", "missing letter"),
                "!memory" to t(c, "الذاكرة والترتيب", "memory order"),
                "!count" to t(c, "عدد حروف الكلمة", "letter count"),
                "!bj" to t(c, "بلاك جاك 21", "blackjack 21"),
                "!typing" to t(c, "اكتب الجملة زي ما هي", "type it exactly"),
                "!reverse" to t(c, "اقلب الكلمة", "reverse the word"),
                "!sort" to t(c, "رتب الأرقام", "sort the numbers"),
                "!clock" to t(c, "اقرا الساعة", "read the clock"))
            )
            "group", "2" -> cmdPage(t(c, "👥 ألعاب جماعية", "👥 Group games"), listOf(
                "!mafia" to t(c, "مافيا، والشرح", "mafia, and the help"),
                "!party" to t(c, "مسابقة جماعية، والشرح", "party quiz, and the help"),
                "!poll" to t(c, "اعمل تصويت في الجروب", "start a group poll"),
                "!v" to t(c, "صوّت في التصويت", "vote in the poll"),
                "!pollend" to t(c, "اعرض نتيجة التصويت", "show the poll result"),
                "!bomb" to t(c, "قنبلة الحروف", "letter bomb"),
                "!truth" to t(c, "سؤال صراحة", "truth question"),
                "!dare" to t(c, "تحدي جرأة", "dare"),
                "!wyr" to t(c, "تفضل إيه", "would you rather"),
                "!pick" to t(c, "اختار من اختيارات", "pick one option"),
                "!challenge" to t(c, "تحدي لاعب على 5 نقاط", "challenge a player for 5 points"))
            )
            "quick", "3" -> cmdPage(t(c, "🎲 أوامر سريعة", "🎲 Quick commands"), listOf(
                "!coin" to t(c, "رمي عملة", "flip a coin"),
                "!dice" to t(c, "رمي نرد", "roll a dice"),
                "!8ball" to t(c, "اسأل كرة الحظ", "ask the magic ball"),
                "!fact" to t(c, "معلومة غريبة", "a random fact"))
            )
            "tools", "4" -> Tools.menu(c)
            "points", "5" -> cmdPage(t(c, "🏆 نقاطك", "🏆 Your points"), listOf(
                "!score" to t(c, "نقاطك الحالية", "your points"),
                "!profile" to t(c, "مستواك وترتيبك", "your level and rank"),
                "!top" to t(c, "أفضل 10 لاعبين", "top 10 players"),
                "!daily" to t(c, "مكافأة كل يوم", "daily bonus"),
                "!quest" to t(c, "تحدي النهارده (+3 نقاط)", "today's challenge (+3 points)"),
                "!shop" to t(c, "متجر الألقاب بالنقاط", "title shop, pay with points"),
                "!mystats" to t(c, "إحصائياتك وأكتر لعبة بتحبها", "your stats and favourite game"),
                "!badges" to t(c, "الشارات اللي فتحتها", "badges you unlocked"),
                "!me" to t(c, "سجّل يوزرك للمنشن", "register your username"),
                "!game stop" to t(c, "إيقاف اللعبة الحالية", "stop the running game"))
            )
            else -> t(c,
                "🎮 الألعاب\n\n" +
                    "اختر القسم:\n\n" +
                    cmd("!games solo") + "  ألعاب فردية\n" +
                    cmd("!games group") + "  ألعاب جماعية\n" +
                    cmd("!games quick") + "  أوامر سريعة\n" +
                    cmd("!games tools") + "  أدوات\n" +
                    cmd("!games points") + "  نقاطي\n\n" +
                    "📖 لشرح أي لعبة:\n" +
                    "اكتب " + cmd("!howto") + " وبعدها اسم اللعبة\n" +
                    "مثال: " + cmd("!howto") + " المشنقة",
                "🎮 Games\n\n" +
                    "Pick a section:\n\n" +
                    cmd("!games solo") + "  solo games\n" +
                    cmd("!games group") + "  group games\n" +
                    cmd("!games quick") + "  quick commands\n" +
                    cmd("!games tools") + "  tools\n" +
                    cmd("!games points") + "  my points\n\n" +
                    "📖 How to play a game:\n" +
                    "Send " + cmd("!howto") + " then the game name\n" +
                    "Example: " + cmd("!howto hangman"))
        }
    }

    fun intro(c: Context, key: String): String? = when (key) {
        "guess" -> t(c,
            hc("🎯 تخمين الرقم", "🎯 الهدف: تعرف الرقم اللي اخترته", "⌨️ ابعت تخمينك: رقم من 1 لـ 100", "💡 هقولك أكبر ولا أصغر", "🏆 المكسب: نقطة", "▶ ابدأ: !guess"),
            hc("🎯 Number guess", "🎯 Goal: find my number", "⌨️ Send a guess: 1 to 100", "💡 I say higher or lower", "🏆 Reward: 1 point", "▶ Start: !guess"))
        "rps" -> t(c,
            hc("✊ حجر ورقة مقص", "🎯 الهدف: تكسب البوت", "⌨️ ابعت: حجر أو ورقة أو مقص", "🏆 المكسب: نقطة", "▶ ابدأ: !rps"),
            hc("✊ Rock paper scissors", "🎯 Goal: beat the bot", "⌨️ Send: rock, paper or scissors", "🏆 Reward: 1 point", "▶ Start: !rps"))
        "trivia" -> t(c,
            hc("🧠 معلومات عامة", "🎯 الهدف: تجاوب سؤال", "⌨️ ابعت الإجابة بالنص", "🏆 المكسب: نقطة", "▶ ابدأ: !trivia"),
            hc("🧠 Trivia", "🎯 Goal: answer the question", "⌨️ Send the answer as text", "🏆 Reward: 1 point", "▶ Start: !trivia"))
        "emoji" -> t(c,
            hc("😎 فك الإيموجي", "🎯 الهدف: تعرف المعنى", "⌨️ ابعت الكلمة المقصودة", "🏆 المكسب: نقطة", "▶ ابدأ: !emoji"),
            hc("😎 Emoji riddle", "🎯 Goal: guess the meaning", "⌨️ Send the word", "🏆 Reward: 1 point", "▶ Start: !emoji"))
        "scramble" -> t(c,
            hc("🔤 حروف مبعثرة", "🎯 الهدف: ترتب الحروف", "⌨️ ابعت الكلمة الصح", "🏆 المكسب: نقطة", "▶ ابدأ: !scramble"),
            hc("🔤 Scrambled word", "🎯 Goal: fix the letters", "⌨️ Send the right word", "🏆 Reward: 1 point", "▶ Start: !scramble"))
        "math" -> t(c,
            hc("➗ حساب سريع", "🎯 الهدف: تحل المسألة", "⌨️ ابعت الناتج رقم", "🏆 المكسب: نقطة", "▶ ابدأ: !math"),
            hc("➗ Quick math", "🎯 Goal: solve the sum", "⌨️ Send the number", "🏆 Reward: 1 point", "▶ Start: !math"))
        "tf" -> t(c,
            hc("✅ صح ولا غلط", "🎯 الهدف: تحكم على الجملة", "⌨️ ابعت: صح أو غلط", "🏆 المكسب: نقطة", "▶ ابدأ: !truefalse"),
            hc("✅ True or false", "🎯 Goal: judge the sentence", "⌨️ Send: true or false", "🏆 Reward: 1 point", "▶ Start: !truefalse"))
        "wordchain" -> t(c,
            hc("🔗 سلسلة كلمات", "🎯 الهدف: سلسلة متصلة", "⌨️ ابعت كلمة تبدأ بآخر حرف", "🏆 المكسب: نقطة", "▶ ابدأ: !wordchain"),
            hc("🔗 Word chain", "🎯 Goal: keep the chain", "⌨️ Send a word starting with the last letter", "🏆 Reward: 1 point", "▶ Start: !wordchain"))
        "xo" -> t(c,
            hc("⭕ إكس أو", "🎯 الهدف: تغلب البوت", "⌨️ ابعت رقم الخانة من 1 لـ 9", "🏆 المكسب: نقطتين", "▶ ابدأ: !xo"),
            hc("⭕ Tic tac toe", "🎯 Goal: beat the bot", "⌨️ Send a cell number 1 to 9", "🏆 Reward: 2 points", "▶ Start: !xo"))
        "hangman" -> t(c,
            hc("🪢 المشنقة", "🎯 الهدف: تعرف الكلمة المخفية", "⌨️ ابعت حرف واحد كل مرة", "❤️ عندك 6 أخطاء", "🏆 المكسب: 3 نقاط", "🇪🇬 كلمة عربي: !hangman", "🇬🇧 كلمة إنجليزي: !hangman en"),
            hc("🪢 Hangman", "🎯 Goal: find the hidden word", "⌨️ Send one letter at a time", "❤️ 6 mistakes allowed", "🏆 Reward: 3 points", "🇬🇧 English word: !hangman en", "🇪🇬 Arabic word: !hangman ar"))
        "riddle" -> t(c,
            hc("🧩 لغز", "🎯 الهدف: تحل اللغز", "⌨️ ابعت الإجابة", "🏆 المكسب: نقطتين", "▶ ابدأ: !riddle"),
            hc("🧩 Riddle", "🎯 Goal: solve it", "⌨️ Send the answer", "🏆 Reward: 2 points", "▶ Start: !riddle"))
        "hilo" -> t(c,
            hc("🔢 أعلى أو أقل", "🎯 الهدف: تتوقع الرقم الجاي", "⌨️ ابعت: أعلى أو أقل", "💥 غلطة واحدة تخلص", "🏆 المكسب: نقطة لكل توقع صح", "▶ ابدأ: !hilo"),
            hc("🔢 Higher or lower", "🎯 Goal: predict the next number", "⌨️ Send: higher or lower", "💥 One miss ends it", "🏆 Reward: 1 point per correct guess", "▶ Start: !hilo"))
        "seq" -> t(c,
            hc("📈 المتتالية", "🎯 الهدف: تكمل النمط", "⌨️ ابعت الرقم الجاي", "🏆 المكسب: نقطتين", "▶ ابدأ: !seq"),
            hc("📈 Sequence", "🎯 Goal: complete the pattern", "⌨️ Send the next number", "🏆 Reward: 2 points", "▶ Start: !seq"))
        "capital" -> t(c,
            hc("🌍 العواصم", "🎯 الهدف: تعرف العاصمة", "⌨️ ابعت اسم العاصمة", "🏆 المكسب: نقطة", "▶ ابدأ: !capital"),
            hc("🌍 Capitals", "🎯 Goal: name the capital", "⌨️ Send the capital", "🏆 Reward: 1 point", "▶ Start: !capital"))
        "sticks" -> t(c,
            hc("🪵 21 عود", "🎯 الهدف: البوت ياخد آخر عود", "⌨️ خد 1 أو 2 أو 3 كل دور", "🏆 المكسب: نقطتين", "▶ ابدأ: !sticks"),
            hc("🪵 21 sticks", "🎯 Goal: make the bot take the last stick", "⌨️ Take 1, 2 or 3 each turn", "🏆 Reward: 2 points", "▶ Start: !sticks"))
        "duel" -> t(c,
            hc("⚔️ مبارزة أرقام", "🎯 الهدف: رقمك أكبر من رقم البوت", "⌨️ ابعت رقم من 1 لـ 10", "🏆 المكسب: نقطة", "▶ ابدأ: !duel"),
            hc("⚔️ Number duel", "🎯 Goal: beat the bot's number", "⌨️ Send a number 1 to 10", "🏆 Reward: 1 point", "▶ Start: !duel"))
        "quiz" -> t(c,
            hc("🧠 أسئلة ورا بعض", "🎯 الهدف: أطول سلسلة إجابات صح", "⌨️ ابعت رقم الاختيار أو النص", "💥 غلطة واحدة توقف", "🏆 المكسب: نقطة لكل إجابة", "▶ ابدأ: !quiz"),
            hc("🧠 Quiz streak", "🎯 Goal: longest correct run", "⌨️ Send the choice number or the text", "💥 One miss ends it", "🏆 Reward: 1 point per answer", "▶ Start: !quiz"))
        else -> null
    }

    private val introAlias = mapOf("truefalse" to "tf", "mafia" to "", "party" to "")
    /** Arabic and shorthand names, so "!howto المشنقة" works like "!howto hangman". */
    private val arAlias = mapOf(
        "المشنقة" to "hangman", "مشنقة" to "hangman",
        "تخمين" to "guess", "الرقم" to "guess", "خمن" to "guess",
        "حجر" to "rps", "ورقة" to "rps",
        "معلومات" to "trivia", "عامة" to "trivia",
        "ايموجي" to "emoji", "إيموجي" to "emoji",
        "حروف" to "scramble", "بعثرة" to "scramble",
        "حساب" to "math", "رياضة" to "math",
        "صح" to "tf", "صح-غلط" to "tf",
        "سلسلة" to "wordchain", "كلمات" to "wordchain",
        "اكس" to "xo", "إكس" to "xo",
        "لغز" to "riddle", "الغاز" to "riddle",
        "اعلى" to "hilo", "أعلى" to "hilo",
        "متتالية" to "seq",
        "عواصم" to "capital",
        "اسئلة" to "quiz", "أسئلة" to "quiz",
        "عود" to "sticks", "اعواد" to "sticks",
        "مبارزة" to "duel",
        "اعلام" to "flags", "أعلام" to "flags",
        "مختلف" to "odd",
        "ناقص" to "missing",
        "ذاكرة" to "memory",
        "عدد" to "count",
        "بلاك" to "bj", "جاك" to "bj",
        "اكتب" to "typing", "كتابة" to "typing",
        "اقلب" to "reverse", "عكس" to "reverse",
        "رتب" to "sort", "ترتيب" to "sort",
        "ساعة" to "clock",
        "مافيا" to "mafia",
        "مسابقة" to "party",
        "تصويت" to "poll",
        "قنبلة" to "bomb",
        "صراحة" to "truth",
        "جرأة" to "dare",
        "تفضل" to "wyr",
        "اختار" to "pick",
        "يوزر" to "me", "حسابي" to "me",
        "متجر" to "shop", "نقاط" to "score", "نقطتي" to "score",
        "المطور" to "dev", "مطور" to "dev"
    )

    private fun howto(c: Context, raw: String): String {
        val arg = raw.trim().removePrefix("!").trim()
        val key0 = arAlias[arg] ?: arg
        val k = introAlias[key0] ?: key0
        if (k == "mafia") return MafiaEngine.help(c)
        if (k == "party") return partyHelp(c)
        if (k == "me") return Users.help(c)
        if (k == "shop") return Economy.handle(c, "", "", "!shop") ?: ""
        if (k == "dev") return Economy.devCard(c)
        return intro(c, k) ?: GamePack.howto(c, k) ?: Tools.howto(c, k)
            ?: t(c, "مفيش لعبة بالاسم ده. ابعت !games للقائمة.", "No such game. Send !games for the list.")
    }

    /** One line telling people the exact shape of the how-to command, with a real example. */
    fun howtoLine(c: Context): String = t(c,
        "📖 لشرح أي لعبة: اكتب " + cmd("!howto") + " وبعدها اسم اللعبة\nمثال: " + cmd("!howto") + " المشنقة",
        "📖 How to play a game: send " + cmd("!howto") + " then the game name\nExample: " + cmd("!howto hangman"))

    // ---------------------------------------------------------------- banks
    private data class Riddle(val qAr: String, val qEn: String, val a: List<String>)
    private val riddles0 = listOf(
        Riddle("حاجة كل ما تاخد منها تكبر. إيه هي؟", "The more you take from it, the bigger it gets. What is it?", listOf("حفرة", "hole")),
        Riddle("ليها مفاتيح وملهاش أقفال، وليها مساحة وملهاش غرفة. إيه هي؟", "It has keys but no locks, space but no room. What is it?", listOf("كيبورد", "لوحة المفاتيح", "keyboard")),
        Riddle("بتمشي من غير رجلين وبتبكي من غير عينين. إيه هي؟", "It flies without wings and cries without eyes. What is it?", listOf("سحابة", "سحاب", "cloud")),
        Riddle("كل ما تجري بتبقى أقصر. إيه هي؟", "I get shorter the more I burn. What am I?", listOf("شمعة", "candle")),
        Riddle("بيت ملوش أبواب ولا شبابيك. إيه هو؟", "A house with no doors or windows. What is it?", listOf("بيضة", "egg")),
        Riddle("بتتكلم كل اللغات من غير ما تتعلمها. إيه هي؟", "I speak every language without learning. What am I?", listOf("صدى", "echo")),
        Riddle("ليها أسنان ومبتعضش. إيه هي؟", "It has teeth but cannot bite. What is it?", listOf("مشط", "comb")),
        Riddle("شهر فيه 28 يوم، كام شهر فيهم 28 يوم؟", "How many months have 28 days?", listOf("12", "اتناشر", "اثنا عشر", "twelve"))
    )
    private val words0 = listOf("مدرسة", "كمبيوتر", "سيارة", "طيارة", "شجرة", "مفتاح", "قمر", "حديقة", "كتاب", "موبايل", "pizza", "winter", "snow", "guitar", "planet")
    private data class Cap(val ar: String, val en: String, val capAr: String, val capEn: String)
    private val caps0 = listOf(
        Cap("مصر", "Egypt", "القاهرة", "Cairo"), Cap("السعودية", "Saudi Arabia", "الرياض", "Riyadh"),
        Cap("فرنسا", "France", "باريس", "Paris"), Cap("اليابان", "Japan", "طوكيو", "Tokyo"),
        Cap("ألمانيا", "Germany", "برلين", "Berlin"), Cap("إيطاليا", "Italy", "روما", "Rome"),
        Cap("إسبانيا", "Spain", "مدريد", "Madrid"), Cap("تركيا", "Turkey", "أنقرة", "Ankara"),
        Cap("المغرب", "Morocco", "الرباط", "Rabat"), Cap("الإمارات", "UAE", "أبو ظبي", "Abu Dhabi"),
        Cap("كندا", "Canada", "أوتاوا", "Ottawa"), Cap("البرازيل", "Brazil", "برازيليا", "Brasilia")
    )
    private val truths0 = listOf(
        "إيه أكتر حاجة بتخاف منها؟|What is your biggest fear?",
        "آخر كذبة قلتها كانت إيه؟|What was your last lie?",
        "مين آخر شخص بحثت عنه في إنستجرام؟|Who did you last look up on Instagram?",
        "إيه أغرب أكلة جربتها؟|What is the weirdest food you tried?",
        "إيه أكتر موقف محرج حصلك؟|What is your most embarrassing moment?")
    private val dares0 = listOf(
        "ابعت ستيكر أو إيموجي مضحك للجروب.|Send a funny emoji to the group.",
        "اتكلم بلهجة تانية في 3 رسايل.|Write 3 messages in a different accent.",
        "غيّر صورتك لحاجة مضحكة ساعة.|Change your picture to something silly for an hour.",
        "ابعت أغنية بتحبها وقول ليه.|Send a song you love and say why.")
    private val wyrs0 = listOf(
        "تفضل تعيش في الشتا طول السنة ولا الصيف طول السنة؟|Live in winter all year or summer all year?",
        "تفضل تطير ولا تبقى مش مرئي؟|Be able to fly or be invisible?",
        "تفضل تسافر للماضي ولا للمستقبل؟|Travel to the past or the future?",
        "تفضل بيتزا طول عمرك ولا برجر طول عمرك؟|Eat pizza forever or burgers forever?")
    private val facts0 = listOf(
        "العسل مبيبوظش أبدًا 🍯|Honey never spoils 🍯",
        "الأخطبوط له 3 قلوب 🐙|An octopus has 3 hearts 🐙",
        "الموز نبات توتي وليس فاكهة عادية 🍌|Bananas are berries 🍌",
        "رقاقة الثلج كل واحدة مختلفة ❄️|Every snowflake is different ❄️")

    private val riddles get() = riddles0 + GameBanks.riddles.map { Riddle(it[0], it[1], listOf(it[2], it[3])) }
    private val words get() = words0 + GameBanks.words
    /** Hangman picks from the language the player asked for, so an Arabic round never serves an English word. */
    private val arWords get() = words.filter { w -> w.any { it in '\u0600'..'\u06FF' } }
    private val enWords get() = words.filter { w -> w.all { it.code < 128 } }
    private val caps get() = caps0 + GameBanks.caps.map { Cap(it[0], it[1], it[2], it[3]) }
    private val truths get() = truths0 + GameBanks.truths
    private val dares get() = dares0 + GameBanks.dares
    private val wyrs get() = wyrs0 + GameBanks.wyrs
    private val facts get() = facts0 + GameBanks.facts
    private val balls = listOf("أكيد ✅|Definitely ✅", "مش متأكد 🤔|Not sure 🤔", "لأ ❌|No ❌", "ممكن 😏|Maybe 😏", "اسأل تاني بعدين 🔮|Ask again later 🔮")

    private fun pick(c: Context, l: List<String>): String {
        val parts = l.random().split("|")
        return if (lang(c) == "ar") parts[0] else parts.getOrElse(1) { parts[0] }
    }

    // ---------------------------------------------------------------- state
    private fun states(c: Context) = try { JSONObject(Store.getS(c, STATE_KEY, "{}")) } catch (e: Exception) { JSONObject() }
    private fun putState(c: Context, s: String, o: JSONObject?) {
        val all = states(c); if (o == null) all.remove(s) else all.put(s, o); Store.setS(c, STATE_KEY, all.toString())
    }

    private fun norm(s: String) = s.trim().lowercase().replace("أ", "ا").replace("إ", "ا").replace("آ", "ا").replace("ة", "ه").replace("ى", "ي")

    private val cmds = setOf("!hangman", "!sticks", "!duel", "!quiz", "!riddle", "!hilo", "!seq", "!capital", "!truth", "!dare", "!wyr", "!pick", "!8ball", "!fact",
        "!profile", "!top", "!daily", "!score", "!howto", "!games", "!game", "!party", "!pjoin", "!pstart", "!pstatus", "!a", "!mafia", "!join", "!start", "!role",
        "!kill", "!save", "!check", "!vote", "!status", "!coin", "!dice")

    fun handle(c: Context, sender: String, message: String): String? {
        val t0 = message.trim()
        val parts = t0.split(Regex("\\s+"))
        val cmd = parts.firstOrNull()?.lowercase() ?: return null
        val rest = t0.substringAfter(" ", "").trim()
        val st = states(c).optJSONObject(sender)

        if (cmd == "!games" || cmd == "!game" && rest.isEmpty() || cmd == "/games") return menu(c, rest)
        if (cmd == "!game" && (rest == "stop" || rest == "quit")) { if (st != null) { putState(c, sender, null); return t(c, "تم إنهاء اللعبة.", "Game stopped.") }; return null }
        if (cmd == "!score" || cmd == "!profile") return profile(c, sender)
        if (cmd == "!top") return top(c)
        if (cmd == "!daily") return claimDaily(c, sender)
        if (cmd == "!howto" || cmd == "!help") return if (rest.isEmpty()) menu(c) else howto(c, rest.lowercase().removePrefix("!"))

        // party quiz commands
        when (cmd) {
            "!party" -> return if (rest.lowercase() == "help") partyHelp(c) else partyCreate(c, sender)
            "!pjoin" -> return partyJoin(c, sender, rest.uppercase())
            "!pstart" -> return partyStart(c, sender, rest.uppercase())
            "!pstatus" -> return partyStatus(c, sender, rest.uppercase())
            "!a" -> partyAnswer(c, sender, rest)?.let { return it }
        }

        if (cmd.startsWith("!") && cmd !in cmds && !GamePack.isCmd(cmd) && !Tools.isCmd(cmd) && !Economy.isCmd(cmd) && !Mine.isCmd(cmd) && st != null) putState(c, sender, null)

        when (cmd) {
            "!truth" -> return "🫣 " + pick(c, truths)
            "!dare" -> return "😈 " + pick(c, dares)
            "!wyr" -> return "🤔 " + pick(c, wyrs)
            "!fact" -> return "💡 " + pick(c, facts)
            "!8ball" -> return "🔮 " + pick(c, balls)
            "!pick" -> {
                val opts = rest.split(",", "،").map { it.trim() }.filter { it.isNotEmpty() }
                return if (opts.size < 2) t(c, "اكتب اختيارات بينها فاصلة. مثال: !pick بيتزا, برجر", "Send options with commas. Example: !pick pizza, burger")
                else "🎯 " + opts.random()
            }
            "!hangman" -> {
                // the word language is explicit: !hangman ar / !hangman en, otherwise the app language
                val want = when (rest.lowercase()) {
                    "en", "english", "انجليزي", "إنجليزي", "انجليزى" -> "en"
                    "ar", "arabic", "عربي", "عربى" -> "ar"
                    else -> lang(c)
                }
                val w = (if (want == "en") enWords else arWords).random()
                val st = JSONObject().put("type", "hangman").put("w", w).put("g", "").put("wrong", 0).put("lg", want)
                putState(c, sender, st)
                return intro(c, "hangman") + "\n\n" + hangView(c, st)
            }
            "!riddle" -> {
                val i = Random.nextInt(riddles.size); val r = riddles[i]
                putState(c, sender, JSONObject().put("type", "riddle").put("i", i))
                return intro(c, "riddle") + "\n\n🧩 " + t(c, r.qAr, r.qEn)
            }
            "!hilo" -> {
                val n = Random.nextInt(1, 101)
                putState(c, sender, JSONObject().put("type", "hilo").put("n", n).put("s", 0))
                return intro(c, "hilo") + "\n\n🔢 $n"
            }
            "!seq" -> return startSeq(c, sender)
            "!sticks" -> {
                putState(c, sender, JSONObject().put("type", "sticks").put("n", 21))
                return intro(c, "sticks") + "\n\n🪵 21"
            }
            "!duel" -> {
                putState(c, sender, JSONObject().put("type", "duel"))
                return intro(c, "duel") + "\n\n⚔️ " + t(c, "ابعت رقم من 1 لـ 10", "Send a number from 1 to 10")
            }
            "!quiz" -> {
                val i = Random.nextInt(GameBanks.trivia.size)
                putState(c, sender, JSONObject().put("type", "quiz").put("i", i).put("s", 0))
                return intro(c, "quiz") + "\n\n" + quizQ(c, i)
            }
            "!capital" -> {
                val i = Random.nextInt(caps.size)
                putState(c, sender, JSONObject().put("type", "capital").put("i", i))
                return intro(c, "capital") + "\n\n🌍 " + t(c, caps[i].ar, caps[i].en) + "؟"
            }
        }
        if (st == null || cmd.startsWith("!")) return null
        return playState(c, sender, st, t0)
    }

    private fun quizQ(c: Context, i: Int): String {
        val row = GameBanks.trivia[i]
        val ch = t(c, row[2], row[5]).split("|").map { it.trim() }
        return "🧠 " + t(c, row[0], row[3]) + "\n" + ch.mapIndexed { k, x -> "${k + 1}) $x" }.joinToString("\n")
    }

    private fun startSeq(c: Context, sender: String): String {
        val a = Random.nextInt(1, 10); val d = Random.nextInt(2, 8)
        val geo = Random.nextBoolean()
        val seq = (0 until 4).map { if (geo) a * Math.pow(2.0, it.toDouble()).toInt() else a + d * it }
        val next = if (geo) a * 16 else a + d * 4
        putState(c, sender, JSONObject().put("type", "seq").put("a", next))
        return intro(c, "seq") + "\n\n🔢 " + seq.joinToString(", ") + ", ؟"
    }

    private fun hangView(c: Context, st: JSONObject): String {
        val w = st.getString("w"); val g = st.optString("g")
        val en = st.optString("lg", lang(c)) == "en"
        val shown = w.map { ch -> if (g.any { norm(it.toString()) == norm(ch.toString()) }) ch else '_' }.joinToString(" ")
        // say which language the hidden word is in, and how long it is, so nobody guesses the wrong alphabet
        val head = if (en) "🪢 Hangman · English word 🇬🇧 (${w.length} letters)"
        else "🪢 المشنقة · كلمة عربية 🇪🇬 (${w.length} حروف)"
        val body = "🪢 $shown"
        return head + "\n" + body + "\n" + t(c, "الأخطاء: ", "Mistakes: ") + "${st.optInt("wrong")}/6" +
            (if (g.isNotEmpty()) "\n" + t(c, "الحروف: ", "Letters: ") + g.toList().joinToString(" ") else "")
    }

    private fun playState(c: Context, sender: String, st: JSONObject, text: String): String? {
        val type = st.optString("type"); val n = norm(text)
        when (type) {
            "hangman" -> {
                if (n.length != 1) return t(c, "ابعت حرف واحد بس.", "Send a single letter.")
                val w = st.getString("w")
                if (st.optString("g").any { norm(it.toString()) == n }) return t(c, "الحرف ده جربته.", "You already tried that letter.")
                st.put("g", st.optString("g") + text.trim())
                if (!w.any { norm(it.toString()) == n }) st.put("wrong", st.optInt("wrong") + 1)
                val done = w.all { ch -> st.optString("g").any { norm(it.toString()) == norm(ch.toString()) } }
                if (done) { putState(c, sender, null); GameEngine.addScore(c, sender, 3); return "🎉 " + t(c, "الكلمة: $w. +3 نقاط", "The word: $w. +3 points") }
                if (st.optInt("wrong") >= 6) { putState(c, sender, null); return "💀 " + t(c, "خسرت. الكلمة كانت: $w", "You lost. The word was: $w") }
                putState(c, sender, st); return hangView(c, st)
            }
            "riddle" -> {
                val r = riddles[st.optInt("i")]
                putState(c, sender, null)
                return if (r.a.any { norm(it) == n }) { GameEngine.addScore(c, sender, 2); "✅ " + t(c, "صح! +2 نقطة", "Correct! +2 points") }
                else "❌ " + t(c, "الإجابة: ${r.a.first()}", "The answer: ${r.a.last()}")
            }
            "hilo" -> {
                val up = n in setOf("اعلي", "اعلى", "اعلا", "higher", "h", "up")
                val down = n in setOf("اقل", "lower", "l", "down")
                if (!up && !down) return t(c, "ابعت: أعلى أو أقل", "Send: higher or lower")
                val old = st.optInt("n"); val nw = Random.nextInt(1, 101)
                val ok = (up && nw >= old) || (down && nw <= old)
                if (!ok) { val s = st.optInt("s"); putState(c, sender, null); return "💥 $nw. " + t(c, "غلط! نتيجتك: $s", "Wrong! Your score: $s") }
                GameEngine.addScore(c, sender, 1)
                st.put("n", nw).put("s", st.optInt("s") + 1); putState(c, sender, st)
                return "✅ $nw (+1) " + t(c, "كمّل: أعلى ولا أقل؟", "Next: higher or lower?")
            }
            "seq" -> {
                putState(c, sender, null)
                val a = st.optInt("a")
                return if (text.trim().toIntOrNull() == a) { GameEngine.addScore(c, sender, 2); "✅ " + t(c, "صح! +2 نقطة", "Correct! +2 points") }
                else "❌ " + t(c, "الرقم كان $a", "The number was $a")
            }
            "sticks" -> {
                val take = text.trim().toIntOrNull()
                if (take == null || take !in 1..3) return t(c, "خد 1 أو 2 أو 3 أعواد.", "Take 1, 2 or 3 sticks.")
                var n = st.optInt("n") - take
                if (n <= 0) { putState(c, sender, null); return "💥 " + t(c, "خدت آخر عود. خسرت!", "You took the last stick. You lose!") }
                var bot = (n - 1) % 4
                if (bot == 0 || Random.nextInt(100) < 25) bot = Random.nextInt(1, 4)
                bot = minOf(bot, n)
                n -= bot
                if (n <= 0) { putState(c, sender, null); GameEngine.addScore(c, sender, 2); return "🎉 " + t(c, "البوت خد آخر عود. كسبت! +2 نقطة", "The bot took the last stick. You win! +2 points") }
                st.put("n", n); putState(c, sender, st)
                return t(c, "البوت خد $bot. فاضل 🪵 $n", "Bot took $bot. Left: 🪵 $n")
            }
            "duel" -> {
                val me = text.trim().toIntOrNull()
                if (me == null || me !in 1..10) return t(c, "ابعت رقم من 1 لـ 10.", "Send a number from 1 to 10.")
                val bot = Random.nextInt(1, 11); putState(c, sender, null)
                return when {
                    me == bot -> "🤝 " + t(c, "تعادل ($me)، محدش كسب.", "Tie ($me), nobody wins.")
                    me > bot -> { GameEngine.addScore(c, sender, 1); "🏆 " + t(c, "إنت $me والبوت $bot. كسبت! +1", "You $me, bot $bot. You win! +1") }
                    else -> "😅 " + t(c, "إنت $me والبوت $bot. البوت كسب.", "You $me, bot $bot. Bot wins.")
                }
            }
            "quiz" -> {
                val i = st.optInt("i"); val row = GameBanks.trivia[i]
                val ans = t(c, row[1], row[4]); val choices = t(c, row[2], row[5]).split("|").map { it.trim() }
                val given = text.trim().toIntOrNull()?.let { choices.getOrNull(it - 1) } ?: text.trim()
                if (norm(given) != norm(ans)) { val s = st.optInt("s"); putState(c, sender, null); return "❌ " + t(c, "الإجابة: $ans. نتيجتك: $s", "Answer: $ans. Your score: $s") }
                GameEngine.addScore(c, sender, 1)
                val ni = Random.nextInt(GameBanks.trivia.size)
                st.put("i", ni).put("s", st.optInt("s") + 1); putState(c, sender, st)
                return "✅ +1\n\n" + quizQ(c, ni)
            }
            "capital" -> {
                val cp = caps[st.optInt("i")]; putState(c, sender, null)
                return if (n == norm(cp.capAr) || n == norm(cp.capEn)) { GameEngine.addScore(c, sender, 1); "✅ " + t(c, "صح! +1 نقطة", "Correct! +1 point") }
                else "❌ " + t(c, "العاصمة: ${cp.capAr}", "The capital: ${cp.capEn}")
            }
        }
        return null
    }

    // ---------------------------------------------------------------- party quiz (group)
    private fun partyHelp(c: Context) = t(c,
        "🏁 مسابقة جماعية\nالمضيف: !party في الخاص ياخد كود.\nاللاعبين: !pjoin الكود (في الخاص).\nالمضيف: !pstart الكود (من لاعبين).\n5 أسئلة. كل واحد يجاوب في الخاص: !a الإجابة. أول إجابة صح 3 نقاط والباقي 1.\nالنتيجة للكل: !pstatus الكود (ينفع في الجروب).",
        "🏁 Party quiz\nHost: !party in private gets a code.\nPlayers: !pjoin CODE (privately).\nHost: !pstart CODE (2+ players).\n5 questions. Everyone answers privately: !a answer. First correct = 3 points, other correct = 1.\nPublic result: !pstatus CODE (works in the group chat).")

    private fun parties(c: Context) = try { JSONObject(Store.getS(c, PARTY_KEY, "{}")) } catch (e: Exception) { JSONObject() }
    private fun saveParties(c: Context, o: JSONObject) = Store.setS(c, PARTY_KEY, o.toString())
    private fun lst(a: JSONArray?): MutableList<String> { val r = mutableListOf<String>(); if (a != null) for (i in 0 until a.length()) r.add(a.getString(i)); return r }

    private fun partyCreate(c: Context, sender: String): String {
        val all = parties(c)
        var code: String
        do { code = Random.nextInt(1000, 10000).toString() } while (all.has(code))
        all.put(code, JSONObject().put("host", sender).put("phase", "lobby").put("players", JSONArray(listOf(sender)))
            .put("pts", JSONObject()).put("round", 0).put("answered", JSONArray()).put("correct", JSONArray()).put("ann", ""))
        saveParties(c, all)
        return t(c, "🏁 تم إنشاء المسابقة. الكود: $code\nاللاعبين: !pjoin $code\nلما يكملوا: !pstart $code", "🏁 Party created. Code: $code\nPlayers: !pjoin $code\nWhen ready: !pstart $code")
    }

    private fun partyJoin(c: Context, sender: String, code: String): String {
        val all = parties(c); val p = all.optJSONObject(code) ?: return t(c, "الكود غلط.", "Wrong code.")
        if (p.optString("phase") != "lobby") return t(c, "المسابقة بدأت.", "The party already started.")
        val pl = lst(p.optJSONArray("players")); if (!pl.contains(sender)) pl.add(sender)
        p.put("players", JSONArray(pl)); saveParties(c, all)
        return t(c, "✅ انضميت. اللاعبين: ${pl.size}", "✅ Joined. Players: ${pl.size}")
    }

    private fun newQuestion(c: Context, p: JSONObject) {
        val useMath = Random.nextBoolean()
        if (useMath) {
            val a = Random.nextInt(3, 20); val b = Random.nextInt(3, 13)
            p.put("q", "$a × $b = ؟").put("ans", JSONArray(listOf((a * b).toString())))
        } else {
            val cp = caps.random()
            p.put("q", t(c, "عاصمة ${cp.ar}؟", "Capital of ${cp.en}?")).put("ans", JSONArray(listOf(norm(cp.capAr), norm(cp.capEn))))
        }
        p.put("answered", JSONArray()).put("correct", JSONArray())
    }

    private fun partyStart(c: Context, sender: String, code: String): String {
        val all = parties(c); val p = all.optJSONObject(code) ?: return t(c, "الكود غلط.", "Wrong code.")
        if (p.optString("host") != sender) return t(c, "المضيف بس يبدأ.", "Only the host can start.")
        if (p.optString("phase") != "lobby") return t(c, "بدأت بالفعل.", "Already started.")
        if (lst(p.optJSONArray("players")).size < 2) return t(c, "محتاجين لاعبين اتنين على الأقل.", "Need at least 2 players.")
        p.put("phase", "play").put("round", 1); newQuestion(c, p); saveParties(c, all)
        return t(c, "🏁 بدأت! السؤال 1/5:\n", "🏁 Started! Question 1/5:\n") + p.getString("q") + "\n" + t(c, "جاوب في الخاص: !a إجابتك", "Answer privately: !a your answer")
    }

    private fun partyOf(all: JSONObject, sender: String): String? {
        val it = all.keys(); var f: String? = null
        while (it.hasNext()) { val k = it.next(); val p = all.getJSONObject(k); if (p.optString("phase") == "play" && lst(p.optJSONArray("players")).contains(sender)) f = k }
        return f
    }

    private fun partyAnswer(c: Context, sender: String, text: String): String? {
        val all = parties(c); val code = partyOf(all, sender) ?: return null
        val p = all.getJSONObject(code)
        val answered = lst(p.optJSONArray("answered"))
        if (answered.contains(sender)) return t(c, "جاوبت بالفعل.", "You already answered.")
        answered.add(sender); p.put("answered", JSONArray(answered))
        val ok = lst(p.optJSONArray("ans")).contains(norm(text)) || lst(p.optJSONArray("ans")).contains(text.trim())
        val correct = lst(p.optJSONArray("correct"))
        if (ok) { correct.add(sender); p.put("correct", JSONArray(correct)) }
        var reply = t(c, "📨 وصلت إجابتك.", "📨 Answer received.")
        if (answered.size >= lst(p.optJSONArray("players")).size) reply += "\n" + partyResolve(c, p)
        saveParties(c, all)
        return reply
    }

    private fun partyResolve(c: Context, p: JSONObject): String {
        val pts = p.getJSONObject("pts"); val correct = lst(p.optJSONArray("correct"))
        correct.forEachIndexed { i, n -> pts.put(n, pts.optInt(n, 0) + if (i == 0) 3 else 1) }
        val shown = lst(p.optJSONArray("ans")).first()
        var msg = t(c, "✔️ الإجابة: $shown. صح: ", "✔️ Answer: $shown. Correct: ") + (if (correct.isEmpty()) "-" else correct.joinToString(", "))
        val round = p.optInt("round")
        if (round >= 5) {
            p.put("phase", "over")
            val rank = lst(p.optJSONArray("players")).sortedByDescending { pts.optInt(it, 0) }
            rank.filter { !Users.isGroupTitle(c, it) }.forEach { GameEngine.addScore(c, it, pts.optInt(it, 0)) }
            msg += "\n🏆 " + t(c, "النتيجة النهائية (النقاط اتضافت لرصيدكم)\n", "Final scores (added to your points)\n") + rank.joinToString("\n") { "${at(c, it)} — ${pts.optInt(it, 0)}" }
        } else {
            p.put("round", round + 1); newQuestion(c, p)
            msg += "\n" + t(c, "السؤال ${round + 1}/5:\n", "Question ${round + 1}/5:\n") + p.getString("q")
        }
        p.put("ann", msg)
        return msg
    }

    private fun partyStatus(c: Context, sender: String, code: String): String {
        val all = parties(c)
        val k = if (all.has(code)) code else partyOf(all, sender) ?: return t(c, "ابعت !pstatus والكود.", "Send !pstatus with the code.")
        val p = all.getJSONObject(k); val pts = p.getJSONObject("pts")
        val board = lst(p.optJSONArray("players")).sortedByDescending { pts.optInt(it, 0) }.joinToString("\n") { "${at(c, it)} — ${pts.optInt(it, 0)}" }
        return when (p.optString("phase")) {
            "lobby" -> "🏁 $k\n" + t(c, "في انتظار اللاعبين:\n", "Waiting for players:\n") + board
            "over" -> "🏁 $k\n" + p.optString("ann")
            else -> "🏁 $k • " + t(c, "السؤال ", "Question ") + "${p.optInt("round")}/5\n" + p.getString("q") + "\n" + board
        }
    }
}
