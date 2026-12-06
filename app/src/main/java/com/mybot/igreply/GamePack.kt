package com.mybot.igreply

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/**
 * Extra games that sit next to the main engine: quick solo rounds and two real group games.
 * Everything is stored on the phone. No server, no cost.
 */
object GamePack {
    private const val KEY = "replix_pack_v1"

    private fun lang(c: Context) = Lang.code(c)
    private fun t(c: Context, ar: String, en: String) = BotLoc.t(c, ar, en)
    private fun tf(c: Context, ar: String, en: String, vararg a: Any) = BotLoc.f(c, ar, en, *a)
    private fun norm(s: String) = s.trim().lowercase()
        .replace("أ", "ا").replace("إ", "ا").replace("آ", "ا").replace("ة", "ه").replace("ى", "ي")

    /** Same name even when one side writes the Arabic article and the other does not. */
    private fun same(a: String, b: String): Boolean {
        fun f(x: String) = norm(x).replace(" ", "").removePrefix("ال")
        return f(a) == f(b)
    }

    private fun all(c: Context) = try { JSONObject(Store.getS(c, KEY, "{}")) } catch (e: Exception) { JSONObject() }
    private fun state(c: Context, k: String) = all(c).optJSONObject(k)
    private fun put(c: Context, k: String, o: JSONObject?) {
        val a = all(c)
        if (o == null) a.remove(k) else a.put(k, o)
        Store.setS(c, KEY, a.toString())
    }

    private fun card(head: String, vararg rows: String) = block(head, *rows)
    /** One line of a menu: the short form first, the full command after it. */
    private fun row(icon: String, long: String, label: String): String {
        val s = Short.of(long)
        return icon + " " + cmd(s) + " — " + label + (if (s == long) "" else "  " + cmd("(" + long + ")"))
    }

    private fun gkey(conv: String) = "g:" + conv

    val commands = setOf(
        "!flags", "!odd", "!missing", "!memory", "!count", "!bj", "!hit", "!stand",
        "!typing", "!reverse", "!sort", "!clock", "!poll", "!v", "!pollend", "!bomb", "!howtopack"
    )
    fun isCmd(cmd: String) = cmd in commands

    // ------------------------------------------------------------------ banks
    private data class Flag(val e: String, val ar: String, val en: String)
    private val flags = listOf(
        Flag("🇪🇬", "مصر", "Egypt"), Flag("🇸🇦", "السعودية", "Saudi Arabia"), Flag("🇦🇪", "الإمارات", "UAE"),
        Flag("🇲🇦", "المغرب", "Morocco"), Flag("🇯🇴", "الأردن", "Jordan"), Flag("🇫🇷", "فرنسا", "France"),
        Flag("🇯🇵", "اليابان", "Japan"), Flag("🇧🇷", "البرازيل", "Brazil"), Flag("🇨🇦", "كندا", "Canada"),
        Flag("🇮🇹", "إيطاليا", "Italy"), Flag("🇩🇪", "ألمانيا", "Germany"), Flag("🇹🇷", "تركيا", "Turkey"),
        Flag("🇮🇳", "الهند", "India"), Flag("🇰🇷", "كوريا الجنوبية", "South Korea"), Flag("🇲🇽", "المكسيك", "Mexico")
    )

    /** four emojis, one does not belong: the answer is its position (1-4) */
    private val odds = listOf(
        Triple(listOf("🍎", "🍌", "🚗", "🍊"), 2, "🚗"),
        Triple(listOf("🐶", "🐱", "🌳", "🐰"), 2, "🌳"),
        Triple(listOf("✈️", "🚢", "🚗", "🍕"), 3, "🍕"),
        Triple(listOf("⚽", "🏀", "🎾", "📚"), 3, "📚"),
        Triple(listOf("🌙", "⭐", "☀️", "🐟"), 3, "🐟"),
        Triple(listOf("📱", "💻", "⌨️", "🍔"), 3, "🍔")
    )

