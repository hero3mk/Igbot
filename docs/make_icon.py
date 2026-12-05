"""Draw the Replix launcher icon from the D2 mark.

Run it from the repository root:  python3 docs/make_icon.py

It writes the legacy square and round icons for every density, and the adaptive-icon
foreground layer (the mark alone, on transparent, sized for the 66dp safe zone).
The adaptive background is the plain #0A0910 colour in values/ic_launcher_background.xml.

Requires Pillow.
"""
import os
from PIL import Image, ImageDraw, ImageFilter

BGC = (10, 9, 16)
MAG = (255, 45, 149)
RED = (226, 58, 58)
RED_D = (150, 24, 30)

# the mark, in the 108-unit adaptive-icon viewport
BUBBLE = (33, 37, 75, 65)
TAIL = [(44, 63), (44, 73.5), (56, 63)]
SHAFT = (42, 49, 60, 53)
HEAD = [(60, 45), (60, 57), (68, 51)]
CONE = [(41.0, 33.0), (67.0, 31.0), (60.0, 23.5)]
FOLD = [(56.0, 30.6), (67.0, 31.0), (60.0, 23.5)]
BAND = [(37.5, 30.6), (69.5, 28.8), (69.9, 36.2), (37.9, 38.0)]
POM = (60.0, 24.6, 2.4)

RES = os.path.join("app", "src", "main", "res")
DENSITIES = [("mdpi", 1.0), ("hdpi", 1.5), ("xhdpi", 2.0), ("xxhdpi", 3.0), ("xxxhdpi", 4.0)]


def _draw_mark(img, d, u, ox=0.0, oy=0.0, scale=1.0):
    """The bubble, its cut-out wand and the hat, at u px per viewport unit."""
    def px(x, y):
        return ((ox + (x - 54) * scale) * u, (oy + (y - 54) * scale) * u)

    def box(x0, y0, x1, y1):
        a = px(x0, y0)
        b = px(x1, y1)
        return [a[0], a[1], b[0], b[1]]

    d.rounded_rectangle(box(*BUBBLE), radius=7 * u * scale, fill=MAG)
    d.polygon([px(*q) for q in TAIL], fill=MAG)
    d.rectangle(box(*SHAFT), fill=BGC)
    d.polygon([px(*q) for q in HEAD], fill=BGC)
    d.polygon([px(*q) for q in CONE], fill=RED)
    d.polygon([px(*q) for q in FOLD], fill=RED_D)
    x, y, r = POM
    c = px(x, y)
    rr = r * u * scale
    d.ellipse([c[0] - rr, c[1] - rr, c[0] + rr, c[1] + rr], fill=(255, 255, 255))
    # the brim: a stadium band along the bubble's top edge, tilted like the hat
    band = Image.new("RGBA", img.size, (0, 0, 0, 0))
    bd = ImageDraw.Draw(band)
    bd.rounded_rectangle(box(BAND[0][0], BAND[0][1], BAND[2][0], BAND[2][1]),
                         radius=3.9 * u * scale, fill=(255, 255, 255))
    band = band.rotate(-3.2, center=px(54, 34), resample=Image.BICUBIC)
    img.alpha_composite(band)


def tile(size, ss=6):
    """The full icon: dark tile, magenta bloom, halftone, the mark. For legacy launchers."""
    big = size * ss
    u = big / 108.0
    img = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    r = round(big * 0.235)
    d.rounded_rectangle([0, 0, big - 1, big - 1], radius=r, fill=BGC)
    glow = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([big * 0.35, big * 0.35, big * 1.25, big * 1.25], fill=MAG + (90,))
    glow = glow.filter(ImageFilter.GaussianBlur(big * 0.16))
    mask = Image.new("L", (big, big), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, big - 1, big - 1], radius=r, fill=255)
    img.alpha_composite(Image.composite(glow, Image.new("RGBA", (big, big), (0, 0, 0, 0)), mask))
    ht = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    hd = ImageDraw.Draw(ht)
    step = max(2, int(big * 0.055))
    for y in range(0, big, step):
        for x in range(0, big, step):
            hd.ellipse([x, y, x + step * 0.16, y + step * 0.16], fill=(255, 255, 255, 26))
    img.alpha_composite(Image.composite(ht, Image.new("RGBA", (big, big), (0, 0, 0, 0)), mask))
    d.rounded_rectangle([1, 1, big - 2, big - 2], radius=r, outline=(255, 255, 255, 46), width=max(1, big // 160))
    _draw_mark(img, d, u, ox=54, oy=54)
    return img.resize((size, size), Image.LANCZOS)


def foreground(size, scale=1.15, ss=6):
    """The mark alone on transparent, for the adaptive-icon foreground layer."""
    big = size * ss
    u = big / 108.0
    img = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    _draw_mark(img, d, u, ox=54, oy=54, scale=scale)
    return img.resize((size, size), Image.LANCZOS)


def round_crop(img):
    m = Image.new("L", img.size, 0)
    ImageDraw.Draw(m).ellipse([0, 0, img.size[0] - 1, img.size[1] - 1], fill=255)
    out = img.copy()
    out.putalpha(m)
    return out


def main():
    for name, scale in DENSITIES:
        legacy = int(round(48 * scale))
        sq = tile(legacy)
        rd = round_crop(tile(legacy))
        for d in (f"mipmap-{name}", f"drawable-{name}"):
            os.makedirs(os.path.join(RES, d), exist_ok=True)
        sq.save(os.path.join(RES, f"mipmap-{name}", "ic_launcher.png"))
        rd.save(os.path.join(RES, f"mipmap-{name}", "ic_launcher_round.png"))
        fg = int(round(108 * scale))
        foreground(fg).save(os.path.join(RES, f"drawable-{name}", "ic_launcher_foreground.png"))
        print(f"{name}: legacy {legacy}px, foreground {fg}px")


if __name__ == "__main__":
    main()
