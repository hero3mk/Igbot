"""Draw docs/commands.png, the command cheat sheet in the README.

Run it from anywhere:  python3 docs/make_commands.py

The layout is measured, not eyeballed. The long-command gutter is sized from the widest
string in the table, every row is asserted to fit inside its column before anything is
drawn, and the script fails loudly if a single row would overflow.

Requires Pillow and the DejaVu, Quicksand and Noto Sans Arabic fonts.
"""
import os

# One source for the command list: category, then (short, long, English label, Arabic label).
CATS = [
 ("Games", "الألعاب", [
  ("!g", "!games", "games menu", "قائمة الألعاب"),
  ("!gs", "!games solo", "solo games", "ألعاب فردية"),
  ("!gg", "!games group", "group games", "ألعاب جماعية"),
  ("!gq", "!games quick", "quick commands", "أوامر سريعة"),
  ("!gt", "!games tools", "tools", "أدوات"),
  ("!gp", "!games points", "my points", "نقاطي"),
  ("!gx", "!game stop", "stop the running game", "إيقاف اللعبة"),
 ]),
 ("Basics", "الأساسيات", [
  ("!s", "!story", "the Radio, a story in four chapters", "قصة الراديو"),
  ("!l", "!lang", "reply language of this chat", "لغة الرد"),
  ("!h", "!howto", "how to play a game", "شرح لعبة"),
 ]),
 ("Solo games", "ألعاب فردية", [
  ("!gu", "!guess", "guess the number", "خمّن الرقم"),
  ("!rp", "!rps", "rock paper scissors", "حجر ورقة مقص"),
  ("!tv", "!trivia", "general knowledge", "معلومات عامة"),
  ("!hm", "!hangman", "hangman", "المشنقة"),
  ("!rd", "!riddle", "riddle", "لغز"),
  ("!hl", "!hilo", "higher or lower", "أعلى ولا أقل"),
  ("!mt", "!math", "quick math", "حساب سريع"),
  ("!sc", "!scramble", "unscramble the word", "حروف مبعثرة"),
  ("!wch", "!wordchain", "word chain", "سلسلة كلمات"),
  ("!em", "!emoji", "emoji riddle", "فك الإيموجي"),
  ("!tnf", "!truefalse", "true or false", "صح ولا غلط"),
  ("!sq", "!seq", "number sequence", "التسلسل"),
  ("!fl", "!flags", "name the flag", "الأعلام"),
  ("!od", "!odd", "the odd one out", "المختلف"),
  ("!ms", "!missing", "the missing letter", "الحرف الناقص"),
  ("!mm", "!memory", "memory order", "الذاكرة"),
  ("!cn", "!count", "count the letters", "عدد الحروف"),
  ("!ty", "!typing", "type the sentence", "اكتب الجملة"),
  ("!rv", "!reverse", "reverse the word", "اقلب الكلمة"),
  ("!srt", "!sort", "sort the numbers", "رتّب الأرقام"),
  ("!ck", "!clock", "clock reading", "الساعة"),
  ("!bb", "!bomb", "letter bomb", "قنبلة الحروف"),
  ("!pl", "!poll", "group poll", "تصويت جروب"),
  ("!ple", "!pollend", "close the poll and show it", "نتيجة التصويت"),
 ]),
 ("Quick", "سريعة", [
  ("!co", "!coin", "flip a coin", "رمي عملة"),
  ("!dc", "!dice", "roll a dice", "رمي نرد"),
  ("!8b", "!8ball", "magic ball", "كرة الحظ"),
  ("!fc", "!fact", "a random fact", "معلومة"),
  ("!tu", "!truth", "truth question", "صراحة"),
  ("!dr", "!dare", "dare", "جرأة"),
  ("!wy", "!wyr", "would you rather", "تفضل إيه"),
  ("!pi", "!pick", "pick one option", "اختار واحد"),
 ]),
 ("Points and shop", "النقاط والمتجر", [
  ("!so", "!score", "your points", "نقاطك"),
  ("!pr", "!profile", "your level and rank", "ملفك ومستواك"),
  ("!tp", "!top", "top 10 players", "أفضل 10"),
  ("!dy", "!daily", "daily bonus", "مكافأة اليوم"),
  ("!qu", "!quest", "today's challenge", "تحدي اليوم"),
  ("!sh", "!shop", "title shop", "متجر الألقاب"),
  ("!by", "!buy", "buy an item", "شراء"),
  ("!ti", "!title", "wear or remove a title", "لقبك"),
  ("!mst", "!mystats", "your statistics", "إحصائياتك"),
  ("!bd", "!badges", "badges you unlocked", "الشارات"),
  ("!ch", "!challenge", "challenge a player", "تحدي لاعب"),
  ("!ac", "!accept", "accept a challenge", "اقبل التحدي"),
  ("!rf", "!refuse", "refuse a challenge", "ارفض التحدي"),
 ]),
 ("Mafia", "مافيا", [
  ("!m", "!mafia", "mafia, and the help", "مافيا"),
  ("!jn", "!join", "join the round", "انضم"),
  ("!go", "!start", "start the round", "ابدأ"),
  ("!rl", "!role", "your role", "دورك"),
  ("!kl", "!kill", "night kill", "اقتل"),
  ("!sv", "!save", "save a player", "انقذ"),
  ("!chk", "!check", "investigate a player", "افحص"),
  ("!vo", "!vote", "vote", "صوّت"),
  ("!sts", "!status", "who is still in", "الحالة"),
 ]),
 ("Party quiz", "مسابقة جماعية", [
  ("!pa", "!party", "party quiz, and the help", "مسابقة جماعية"),
  ("!pj", "!pjoin", "join a party", "انضم للمسابقة"),
  ("!px", "!pstart", "start a party", "ابدأ المسابقة"),
  ("!py", "!pstatus", "party status", "حالة المسابقة"),
 ]),
 ("Tools", "أدوات", [
  ("!t", "!tools", "tools menu", "قائمة الأدوات"),
  ("!ca", "!calc", "calculator", "آلة حاسبة"),
  ("!rn", "!random", "random number", "رقم عشوائي"),
  ("!tm", "!time", "time", "الوقت"),
  ("!dt", "!date", "today's date", "التاريخ"),
  ("!ag", "!age", "age from a birthday", "احسب عمرك"),
  ("!zo", "!zodiac", "zodiac sign", "برجك"),
  ("!uu", "!uuid", "a uuid", "معرّف فريد"),
  ("!fp", "!flip", "flip text upside down", "اقلب النص"),
  ("!up", "!upper", "UPPERCASE", "كابيتال"),
  ("!lw", "!lower", "lowercase", "حروف صغيرة"),
  ("!rt", "!rate", "rate something", "قيّم حاجة"),
  ("!sp", "!ship", "two names together", "توافق اسمين"),
  ("!lk", "!lucky", "lucky number", "رقم الحظ"),
  ("!qt", "!quote", "a quote", "اقتباس"),
  ("!sg", "!stats", "bot statistics", "إحصائيات البوت"),
  ("!pg", "!ping", "is the bot alive", "اختبار"),
  ("!dvl", "!developer", "the developer's handles", "حسابات المطور"),
 ]),
 ("More", "كمان", [
  ("!hp", "!howtopack", "the extra games", "ألعاب إضافية"),
  ("!myq", "!myquiz", "your own questions", "أسئلتك"),
  ("!myc", "!mycontent", "your own content", "محتواك"),
  ("!hlp", "!help", "help", "مساعدة"),
  ("!lng", "!language", "reply language (other spelling)", "لغة الرد"),
 ]),
]

