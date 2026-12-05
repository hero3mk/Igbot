#!/usr/bin/env python3
"""Draw docs/banner.png.

GitHub shows the banner about 830 px wide, so the canvas is drawn at 1280x400 and
nothing that matters sits inside the outer 10%: the icon, the text, the chips and the
version pill all start at x=128 or further in, and the blue rule is inset so it cannot
look like it runs off the edge.
"""
from PIL import Image, ImageDraw, ImageFont

W, H = 1280, 400
M = 128                      # 10% safe margin, left and right
TOP_MARGIN = 44              # > 10% of the height
BOTTOM_RULE_Y = H - 52       # 47 px from the bottom edge

BG_TOP = (17, 33, 66)
BG_BOTTOM = (9, 18, 38)
ACCENT = (37, 99, 235)
ICON_BG = (30, 58, 138)
CHIP_FILL = (18, 34, 68)
CHIP_BORDER = (44, 78, 148)
WHITE = (255, 255, 255)
SOFT = (199, 210, 229)
DIM = (150, 168, 196)

DEJAVU = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
DEJAVU_BOLD = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
DEJAVU_MONO_BOLD = "/usr/share/fonts/truetype/dejavu/DejaVuSansMono-Bold.ttf"
ARABIC = "/usr/share/fonts/truetype/noto/NotoSansArabic-Regular.ttf"

f_title = ImageFont.truetype(DEJAVU_BOLD, 88)
f_sub = ImageFont.truetype(DEJAVU, 30)
f_small = ImageFont.truetype(DEJAVU, 21)
f_chip_cmd = ImageFont.truetype(DEJAVU_MONO_BOLD, 24)
f_chip_label = ImageFont.truetype(DEJAVU, 22)
f_ver = ImageFont.truetype(DEJAVU, 22)

img = Image.new("RGB", (W, H))
d = ImageDraw.Draw(img)

# background: vertical gradient
for y in range(H):
    t = y / (H - 1)
    d.line([(0, y), (W, y)], fill=tuple(round(BG_TOP[i] + (BG_BOTTOM[i] - BG_TOP[i]) * t) for i in range(3)))

# app icon: white chat bubble with a reply arrow, on the brand blue
icon_x, icon_y, icon_s = M, 136, 128
d.rounded_rectangle([icon_x, icon_y, icon_x + icon_s, icon_y + icon_s], radius=30, fill=ICON_BG)
bx0, by0, bx1, by1 = icon_x + 26, icon_y + 34, icon_x + icon_s - 26, icon_y + 84
d.rounded_rectangle([bx0, by0, bx1, by1], radius=12, fill=WHITE)
d.polygon([(bx0 + 20, by1 - 2), (bx0 + 20, by1 + 16), (bx0 + 42, by1 - 2)], fill=WHITE)
ax0, ax1, ay = bx0 + 16, bx1 - 20, (by0 + by1) // 2
d.line([(ax0, ay), (ax1 - 6, ay)], fill=ICON_BG, width=7)
d.polygon([(ax1 - 8, ay - 11), (ax1 - 8, ay + 11), (ax1 + 6, ay)], fill=ICON_BG)

# title and lines
tx = icon_x + icon_s + 30
d.text((tx, 104), "Replix", font=f_title, fill=WHITE)
d.text((tx + 3, 206), "Instagram auto-reply bot for Android", font=f_sub, fill=SOFT)
# the line under the Android subtitle: Arabic, so it is drawn right-to-left
ar_short = "وأشياء كثيرة أخرى"
f_ar_short = ImageFont.truetype(ARABIC, 19)   # same size and place as the line it replaced
d.text((tx + 3, 250), ar_short, font=f_ar_short, fill=SOFT, direction="rtl", language="ar")

# the Arabic line, shrunk until it fits left of the chips
ar = "بوت ردود تلقائية على إنستجرام، ألعاب وقصة، عربي وإنجليزي"
max_w = 600
size = 28
while size > 16:
    f_ar = ImageFont.truetype(ARABIC, size)
    if d.textlength(ar, font=f_ar, direction="rtl") <= max_w:
        break
    size -= 1
d.text((tx + 3, 288), ar, font=f_ar, fill=SOFT, direction="rtl", language="ar")

# command chips, right aligned, each pill sized to its own text
chips = [("!g", "games"), ("!gs", "solo"), ("!hm", "hangman"), ("!m", "mafia"), ("!s", "story")]
right = W - M
chip_h, gap, pad = 38, 12, 18
y = 96
for cmd, label in chips:
    cw = d.textlength(cmd, font=f_chip_cmd)
    lw = d.textlength(label, font=f_chip_label)
    w = pad + cw + 14 + lw + pad
    x0 = right - w
    d.rounded_rectangle([x0, y, x0 + w, y + chip_h], radius=chip_h // 2, fill=CHIP_FILL, outline=CHIP_BORDER, width=2)
    ty = y + (chip_h - 26) // 2
    d.text((x0 + pad, ty), cmd, font=f_chip_cmd, fill=WHITE)
    d.text((x0 + pad + cw + 14, ty + 1), label, font=f_chip_label, fill=(169, 188, 218))
    y += chip_h + gap

# version pill, inside the top margin
ver = "v2.7.5"
vw = d.textlength(ver, font=f_ver)
vx1, vy0, vh = W - M, TOP_MARGIN, 38
vx0 = vx1 - (vw + 40)
d.rounded_rectangle([vx0, vy0, vx1, vy0 + vh], radius=vh // 2, fill=(16, 31, 62), outline=CHIP_BORDER, width=2)
d.text((vx0 + 20, vy0 + (vh - 26) // 2), ver, font=f_ver, fill=SOFT)

# the rule, inset on both sides so it cannot look cut off
d.rounded_rectangle([M, BOTTOM_RULE_Y, W - M, BOTTOM_RULE_Y + 5], radius=2, fill=ACCENT)

# nothing may cross into the chips column, and nothing may leave the safe margin
chips_left = 942
for label, box in [("arabic short", d.textbbox((tx + 3, 250), ar_short, font=f_ar_short, direction="rtl", language="ar")),
                   ("arabic long", d.textbbox((tx + 3, 288), ar, font=f_ar, direction="rtl", language="ar"))]:
    assert box[0] >= M, f"{label} leaves the left margin: {box}"
    assert box[2] < chips_left, f"{label} runs into the chips: {box}"
    assert box[1] >= 0 and box[3] <= H, f"{label} leaves the canvas: {box}"
    print(f"{label}: x {box[0]}..{box[2]}  y {box[1]}..{box[3]}  (chips start at {chips_left})")

img.save("docs/banner.png")
print("banner", img.size)
