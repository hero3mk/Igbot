package com.mybot.igreply

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.floor
import kotlin.random.Random

/** Everyday commands next to the games: calculator, dates, quick answers. All offline, no server. */
object Tools {
    private fun lang(c: Context) = Store.getS(c, "lang", "ar")
    private fun t(c: Context, ar: String, en: String) = if (lang(c) == "ar") ar else en
    private fun card(head: String, vararg rows: String) = block(head, *rows)

    val commands = setOf(
        "!tools", "!calc", "!random", "!time", "!date", "!age", "!bmi", "!zodiac", "!uuid",
        "!flip", "!upper", "!lower", "!len", "!wc", "!rate", "!ship", "!lucky", "!quote", "!tip", "!stats", "!ping", "!me",
        "!dev", "!developer"
    )
    fun isCmd(cmd: String) = cmd in commands

    // ------------------------------------------------------------------ math
    private class Calc(private val s: String) {
        private var i = 0
        private fun peek(): Char = if (i < s.length) s[i] else '\u0000'
        fun run(): Double? = try {
            val v = expr()
            if (i == s.length) v else null
        } catch (e: Exception) { null }
        private fun expr(): Double {
            var v = term()
            while (peek() == '+' || peek() == '-') {
                val op = s[i++]; val r = term()
                v = if (op == '+') v + r else v - r
            }
            return v
        }
        private fun term(): Double {
            var v = factor()
            while (peek() == '*' || peek() == '/' || peek() == '%') {
                val op = s[i++]; val r = factor()
                v = when (op) {
                    '*' -> v * r
                    '/' -> if (r == 0.0) throw ArithmeticException("div0") else v / r
                    else -> v % r
                }
            }
            return v
        }
        private fun factor(): Double {
            if (peek() == '(') { i++; val v = expr(); if (peek() == ')') i++; return v }
            if (peek() == '-') { i++; return -factor() }
            if (peek() == '+') { i++; return factor() }
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            if (start == i) throw IllegalArgumentException("num")
            return s.substring(start, i).toDouble()
        }
    }

    private fun fmt(v: Double): String =
        if (abs(v) < 1e15 && v == floor(v)) v.toLong().toString()
        else String.format(Locale.US, "%.4f", v).trimEnd('0').trimEnd('.')

    private fun clock(c: Context): String {
        val cal = Calendar.getInstance()
        val h = cal.get(Calendar.HOUR); val m = cal.get(Calendar.MINUTE)
        val hh = if (h == 0) 12 else h
        val mm = if (m < 10) "0$m" else "$m"
        val pm = cal.get(Calendar.AM_PM) == Calendar.PM
        val label = if (pm) t(c, "م", "PM") else t(c, "ص", "AM")
        return "$hh:$mm $label"
    }

    private fun dayName(c: Context): String {
        val i = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        val ar = listOf("الأحد", "الاتنين", "التلات", "الأربع", "الخميس", "الجمعة", "السبت")
        val en = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
        return if (lang(c) == "ar") ar[i - 1] else en[i - 1]
    }

