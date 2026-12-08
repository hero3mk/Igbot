"""Draw docs/banner.png: the D2 banner.

The launcher mark and the banner share one palette and one grid: a magenta light from the
top right, a cyan hint at the bottom left, a halftone that fades out under the text column,
and every element on a measured edge. The canvas is 1280x400 so the banner stays sharp on a
2x screen after GitHub scales it down to the content width.

Run it from the repository root:  python3 docs/make_banner.py
Requires Pillow and the Noto Sans, Noto Sans Arabic and Noto Sans Mono fonts.
"""
import os
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import math

BGC = (10, 9, 16)
SURF = (19, 17, 27)
INK = (247, 245, 255)
MUT = (150, 144, 172)
MAG = (255, 45, 149)
CY = (34, 225, 255)
LIME = (198, 255, 61)
RED = (226, 58, 58)
RED_D = (150, 24, 30)
NB = "/usr/share/fonts/truetype/noto/"
LATB = NB + "NotoSans-Bold.ttf"                 # wordmark, one Latin family across banner + UI
LAT = NB + "NotoSans-Regular.ttf"
LATM = NB + "NotoSans-Medium.ttf"
MONO = NB + "NotoSansMono-Regular.ttf"
MONOB = NB + "NotoSansMono-Bold.ttf"
AR_B = NB + "NotoSansArabic-Bold.ttf"           # same family as the app's Arabic headlines
AR_M = NB + "NotoSansArabic-Medium.ttf"

# the mark's geometry, in the 108-unit adaptive-icon viewport
BUBBLE = (33, 37, 75, 65)
TAIL = [(44, 63), (44, 73.5), (56, 63)]
SHAFT = (42, 49, 60, 53)
HEAD = [(60, 45), (60, 57), (68, 51)]
CONE = [(41.0, 33.0), (67.0, 31.0), (60.0, 23.5)]
FOLD = [(56.0, 30.6), (67.0, 31.0), (60.0, 23.5)]
BAND = [(37.5, 30.6), (69.5, 28.8), (69.9, 36.2), (37.9, 38.0)]
POM = (60.0, 24.6, 2.4)