    private val arWords = listOf("مدرسة", "كمبيوتر", "شمس", "قمر", "بحر", "كتاب", "قهوة", "شباك", "مفتاح", "طيارة")
    private val enWords = listOf("school", "computer", "sun", "moon", "sea", "book", "coffee", "window", "key", "plane")
    private fun words(c: Context) = if (lang(c) == "ar") arWords else enWords

    private val typeAr = listOf("أنا بحب القهوة الصبح", "النهارده يوم جميل", "مصر أم الدنيا", "اللعب مع الأصحاب ممتع")
    private val typeEn = listOf("i love morning coffee", "today is a good day", "practice makes perfect", "games are more fun together")
    private fun types(c: Context) = if (lang(c) == "ar") typeAr else typeEn

    // ------------------------------------------------------------------ how-to
    fun howto(c: Context, key: String): String? = when (key) {
        "flags" -> card(t(c, "🇪🇬 الأعلام", "🇪🇬 Flags"), t(c, "🎯 الهدف: تعرف الدولة من علمها", "🎯 Goal: name the country from its flag"),
            t(c, "⌨️ ابعت اسم الدولة", "⌨️ Send the country name"), t(c, "🏆 المكسب: نقطة", "🏆 Reward: 1 point"), "▶ !flags")
        "odd" -> card(t(c, "🧩 المختلف", "🧩 Odd one out"), t(c, "🎯 الهدف: تلاقي اللي مش زي الباقي", "🎯 Goal: find the one that does not belong"),
            t(c, "⌨️ ابعت رقمه من 1 لـ 4", "⌨️ Send its number 1 to 4"), t(c, "🏆 المكسب: نقطة", "🏆 Reward: 1 point"), "▶ !odd")
        "missing" -> card(t(c, "🔠 الحرف الناقص", "🔠 Missing letter"), t(c, "🎯 الهدف: تكمّل الكلمة", "🎯 Goal: complete the word"),
            t(c, "⌨️ ابعت الحرف الناقص", "⌨️ Send the missing letter"), t(c, "🏆 المكسب: نقطة", "🏆 Reward: 1 point"), "▶ !missing")
        "memory" -> card(t(c, "🧠 الذاكرة", "🧠 Memory"), t(c, "🎯 الهدف: تحفظ ترتيب الإيموجي", "🎯 Goal: remember the emoji order"),
            t(c, "⌨️ ابعته تاني بنفس الترتيب", "⌨️ Send it back in order"), t(c, "🏆 المكسب: نقطتين", "🏆 Reward: 2 points"), "▶ !memory")
        "count" -> card(t(c, "🔢 عدد الحروف", "🔢 Letter count"), t(c, "🎯 الهدف: تعد حروف الكلمة", "🎯 Goal: count the letters"),
            t(c, "⌨️ ابعت الرقم", "⌨️ Send the number"), t(c, "🏆 المكسب: نقطة", "🏆 Reward: 1 point"), "▶ !count")
        "bj" -> card(t(c, "🃏 21", "🃏 Blackjack"), t(c, "🎯 الهدف: تقرب من 21 من غير ما تعديها", "🎯 Goal: get close to 21 without going over"),
            t(c, "⌨️ !hit معناها بطاقة كمان", "⌨️ !hit draws another card"),
            t(c, "⌨️ !stand معناها وقف وقارن", "⌨️ !stand stops and compares"),
            t(c, "🏆 المكسب: نقطتين", "🏆 Reward: 2 points"), "▶ ابدأ: !bj")
        "typing" -> card(t(c, "⌨️ اكتب الجملة", "⌨️ Type it"), t(c, "🎯 الهدف: تكتب الجملة بالظبط", "🎯 Goal: type the sentence exactly"),
            t(c, "⌨️ ابعت الجملة زي ما هي", "⌨️ Send it as it is"), t(c, "🏆 المكسب: نقطة", "🏆 Reward: 1 point"), "▶ !typing")
        "reverse" -> card(t(c, "🔄 اقلب الكلمة", "🔄 Reverse it"), t(c, "🎯 الهدف: تكتب الكلمة بالعكس", "🎯 Goal: write the word backwards"),
            t(c, "⌨️ ابعت الكلمة مقلوبة", "⌨️ Send it reversed"), t(c, "🏆 المكسب: نقطة", "🏆 Reward: 1 point"), "▶ !reverse")
        "sort" -> card(t(c, "🔀 رتّب الأرقام", "🔀 Sort the numbers"), t(c, "🎯 الهدف: ترتب من الأصغر للأكبر", "🎯 Goal: sort smallest to largest"),
            t(c, "⌨️ ابعت الأرقام بالترتيب", "⌨️ Send them in order"), t(c, "🏆 المكسب: نقطة", "🏆 Reward: 1 point"), "▶ !sort")
        "clock" -> card(t(c, "🕐 الساعة", "🕐 Clock"), t(c, "🎯 الهدف: تقرا الساعة", "🎯 Goal: read the clock"),
            t(c, "⌨️ ابعت رقم الساعة 1-12", "⌨️ Send the hour 1-12"), t(c, "🏆 المكسب: نقطة", "🏆 Reward: 1 point"), "▶ !clock")
        "poll" -> card(t(c, "📊 تصويت الجروب", "📊 Group poll"), t(c, "🎯 الهدف: تصويت بين اختيارات", "🎯 Goal: vote between options"),
            t(c, "⌨️ ابدأ: !poll سؤال | اختيار | اختيار", "⌨️ Start: !poll question | option | option"),
            t(c, "🗳 كل واحد يصوّت: !v رقم", "🗳 Everyone votes: !v number"), t(c, "📊 النتيجة: !pollend", "📊 Result: !pollend"))
        "bomb" -> card(t(c, "💣 قنبلة الحروف", "💣 Letter bomb"), t(c, "🎯 الهدف: متكونش آخر واحد", "🎯 Goal: do not be the one holding it"),
            t(c, "⌨️ !bomb يبدأ الجولة", "⌨️ !bomb starts the round"),
            t(c, "⌨️ كل واحد يبعت كلمة تبدأ بالحرف", "⌨️ Each player sends a word starting with the letter"),
            t(c, "💥 التكرار أو الغلط يفجّر القنبلة عندك", "💥 A repeat or a wrong word sets it off on you"))
        else -> null
    }