    // ------------------------------------------------------------------ entry
    fun handle(c: Context, sender: String, text: String): String? {
        val t0 = text.trim()
        if (!t0.startsWith("!")) return null
        val cmd = t0.split(Regex("\\s+")).first().lowercase()
        val rest = t0.substringAfter(" ", "").trim()
        when (cmd) {
            "!tools" -> return menu(c)
            "!dev", "!developer" -> return Economy.devCard(c)
            "!me" -> {
                val u = Users.usernameOf(c, sender)
                when {
                    rest.isBlank() && u == null -> return Users.help(c)
                    rest.isBlank() -> return card(t(c, "👤 يوزرك", "👤 Your username"), "@$u",
                        t(c, "لتغييره: !me اليوزر الجديد · لمسحه: !me reset", "To change it: !me new.username · To remove: !me reset"))
                    rest.lowercase() == "reset" || rest == "مسح" -> return Users.reset(c, sender)
                    else -> return Users.register(c, sender, rest)
                }
            }
            "!ping" -> return t(c, "🏓 بونج! Replix شغال ومستعد.", "🏓 Pong! Replix is up and ready.")
            "!calc" -> {
                if (rest.isBlank()) return t(c, "اكتب مسألة. مثال: !calc 12*(3+4)", "Send a sum. Example: !calc 12*(3+4)")
                val clean = rest.replace("×", "*").replace("÷", "/").replace(" ", "").replace("=", "")
                val v = Calc(clean).run()
                return if (v == null) t(c, "مش قادر أقرا المسألة. أرقام و + - * / ( ) بس.",
                    "I could not read that. Numbers and + - * / ( ) only.")
                else "🧮 $rest = ${fmt(v)}"
            }
            "!random" -> {
                val parts = rest.split(Regex("[\\s,]+")).mapNotNull { it.toIntOrNull() }
                if (parts.size >= 2) {
                    val a = minOf(parts[0], parts[1]); val b = maxOf(parts[0], parts[1])
                    return "🎲 ${Random.nextInt(a, b + 1)}"
                }
                return "🎲 ${Random.nextInt(1, 101)}"
            }
            "!time" -> return card(t(c, "🕐 الوقت", "🕐 Time"),
                t(c, "دلوقتي: ${clock(c)}", "Now: ${clock(c)}"),
                t(c, "النهارده: ${dayName(c)}", "Today: ${dayName(c)}"))
            "!date" -> {
                val d = SimpleDateFormat("d MMMM yyyy", if (lang(c) == "ar") Locale("ar") else Locale.US).format(Date())
                return card(t(c, "📅 التاريخ", "📅 Date"), "${dayName(c)} · $d")
            }
            "!age" -> {
                val nums = rest.split(Regex("[^0-9]+")).mapNotNull { it.toIntOrNull() }
                if (nums.size < 3) return t(c, "اكتب تاريخ ميلادك كده: !age 2000-08-12", "Send your birthday like this: !age 2000-08-12")
                val by = if (nums[0] < 100) nums[2] else nums[0]
                val bm = nums[1]
                val bd = if (nums[0] < 100) nums[0] else nums[2]
                if (by < 1900 || bm !in 1..12 || bd !in 1..31) return t(c, "التاريخ مش مظبوط.", "That date does not work.")
                val cal = Calendar.getInstance()
                cal.set(by, bm - 1, bd, 0, 0, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val now = Calendar.getInstance()
                if (cal.after(now)) return t(c, "التاريخ ده في المستقبل.", "That date is in the future.")
                var years = now.get(Calendar.YEAR) - cal.get(Calendar.YEAR)
                var months = now.get(Calendar.MONTH) - cal.get(Calendar.MONTH)
                var days = now.get(Calendar.DAY_OF_MONTH) - cal.get(Calendar.DAY_OF_MONTH)
                if (days < 0) { months--; days += 30 }
                if (months < 0) { years--; months += 12 }
                val total = (now.timeInMillis - cal.timeInMillis) / 86_400_000L
                return card(t(c, "🎂 العمر", "🎂 Age"),
                    t(c, "العمر: $years سنة و $months شهر و $days يوم", "Age: $years years, $months months, $days days"),
                    t(c, "يعني $total يوم", "That is $total days"))
            }
            "!bmi" -> {
                val nums = rest.split(Regex("[^0-9.]+")).mapNotNull { it.toDoubleOrNull() }
                if (nums.size < 2) return t(c, "اكتب وزنك وطولك: !bmi 80 180 (كيلو وسنتيمتر)",
                    "Send weight and height: !bmi 80 180 (kg and cm)")
                val w = nums[0]; val h = nums[1] / 100.0
                if (w <= 0 || h <= 0) return t(c, "أرقام غير صحيحة.", "Those numbers do not work.")
                val bmi = w / (h * h)
                val cat = when {
                    bmi < 18.5 -> t(c, "أقل من الطبيعي", "Underweight")
                    bmi < 25 -> t(c, "وزن طبيعي 👍", "Healthy weight 👍")
                    bmi < 30 -> t(c, "زيادة شوية", "A little over")
                    else -> t(c, "سمنة", "Obese")
                }
                return card(t(c, "⚖️ مؤشر الكتلة", "⚖️ BMI"),
                    String.format(Locale.US, "%.1f", bmi), cat,
                    t(c, "الرقم ده تقدير مش تشخيص طبي.", "This is an estimate, not a medical diagnosis."))
            }
            "!zodiac" -> {
                val nums = rest.split(Regex("[^0-9]+")).mapNotNull { it.toIntOrNull() }
                if (nums.size < 2) return t(c, "اكتب الشهر واليوم: !zodiac 8 12", "Send month and day: !zodiac 8 12")
                val m = nums[0]; val d = nums[1]
                if (m !in 1..12 || d !in 1..31) return t(c, "شهر من 1 لـ 12 ويوم من 1 لـ 31.", "Month 1-12 and day 1-31.")
                val cuts = listOf(20, 19, 21, 20, 21, 21, 23, 23, 23, 23, 22, 22)
                val ar = listOf("الجدي", "الدلو", "الحوت", "الحمل", "التور", "الجوزاء", "السرطان", "الأسد", "العذراء", "الميزان", "العقرب", "القوس", "الجدي")
                val en = listOf("Capricorn", "Aquarius", "Pisces", "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo", "Libra", "Scorpio", "Sagittarius", "Capricorn")
                val emo = listOf("♑", "♒", "♓", "♈", "♉", "♊", "♋", "♌", "♍", "♎", "♏", "♐", "♑")
                val idx = if (d < cuts[m - 1]) m - 1 else m
                return card(t(c, "🔮 برجك", "🔮 Your sign"),
                    if (lang(c) == "ar") "${ar[idx]} ${emo[idx]}" else "${en[idx]} ${emo[idx]}")
            }
            "!uuid" -> return "🆔 ${UUID.randomUUID()}"
            "!flip" -> {
                if (rest.isBlank()) return t(c, "اكتب كلام بعد الأمر: !flip مرحبا", "Add text after the command: !flip hello")
                return "🔄 ${rest.reversed()}"
            }
            "!upper" -> return rest.uppercase()
            "!lower" -> return rest.lowercase()
            "!len" -> {
                if (rest.isBlank()) return t(c, "اكتب كلام بعد الأمر.", "Add text after the command.")
                return t(c, "📏 عدد الحروف: ${rest.length}", "📏 Characters: ${rest.length}")
            }
            "!wc" -> {
                if (rest.isBlank()) return t(c, "اكتب كلام بعد الأمر.", "Add text after the command.")
                val words = rest.split(Regex("\\s+")).filter { it.isNotBlank() }.size
                return t(c, "📝 الكلمات: $words · الحروف: ${rest.length}", "📝 Words: $words · Characters: ${rest.length}")
            }
            "!rate" -> {
                if (rest.isBlank()) return t(c, "اكتب حاجة أقيّمها: !rate الشاي", "Give me something to rate: !rate tea")
                val n = (abs(rest.hashCode() + Calendar.getInstance().get(Calendar.DAY_OF_YEAR)) % 10) + 1
                val stars = "⭐".repeat((n + 1) / 2)
                return t(c, "📊 «$rest»: $n/10 $stars", "📊 «$rest»: $n/10 $stars")
            }
            "!ship" -> {
                val parts = rest.split(Regex("\\s+و\\s+|\\s*[+&]\\s*|\\s+")).filter { it.isNotBlank() }
                if (parts.size < 2) return t(c, "اكتب اسمين: !ship أحمد سارة", "Send two names: !ship adam sara")
                val pct = abs((parts[0].hashCode() * 31 + parts[1].hashCode()) % 101)
                val line = when {
                    pct >= 85 -> t(c, "توأم روح 💞", "Soulmates 💞")
                    pct >= 60 -> t(c, "فيه كيمياء 😍", "There is chemistry 😍")
                    pct >= 35 -> t(c, "ينفع نجرب 🙂", "Worth a try 🙂")
                    else -> t(c, "بلاش أحسن 😅", "Maybe not 😅")
                }
                return card(t(c, "💘 التوافق", "💘 Match"), "${parts[0]} + ${parts[1]} = $pct%", line)
            }
            "!lucky" -> {
                val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
                val n = ((day * 37 + 11) % 99) + 1
                return card(t(c, "🍀 رقم حظك النهارده", "🍀 Your lucky number today"), "$n",
                    t(c, "بيتغير كل يوم.", "It changes every day."))
            }
            "!quote" -> return "💬 " + (if (lang(c) == "ar") quotesAr.random() else quotesEn.random())
            "!tip" -> return "💡 " + (if (lang(c) == "ar") tipsAr.random() else tipsEn.random())
            "!stats" -> {
                val recv = Store.getI(c, "recv_" + Store.today(), 0)
                val ok = Store.getI(c, "ok_" + Store.today(), 0)
                val players = GameExtras.allScores(c).size
                val noBtn = Store.getI(c, "notifNoAction_" + Store.today(), 0)
                return card(t(c, "📊 إحصائيات النهارده", "📊 Today"),
                    t(c, "رسائل وصلت: $recv", "Messages received: $recv"),
                    t(c, "ردود اتبعتت: $ok", "Replies sent: $ok"),
                    t(c, "لاعبين عندهم نقاط: $players", "Players with points: $players"),
                    t(c, "إشعارات من غير زر رد: $noBtn", "Notifications without a reply button: $noBtn"))
            }
        }
        return null
    }

    private val quotesAr = listOf(
        "اللي بيبدأ بداية صغيرة النهارده، بيكسب حاجة كبيرة بكرة.",
        "الوقت اللي بتستثمره في نفسك مش بيتضيع أبدًا.",
        "النجاح مش دايمًا كبير، ساعات بيبقى إنك مكملتش.",
        "خليك لطيف، كل واحد بيحارب حاجة مش باينة.",
        "أصعب خطوة هي الأولى، والباقي بيمشي.",
        "لو تعبت ارتاح، بس متبطلش.")
    private val quotesEn = listOf(
        "Small steps today beat big plans someday.",
        "Time spent on yourself is never wasted.",
        "Success is not always loud. Sometimes it is just showing up.",
        "Be kind, everyone is fighting something you cannot see.",
        "The first step is the hard one. The rest follows.",
        "Rest if you must, but do not quit.")
    private val tipsAr = listOf(
        "اقفل إشعارات الجروبات اللي مش مهمة، هتوفر وقت كبير.",
        "اشرب مياه قبل ما تحس بالعطش.",
        "اكتب المهمة الكبيرة على 3 خطوات صغيرة.",
        "خد 5 دقايق شمس كل يوم.",
        "نظّم شغلك قبل ما تبدأ، مش وإنت في النص.")
    private val tipsEn = listOf(
        "Mute the groups you do not need. It buys back real time.",
        "Drink water before you feel thirsty.",
        "Break a big task into three small steps.",
        "Get five minutes of sun every day.",
        "Plan before you start, not in the middle.")

    fun menu(c: Context): String = cmdPage(t(c, "🧰 أدوات", "🧰 Tools"), listOf(
        "!calc" to t(c, "آلة حاسبة، مثال 12*(3+4)", "calculator, e.g. 12*(3+4)"),
        "!random" to t(c, "رقم عشوائي، مثال من 1 لـ 100", "random number, e.g. 1 to 100"),
        "!time" to t(c, "الوقت والتاريخ", "time and date"),
        "!date" to t(c, "تاريخ النهارده", "today's date"),
        "!age" to t(c, "احسب عمرك من تاريخ ميلادك", "your age from your birthday"),
        "!bmi" to t(c, "مؤشر كتلة الجسم", "body mass index"),
        "!zodiac" to t(c, "برجك من الشهر واليوم", "your star sign"),
        "!uuid" to t(c, "معرف عشوائي", "a random id"),
        "!flip" to t(c, "اقلب أي كلام", "reverse any text"),
        "!upper" to t(c, "حروف كابيتال", "uppercase text"),
        "!lower" to t(c, "حروف صغيرة", "lowercase text"),
        "!len" to t(c, "عدد الحروف", "character count"),
        "!wc" to t(c, "عدد الكلمات", "word count"),
        "!rate" to t(c, "قيّم أي حاجة من 10", "rate anything out of 10"),
        "!ship" to t(c, "نسبة التوافق بين اسمين", "match two names"),
        "!lucky" to t(c, "رقم حظك النهارده", "your lucky number today"),
        "!quote" to t(c, "جملة تحفيزية", "a quote"),
        "!tip" to t(c, "نصيحة", "a tip"),
        "!stats" to t(c, "إحصائيات البوت", "bot statistics"),
        "!ping" to t(c, "هل البوت شغال", "is the bot alive"),
        "!me" to t(c, "سجّل يوزرك للمنشن", "register your username"),
        "!dev" to t(c, "حسابات المطور", "the developer's handles")))
}

// ------------------------------------------------------------------ how-to for tools
    fun howto(c: Context, k: String): String? {
        val rows = when (k) {
            "calc" -> t(c, "🧮 اكتب المسألة بعد الأمر. مثال: ", "🧮 Send the sum after the command. Example: ") + cmd("!calc 12*(3+4)")
            "random" -> t(c, "🎲 اكتب المدى. مثال: ", "🎲 Send the range. Example: ") + cmd("!random 1 100")
            "age" -> t(c, "🎂 اكتب تاريخ ميلادك. مثال: ", "🎂 Send your birthday. Example: ") + cmd("!age 2000-08-12")
            "bmi" -> t(c, "⚖️ اكتب الطول والوزن. مثال: ", "⚖️ Send height and weight. Example: ") + cmd("!bmi 175 70")
            "zodiac" -> t(c, "♈ اكتب الشهر واليوم. مثال: ", "♈ Send month and day. Example: ") + cmd("!zodiac 8 12")
            "rate" -> t(c, "⭐ اكتب الحاجة بعد الأمر. مثال: ", "⭐ Send the thing after the command. Example: ") + cmd("!rate قهوة")
            "ship" -> t(c, "💞 اكتب اسمين. مثال: ", "💞 Send two names. Example: ") + cmd("!ship علي سارة")
            "me" -> Users.help(c)
            "dev" -> Economy.devCard(c)
            "stats" -> t(c, "📊 إحصائيات البوت. الأمر: ", "📊 Bot statistics. Command: ") + cmd("!stats")
            else -> null
        }
        return rows
    }
}