from PIL import Image, ImageDraw, ImageFont, ImageFilter

# ---- geometry
W = 1280
PADX = 56
COLGAP = 48
COLW = (W - 2 * PADX - COLGAP) // 2          # 560
CARD_PAD = 18
ROW = 30
HEADH = 34
GAP = 18
TOP = 200
SHORT_SLOT = 52                              # width reserved for the short form
LABEL_GAP = 12
RIGHT_PAD = 18                               # inner padding of the card, right side

# ---- fonts
qb = "/usr/share/fonts/truetype/quicksand/Quicksand-Bold.ttf"
qm = "/usr/share/fonts/truetype/quicksand/Quicksand-Medium.ttf"
arB = "/usr/share/fonts/truetype/noto/NotoSansArabic-Bold.ttf"
arR = "/usr/share/fonts/truetype/noto/NotoSansArabic-Regular.ttf"
monoB = "/usr/share/fonts/truetype/dejavu/DejaVuSansMono-Bold.ttf"
mono = "/usr/share/fonts/truetype/dejavu/DejaVuSansMono.ttf"

f_title = ImageFont.truetype(qb, 50)
f_sub = ImageFont.truetype(qm, 22)
f_cat = ImageFont.truetype(qb, 23)
f_catAr = ImageFont.truetype(arB, 19)
f_short = ImageFont.truetype(monoB, 19)
f_lbl = ImageFont.truetype(arR, 17)
f_long = ImageFont.truetype(mono, 13)