    // ------------------------------------------------------------------ entry
    fun handle(c: Context, sender: String, conv: String, message: String): String? {
        val text = message.trim()
        if (text.isEmpty()) return null
        val sk = "s:" + sender
        // a plain message only matters while a group letter-bomb is running
        if (!text.startsWith("!")) return play(c, sender, conv, "", text, sk)
        val cmd = text.split(Regex("\\s+")).first().lowercase()
        val rest = text.substringAfter(" ", "").trim()
        // another module's command must never be eaten as an answer to a running game
        if (Tools.isCmd(cmd)) return null

        when (cmd) {
            "!howtopack" -> return card(t(c, "🎲 ألعاب إضافية", "🎲 Extra games"),
                row("🇪🇬", "!flags", "أعلام"), row("🧩", "!odd", "المختلف"),
                row("🔠", "!missing", "الحرف الناقص"), row("🧠", "!memory", "الذاكرة"),
                row("🔢", "!count", "عدد الحروف"), row("🃏", "!bj", "21"),
                row("⌨️", "!typing", "اكتب الجملة"), row("🔄", "!reverse", "اقلب الكلمة"),
                row("🔀", "!sort", "رتّب الأرقام"), row("🕐", "!clock", "الساعة"),
                row("📊", "!poll", "تصويت جروب"), row("💣", "!bomb", "قنبلة الحروف"))
            "!flags" -> {
                val f = flags.random()
                put(c, sk, JSONObject().put("t", "flags").put("a", norm(f.ar)).put("b", norm(f.en)))
                return card(t(c, "🇪🇬 الأعلام", "🇪🇬 Flags"),
                    t(c, "أي دولة العلم ده؟", "Which country is this flag?"),
                    f.e, t(c, "ابعت اسم الدولة. المكسب: نقطة", "Send the country name. Reward: 1 point"))
            }
            "!odd" -> {
                val i = Random.nextInt(odds.size)
                val o = odds[i]
                put(c, sk, JSONObject().put("t", "odd").put("i", i))
                return card(t(c, "🧩 المختلف", "🧩 Odd one out"),
                    t(c, "أي واحد مش زي الباقي؟", "Which one does not belong?"),
                    o.first.mapIndexed { k, e -> "${k + 1}) $e" }.joinToString("  "),
                    t(c, "ابعت رقمه. المكسب: نقطة", "Send its number. Reward: 1 point"))
            }
            "!missing" -> {
                val w = words(c).random()
                val pos = Random.nextInt(w.length)
                val shown = w.mapIndexed { k, ch -> if (k == pos) "_" else ch.toString() }.joinToString("")
                put(c, sk, JSONObject().put("t", "missing").put("a", norm(w[pos].toString())))
                return card(t(c, "🔠 الحرف الناقص", "🔠 Missing letter"),
                    t(c, "كمّل الكلمة:", "Complete the word:"), shown,
                    t(c, "ابعت الحرف الناقص. المكسب: نقطة", "Send the missing letter. Reward: 1 point"))
            }
            "!memory" -> {
                val pool = listOf("🍎", "🐟", "🌙", "⚡", "🎈", "🔔", "🍀", "⭐")
                val seq = (0 until 4).map { pool.random() }
                put(c, sk, JSONObject().put("t", "memory").put("a", seq.joinToString("")))
                return card(t(c, "🧠 الذاكرة", "🧠 Memory"),
                    t(c, "حفظ الترتيب ده كويس:", "Memorise this order:"), seq.joinToString(" "),
                    t(c, "ابعته تاني بنفس الترتيب. المكسب: نقطتين", "Send it back in the same order. Reward: 2 points"))
            }
            "!count" -> {
                val w = words(c).random()
                put(c, sk, JSONObject().put("t", "count").put("a", w.length.toString()))
                return card(t(c, "🔢 عدد الحروف", "🔢 Letter count"),
                    tf(c, "كلمة: $w", "Word: %1", w),
                    t(c, "فيها كام حرف؟ المكسب: نقطة", "How many letters? Reward: 1 point"))
            }
            "!bj" -> {
                val p = Random.nextInt(2, 12) + Random.nextInt(2, 12)
                val b = Random.nextInt(2, 12) + Random.nextInt(2, 12)
                put(c, sk, JSONObject().put("t", "bj").put("p", p).put("b", b))
                return card(t(c, "🃏 21", "🃏 Blackjack"),
                    tf(c, "مجموعك: $p", "Your total: %1", p),
                    t(c, "البوت عنده بطاقة مخفية", "The bot has a hidden card"),
                    t(c, "!hit بطاقة كمان · !stand وقف", "!hit for another card · !stand to stop"))
            }
            "!hit", "!stand" -> {
                val st = state(c, sk)
                if (st == null || st.optString("t") != "bj") return null
                var p = st.optInt("p")
                if (cmd == "!hit") {
                    val d = Random.nextInt(2, 12)
                    p += d
                    if (p > 21) {
                        put(c, sk, null)
                        return card(t(c, "🃏 21", "🃏 Blackjack"),
                            tf(c, "سحبت $d → مجموعك $p", "You drew %1 → total %2", d, p),
                            t(c, "عديت 21. خسرت الجولة 💥", "Over 21. You lost this round 💥"))
                    }
                    st.put("p", p)
                    put(c, sk, st)
                    return card(t(c, "🃏 21", "🃏 Blackjack"),
                        tf(c, "سحبت $d → مجموعك $p", "You drew %1 → total %2", d, p),
                        t(c, "!hit كمان · !stand وقف", "!hit again · !stand to stop"))
                }
                var b = st.optInt("b")
                while (b < 17) b += Random.nextInt(2, 12)
                put(c, sk, null)
                val win = b > 21 || p > b
                if (win) GameEngine.addScore(c, sender, 2)
                return card(t(c, "🃏 21", "🃏 Blackjack"),
                    tf(c, "أنت: $p — البوت: $b", "You: %1 — bot: %2", p, b),
                    if (win) t(c, "كسبت! +2 نقطة 🎉", "You win! +2 points 🎉") else t(c, "البوت كسب المرة دي.", "The bot wins this time."))
            }
            "!typing" -> {
                val p = types(c).random()
                put(c, sk, JSONObject().put("t", "typing").put("a", norm(p)))
                return card(t(c, "⌨️ اكتب الجملة", "⌨️ Type it"),
                    t(c, "اكتب الجملة دي بالظبط:", "Type this exactly:"), p,
                    t(c, "المكسب: نقطة", "Reward: 1 point"))
            }
            "!reverse" -> {
                val w = words(c).random()
                put(c, sk, JSONObject().put("t", "reverse").put("a", norm(w.reversed())))
                return card(t(c, "🔄 اقلب الكلمة", "🔄 Reverse it"),
                    t(c, "اكتب الكلمة دي بالعكس:", "Write this word backwards:"), w,
                    t(c, "المكسب: نقطة", "Reward: 1 point"))
            }
            "!sort" -> {
                val nums = (1..60).shuffled().take(4)
                put(c, sk, JSONObject().put("t", "sort").put("a", nums.sorted().joinToString(",")))
                return card(t(c, "🔀 رتّب الأرقام", "🔀 Sort the numbers"),
                    nums.joinToString(" · "),
                    t(c, "ابعتها من الأصغر للأكبر. المكسب: نقطة", "Send them smallest to largest. Reward: 1 point"))
            }
            "!clock" -> {
                val h = Random.nextInt(1, 13)
                val faces = listOf("🕐", "🕑", "🕒", "🕓", "🕔", "🕕", "🕖", "🕗", "🕘", "🕙", "🕚", "🕛")
                put(c, sk, JSONObject().put("t", "clock").put("a", h.toString()))
                return card(t(c, "🕐 الساعة", "🕐 Clock"),
                    t(c, "إيه الساعة دي؟", "What time is this?"), faces[h - 1],
                    t(c, "ابعت رقم الساعة (1-12). المكسب: نقطة", "Send the hour number (1-12). Reward: 1 point"))
            }
            // ---------------- group: poll
            "!poll" -> {
                val parts = rest.split("|").map { it.trim() }.filter { it.isNotEmpty() }
                if (parts.size < 3) return card(t(c, "📊 تصويت", "📊 Poll"),
                    t(c, "اكتب السؤال وبعده اختيارين على الأقل بينهم |", "Write the question then at least two options separated by |"),
                    t(c, "مثال: !poll ناكل إيه | بيتزا | كشري", "Example: !poll what do we eat | pizza | koshary"))
                val q = parts.first()
                val opts = parts.drop(1).take(6)
                put(c, gkey(conv), JSONObject().put("t", "poll").put("q", q)
                    .put("o", JSONArray(opts)).put("v", JSONObject()).put("by", sender))
                return card(t(c, "📊 تصويت", "📊 Poll"), "❓ $q",
                    opts.mapIndexed { i, o -> "${i + 1}) $o" }.joinToString("\n│ "),
                    t(c, "صوّت: !v رقم", "Vote: !v number"))
            }
            "!v" -> {
                val st = state(c, gkey(conv))
                if (st == null || st.optString("t") != "poll") return null
                val n = rest.trim().toIntOrNull() ?: return t(c, "ابعت رقم الاختيار. مثال: !v 1", "Send the option number. Example: !v 1")
                val opts = st.optJSONArray("o") ?: return null
                if (n < 1 || n > opts.length()) return tf(c, "الاختيار من 1 لـ ${opts.length()}.", "Pick a number from 1 to %1.", opts.length())
                val votes = st.optJSONObject("v") ?: JSONObject()
                votes.put(sender, n)
                st.put("v", votes)
                put(c, gkey(conv), st)
                return tf(c, "✅ صوتك اتسجل: ${opts.optString(n - 1)}", "✅ Your vote: %1", opts.optString(n - 1))
            }
            "!pollend" -> {
                val st = state(c, gkey(conv))
                if (st == null || st.optString("t") != "poll") return null
                put(c, gkey(conv), null)
                return pollResult(c, st)
            }
            // ---------------- group: letter bomb
            "!bomb" -> {
                val letters = if (lang(c) == "ar") listOf("ا", "ب", "ت", "س", "م", "ن", "ر", "ك", "ل", "ح")
                else listOf("a", "b", "s", "m", "n", "r", "k", "l", "t", "h")
                val l = letters.random()
                put(c, gkey(conv), JSONObject().put("t", "bomb").put("l", l).put("used", JSONArray()).put("n", 0))
                return card(t(c, "💣 قنبلة الحروف", "💣 Letter bomb"),
                    tf(c, "الحرف: $l", "Letter: %1", l),
                    t(c, "كل واحد يبعت كلمة تبدأ بالحرف ده.", "Everyone sends a word starting with it."),
                    t(c, "الحرف بيتغير لآخر حرف. اللي يكرر كلمة أو يغلط يخرج.", "The letter becomes the last letter. A repeat or a wrong word is out."),
                    t(c, "كل كلمة صح = نقطة", "Every correct word = 1 point"))
            }
        }
        return play(c, sender, conv, cmd, rest, sk)
    }