def icon(size, with_hat=True, ss=6):
    big = size * ss
    u = big / 108.0
    img = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([0, 0, big - 1, big - 1], radius=round(big * 0.235), fill=BGC)
    # magenta bloom bottom right, clipped to the tile
    glow = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([big * 0.35, big * 0.35, big * 1.25, big * 1.25], fill=MAG + (90,))
    glow = glow.filter(ImageFilter.GaussianBlur(big * 0.16))
    mask = Image.new("L", (big, big), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, big - 1, big - 1], radius=round(big * 0.235), fill=255)
    img.alpha_composite(Image.composite(glow, Image.new("RGBA", (big, big), (0, 0, 0, 0)), mask))
    # faint halftone, clipped
    ht = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    hd = ImageDraw.Draw(ht)
    step = max(2, int(big * 0.055))
    for y in range(0, big, step):
        for x in range(0, big, step):
            hd.ellipse([x, y, x + step * 0.16, y + step * 0.16], fill=(255, 255, 255, 26))
    img.alpha_composite(Image.composite(ht, Image.new("RGBA", (big, big), (0, 0, 0, 0)), mask))
    d.rounded_rectangle([1, 1, big - 2, big - 2], radius=round(big * 0.235), outline=(255, 255, 255, 46),
                        width=max(1, big // 160))

    def px(x, y):
        return (x * u, y * u)

    d.rounded_rectangle([*px(BUBBLE[0], BUBBLE[1]), *px(BUBBLE[2], BUBBLE[3])], radius=7 * u, fill=MAG)
    d.polygon([px(*q) for q in TAIL], fill=MAG)
    d.rectangle([*px(SHAFT[0], SHAFT[1]), *px(SHAFT[2], SHAFT[3])], fill=BGC)
    d.polygon([px(*q) for q in HEAD], fill=BGC)
    if with_hat:
        d.polygon([px(*q) for q in CONE], fill=RED)
        d.polygon([px(*q) for q in FOLD], fill=RED_D)
        x, y, r = POM
        d.ellipse([*px(x - r, y - r), *px(x + r, y + r)], fill=(255, 255, 255))
        # brim: a stadium band following the bubble's top edge
        band = Image.new("RGBA", (big, big), (0, 0, 0, 0))
        bd = ImageDraw.Draw(band)
        bd.rounded_rectangle([px(BAND[0][0], BAND[0][1]), px(BAND[2][0], BAND[2][1])],
                             radius=3.9 * u, fill=(255, 255, 255))
        band = band.rotate(-3.2, center=px(54, 34), resample=Image.BICUBIC)
        img.alpha_composite(band)
    return img.resize((size, size), Image.LANCZOS)


def ft(p, s):
    return ImageFont.truetype(p, s)


def tracked(d, x, y, s, font, fill, track=0, last_fill=None):
    cx = x
    for i, ch in enumerate(s):
        d.text((cx, y), ch, font=font, fill=(last_fill if (last_fill and i == len(s) - 1) else fill))
        cx += d.textlength(ch, font=font) + track
    return cx - track


def banner(W=1280, H=400, path="docs/banner.png"):
    img = Image.new("RGBA", (W, H), BGC + (255,))
    # background light: one magenta source top right, one cyan hint bottom left
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([W - 560, -260, W + 120, 260], fill=MAG + (60,))
    gd.ellipse([-160, H - 150, 260, H + 210], fill=CY + (26,))
    img.alpha_composite(glow.filter(ImageFilter.GaussianBlur(90)))
    # halftone: visible, and it fades out over the text column
    ht = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    hd = ImageDraw.Draw(ht)
    for y in range(0, H + 10, 10):
        for x in range(0, W + 10, 10):
            hd.ellipse([x, y, x + 2.6, y + 2.6], fill=MAG + (30,))
    m = Image.new("L", (W, H), 0)
    md = ImageDraw.Draw(m)
    md.ellipse([W - 620, -300, W + 100, 300], fill=255)
    md.ellipse([-200, H - 200, 300, H + 220], fill=150)
    md.rectangle([60, 60, 700, 340], fill=0)
    m = m.filter(ImageFilter.GaussianBlur(70))
    img.alpha_composite(Image.composite(ht, Image.new("RGBA", (W, H), (0, 0, 0, 0)), m))

    d = ImageDraw.Draw(img)
    M = 96
    # ---- left column: mark, wordmark, Arabic headline, two Latin lines
    ic = icon(104)
    img.alpha_composite(ic, (M, 104))
    wf = ft(LATB, 96)
    wtop, wbase = 104 + wf.getbbox("R")[1], 104 + wf.getbbox("R")[3]   # cap top / baseline
    wend = tracked(d, M + 132, 104, "REPLIX", wf, (255, 255, 255), track=-2.0, last_fill=MAG)
    # version tag: opt-in detail, so it hangs on the wordmark's cap centre, not the baseline
    vf = ft(MONO, 16)
    vw = d.textlength("v2.8.12", font=vf) + 34
    vy = (wtop + wbase) / 2 - 16
    d.rounded_rectangle([wend + 24, vy, wend + 24 + vw, vy + 32], radius=16, outline=(255, 255, 255, 46), width=1)
    d.text((wend + 24 + vw / 2, vy + 8), "v2.8.12", font=vf, fill=MUT, anchor="ma")
    # Arabic headline: Noto Sans Arabic Bold, one RTL run, left edge on the lockup's axis
    d.text((M, 210), "بوت ردود تلقائية على إنستجرام، وأشياء أخرى", font=ft(AR_B, 30), fill=INK,
           anchor="la", direction="rtl", language="ar")
    # two Latin lines under it: what it is, then how it runs
    d.text((M, 272), "Instagram auto-reply bot for Android", font=ft(LAT, 19), fill=MUT)
    d.text((M, 297), "on-device  ·  no server", font=ft(LAT, 19), fill=MUT)

    # ---- right column: one edge, one rhythm
    R = W - M
    CW_ = 286
    y = 80
    for cmd, label in [("!g", "games"), ("!gs", "solo"), ("!hm", "hangman"), ("!m", "mafia"), ("!s", "story")]:
        x0 = R - CW_
        d.rounded_rectangle([x0, y, x0 + CW_, y + 40], radius=10, fill=SURF, outline=(255, 255, 255, 26), width=1)
        d.text((x0 + 16, y + 9), cmd, font=ft(MONOB, 19), fill=CY)          # command, Latin, LTR
        d.text((x0 + CW_ - 16, y + 9), label, font=ft(LATM, 19), fill=INK, anchor="ra")  # English word
        y += 50
    img.convert("RGB").save(path)

if __name__ == "__main__":
    here = os.path.dirname(os.path.abspath(__file__))
    banner(path=os.path.join(here, "banner.png"))
