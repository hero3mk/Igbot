package com.mybot.igreply

/**
 * Short forms for the long commands, because a group message has to be quick to type.
 *
 * Every long command keeps working exactly as before. This only rewrites the first word of a
 * message, so "!gs" becomes "!games solo" and "!hm ar" becomes "!hangman ar" before anything else
 * looks at it.
 *
 * The rule is easy to remember: two letters taken from the command itself. The games sections and
 * three everyday commands have a fixed short form instead (!g !gs !gg !gq !gt !gp !gx !s !l !h),
 * and the menus print the short form first with the long one after it.
 */
object Short {

    private val aliases: Map<String, String> = mapOf(
        // games: the sections, then one line to stop a running game
        "!g" to "!games",
        "!gs" to "!games solo",
        "!gg" to "!games group",
        "!gq" to "!games quick",
        "!gt" to "!games tools",
        "!gp" to "!games points",
        "!gx" to "!game stop",

        // the three he uses most
        "!s" to "!story",
        "!l" to "!lang",
        "!h" to "!howto",

        // solo games
        "!gu" to "!guess",
        "!rp" to "!rps",
        "!tv" to "!trivia",
        "!hm" to "!hangman",
        "!rd" to "!riddle",
        "!hl" to "!hilo",
        "!mt" to "!math",
        "!sc" to "!scramble",
        "!wch" to "!wordchain",
        "!em" to "!emoji",
        "!tnf" to "!truefalse",
        "!sq" to "!seq",
        "!fl" to "!flags",
        "!od" to "!odd",
        "!ms" to "!missing",
        "!mm" to "!memory",
        "!cn" to "!count",
        "!ty" to "!typing",
        "!rv" to "!reverse",
        "!srt" to "!sort",
        "!ck" to "!clock",
        "!bb" to "!bomb",
        "!pl" to "!poll",
        "!ple" to "!pollend",

        // quick and social
        "!co" to "!coin",
        "!dc" to "!dice",
        "!8b" to "!8ball",
        "!fc" to "!fact",
        "!tu" to "!truth",
        "!dr" to "!dare",
        "!wy" to "!wyr",
        "!pi" to "!pick",

        // points, shop and profile
        "!so" to "!score",
        "!pr" to "!profile",
        "!tp" to "!top",
        "!dy" to "!daily",
        "!qu" to "!quest",
        "!sh" to "!shop",
        "!by" to "!buy",
        "!ti" to "!title",
        "!mst" to "!mystats",
        "!bd" to "!badges",
        "!ch" to "!challenge",
        "!ac" to "!accept",
        "!rf" to "!refuse",

        // mafia
        "!m" to "!mafia",
        "!jn" to "!join",
        "!go" to "!start",
        "!rl" to "!role",
        "!kl" to "!kill",
        "!sv" to "!save",
        "!chk" to "!check",
        "!vo" to "!vote",
        "!sts" to "!status",

        // party quiz
        "!pa" to "!party",
        "!pj" to "!pjoin",
        "!px" to "!pstart",
        "!py" to "!pstatus",

        // tools
        "!t" to "!tools",
        "!ca" to "!calc",
        "!rn" to "!random",
        "!tm" to "!time",
        "!dt" to "!date",
        "!ag" to "!age",
        "!zo" to "!zodiac",
        "!uu" to "!uuid",
        "!fp" to "!flip",
        "!up" to "!upper",
        "!lw" to "!lower",
        "!rt" to "!rate",
        "!sp" to "!ship",
        "!lk" to "!lucky",
        "!qt" to "!quote",
        "!sg" to "!stats",
        "!pg" to "!ping",
        "!dvl" to "!developer",

        // the rest
        "!hp" to "!howtopack",
        "!myq" to "!myquiz",
        "!myc" to "!mycontent",
        "!hlp" to "!help",
        "!lng" to "!language"
    )

    private val back: Map<String, String> =
        aliases.entries.associate { (short, long) -> long to short }

    /** The message with its first word turned back into the full command, if it was a short one. */
    fun expand(text: String): String {
        val t = text.trim()
        if (t.length < 2 || t[0] != '!') return text
        val head = t.split(Regex("\\s+"), 2)
        val long = aliases[head[0].lowercase()] ?: return text
        val rest = if (head.size > 1) head[1].trim() else ""
        return if (rest.isEmpty()) long else long + " " + rest
    }

    /** The short form of a long command, or the command itself when it has none. */
    fun of(long: String): String = back[long] ?: long

    /** A menu line: the short form first, then the label, then the long form it stands for. */
    fun line(long: String, label: String): String {
        val s = of(long)
        return if (s == long) cmd(long) + "  " + label
        else cmd(s) + "  " + label + "  " + cmd("(" + long + ")")
    }

    /** How many commands have a short form, for the diagnostics screen. */
    fun count(): Int = aliases.size
}