    private fun pollResult(c: Context, st: JSONObject): String {
        val q = st.optString("q")
        val opts = st.optJSONArray("o") ?: JSONArray()
        val votes = st.optJSONObject("v") ?: JSONObject()
        val counts = IntArray(opts.length())
        val names = HashMap<Int, MutableList<String>>()
        votes.keys().forEach { who ->
            val n = votes.optInt(who, 0) - 1
            if (n in counts.indices) { counts[n]++; names.getOrPut(n) { mutableListOf() }.add(who) }
        }
        val rows = (0 until opts.length()).map { i ->
            val who = names[i]?.joinToString(", ") { Users.at(c, it) } ?: ""
            "${i + 1}) ${opts.optString(i)} — ${counts[i]}" + (if (who.isEmpty()) "" else "\n│   $who")
        }
        return card(t(c, "📊 نتيجة التصويت", "📊 Poll result"), "❓ $q", *rows.toTypedArray())
    }

    private fun play(c: Context, sender: String, conv: String, cmd: String, rest: String, sk: String): String? {
        // group round first: a plain message can be a letter-bomb word
        val gst = state(c, gkey(conv))
        val plain = cmd.isEmpty()
        if (gst != null && gst.optString("t") == "bomb" && plain) {
            // only a single short word is treated as a bomb answer; ordinary chat is left alone
            if (rest.length > 24 || rest.count { it == ' ' } > 1) return null
            val l = gst.optString("l")
            val w = norm(rest)
            val used = gst.optJSONArray("used") ?: JSONArray()
            val list = (0 until used.length()).map { used.getString(it) }.toMutableList()
            if (w.isEmpty() || w.first().toString() != l) {
                put(c, gkey(conv), null)
                return tf(c, "💥 الكلمة لازم تبدأ بـ «$l». القنبلة انفجرت عندك!", "💥 The word must start with «%1». The bomb went off on you!", l)
            }
            if (list.contains(w)) {
                put(c, gkey(conv), null)
                return t(c, "💥 الكلمة دي اتقالت قبل كده. القنبلة انفجرت عندك!", "💥 That word was already used. The bomb went off on you!")
            }
            list.add(w)
            gst.put("used", JSONArray(list)).put("l", w.last().toString()).put("n", gst.optInt("n") + 1)
            put(c, gkey(conv), gst)
            GameEngine.addScore(c, sender, 1)
            return tf(c, "✅ $w — +1 نقطة\nالحرف الجاي: «${w.last()}»", "✅ %1 — +1 point\nNext letter: «%2»", w, w.last())
        }

        val st = state(c, sk) ?: return null
        if (st.optString("t") == "poll") return null
        val ans = st.optString("a")
        val given = norm(rest)
        fun done(ok: Boolean, points: Int, good: String, bad: String): String {
            put(c, sk, null)
            if (ok) GameEngine.addScore(c, sender, points)
            return if (ok) good else bad
        }
        when (st.optString("t")) {
            "flags" -> {
                val ok = same(given, st.optString("a")) || same(given, st.optString("b"))
                return done(ok, 1, t(c, "✅ صح! +1 نقطة", "✅ Correct! +1 point"), tf(c, "❌ لأ، الإجابة: ${st.optString("a")}", "❌ No, it was: %1", st.optString("a")))
            }
            "odd" -> {
                val o = odds.getOrNull(st.optInt("i")) ?: return null
                val ok = given == (o.second + 1).toString() || given == norm(o.third)
                return done(ok, 1, t(c, "✅ صح! +1 نقطة", "✅ Correct! +1 point"), tf(c, "❌ المختلف كان: ${o.second + 1}) ${o.third}", "❌ The odd one was: %1) %2", o.second + 1, o.third))
            }
            "missing" -> {
                val ok = given == ans
                return done(ok, 1, t(c, "✅ صح! +1 نقطة", "✅ Correct! +1 point"), tf(c, "❌ الحرف كان: $ans", "❌ The letter was: %1", ans))
            }
            "memory" -> {
                val ok = given.replace(" ", "") == ans
                return done(ok, 2, t(c, "✅ ذاكرة حديدية! +2 نقطة", "✅ Perfect memory! +2 points"), tf(c, "❌ الترتيب كان: $ans", "❌ The order was: %1", ans))
            }
            "count" -> {
                val ok = given == ans
                return done(ok, 1, t(c, "✅ صح! +1 نقطة", "✅ Correct! +1 point"), tf(c, "❌ عدد الحروف: $ans", "❌ Letter count: %1", ans))
            }
            "typing" -> {
                val ok = given == ans
                return done(ok, 1, t(c, "✅ مطابق تمامًا! +1 نقطة", "✅ Exactly right! +1 point"), t(c, "❌ مش مطابق. جرّب تاني: !typing", "❌ Not the same. Try again: !typing"))
            }
            "reverse" -> {
                val ok = given == ans
                return done(ok, 1, t(c, "✅ صح! +1 نقطة", "✅ Correct! +1 point"), tf(c, "❌ الصح: $ans", "❌ Correct: %1", ans))
            }
            "sort" -> {
                val ok = given.replace(" ", "").replace("،", ",") == ans
                return done(ok, 1, t(c, "✅ ترتيب صح! +1 نقطة", "✅ Sorted! +1 point"), tf(c, "❌ الترتيب الصح: ${ans.replace(",", " · ")}", "❌ Correct order: %1", ans.replace(",", " · ")))
            }
            "clock" -> {
                val ok = given.trimStart('0') == ans || given == ans
                return done(ok, 1, t(c, "✅ صح! +1 نقطة", "✅ Correct! +1 point"), tf(c, "❌ الساعة كانت: $ans", "❌ The hour was: %1", ans))
            }
        }
        return null
    }
}