measure = ImageDraw.Draw(Image.new("RGB", (8, 8)))

# ---- size the long-command gutter from the data
LONG_W = max(measure.textlength(l, font=f_long) for _, _, rows in CATS for _, l, _, _ in rows)
LONGGUT = int(LONG_W) + 12
LONG_RIGHT = COLW - CARD_PAD - RIGHT_PAD    # right edge of the gutter inside the card
LONG_LEFT = LONG_RIGHT - LONGGUT
LABEL_MAX = LONG_LEFT - LABEL_GAP - CARD_PAD - SHORT_SLOT

print(f"widest long command: {LONG_W:.1f}px -> gutter {LONGGUT}px")
print(f"label area: {LABEL_MAX}px")

# ---- assert every row fits before drawing anything
worst = {"long": (0.0, ""), "label": (0.0, ""), "short": (0.0, ""), "fill": (0.0, "")}
problems = []
for en, ar, rows in CATS:
    for short, long, lbl_en, lbl_ar in rows:
        w_short = measure.textlength(short, font=f_short)
        w_lbl = measure.textlength(lbl_ar, font=f_lbl)
        w_long = measure.textlength(long, font=f_long)
        for k, w, s in (("short", w_short, short), ("label", w_lbl, lbl_ar), ("long", w_long, long)):
            if w > worst[k][0]:
                worst[k] = (w, s)
        if w_short > SHORT_SLOT - 6:
            problems.append(f"short {short} {w_short:.1f} > {SHORT_SLOT - 6}")
        if w_lbl > LABEL_MAX:
            problems.append(f"label {lbl_ar} {w_lbl:.1f} > {LABEL_MAX}")
        if w_long > LONGGUT - 6:
            problems.append(f"long {long} {w_long:.1f} > {LONGGUT - 6}")
        used = CARD_PAD + SHORT_SLOT + w_lbl + LABEL_GAP + LONGGUT + RIGHT_PAD
        if used > COLW:
            problems.append(f"row {short}/{long} uses {used:.1f} of {COLW}")
        if used > worst["fill"][0]:
            worst["fill"] = (used, f"{short} {long}")
if problems:
    print("OVERFLOW:")
    for p in problems:
        print("  " + p)
    raise SystemExit(1)
print("all 91 rows fit:", len([r for _, _, rows in CATS for r in rows]), "rows checked")
print(f"worst short {worst['short'][0]:.1f} ({worst['short'][1]}), "
      f"worst label {worst['label'][0]:.1f} ({worst['label'][1]}), "
      f"worst long {worst['long'][0]:.1f} ({worst['long'][1]}), "
      f"fullest row {worst['fill'][0]:.1f}px of {COLW} ({worst['fill'][1]})")

# ---- balance the two columns by height
def block_h(rows):
    return CARD_PAD * 2 + HEADH + ROW * len(rows)

# keep the reading order, but pick the split that makes the two columns closest in height
def col_h(cats):
    return sum(block_h(c[2]) + GAP for c in cats)

best = min(range(1, len(CATS)), key=lambda k: abs(col_h(CATS[:k]) - col_h(CATS[k:])))
cols = [CATS[:best], CATS[best:]]
heights = [col_h(cols[0]), col_h(cols[1])]
print(f"split after {best} groups: left {heights[0]}px, right {heights[1]}px")

H = TOP + max(heights) + 64
BG = (10, 9, 16)          # D2 background
SURF = (19, 17, 27)       # D2 card surface
EDGE = (46, 41, 66)
MAG = (255, 45, 149)
CY = (34, 225, 255)
INK = (247, 245, 255)
INK2 = (196, 190, 216)
MUT = (143, 137, 168)

def ramp(w, h):
    im = Image.new("RGB", (w, h))
    dd = ImageDraw.Draw(im)
    for x in range(w):
        t = x / max(1, w - 1)
        c = tuple(int(MAG[i] * (1 - t) + CY[i] * t) for i in range(3))
        dd.line([(x, 0), (x, h - 1)], fill=c)
    return im

img = Image.new("RGB", (W, H), BG)
glow = Image.new("RGB", (W, H), (0, 0, 0))
gd = ImageDraw.Draw(glow)
gd.ellipse([-260, -300, 620, 240], fill=(74, 10, 42))
gd.ellipse([700, -340, 1560, 200], fill=(4, 48, 64))
img = Image.blend(img, glow.filter(ImageFilter.GaussianBlur(130)), 0.85)
d = ImageDraw.Draw(img)

d.text((PADX, 50), "Command cheat sheet", font=f_title, fill=INK)
d.text((PADX + 2, 116), "The short form on the left, the full command in grey. Both work, and every one of them takes an argument.",
       font=f_sub, fill=INK2)
d.text((PADX + 2, 144), "الأمر القصير الأول، والأمر الطويل بعده. الاتنين شغالين.",
       font=ImageFont.truetype(arR, 20), fill=MUT, direction="rtl", language="ar")
img.paste(ramp(W - 2 * PADX, 2), (PADX, 188))

for ci, col in enumerate(cols):
    x = PADX + ci * (COLW + COLGAP)
    y = TOP
    for en, ar, rows in col:
        h = block_h(rows)
        d.rounded_rectangle([x, y, x + COLW, y + h], radius=16, fill=SURF, outline=EDGE, width=1)
        d.text((x + CARD_PAD, y + CARD_PAD + 2), en.upper(), font=f_cat, fill=MAG)
        arw = measure.textlength(ar, font=f_catAr)
        d.text((x + COLW - CARD_PAD - RIGHT_PAD - arw, y + CARD_PAD + 6), ar, font=f_catAr, fill=INK2,
               direction="rtl", language="ar")
        ry = y + CARD_PAD + HEADH
        for short, long, lbl_en, lbl_ar in rows:
            d.text((x + CARD_PAD, ry + 3), short, font=f_short, fill=CY)
            d.text((x + CARD_PAD + SHORT_SLOT, ry + 6), lbl_ar, font=f_lbl, fill=INK, direction="rtl", language="ar")
            lw = measure.textlength(long, font=f_long)
            d.text((x + LONG_RIGHT - lw, ry + 7), long, font=f_long, fill=MUT)
            ry += ROW
        y += h + GAP

d.text((PADX, H - 44), "Replix  ·  the full command works too, in Arabic or English chats",
       font=ImageFont.truetype(qm, 16), fill=MUT)
img.paste(ramp(W, 4), (0, H - 4))
img.save(os.path.join(os.path.dirname(os.path.abspath(__file__)), "commands.png"))
print("saved", img.size)
