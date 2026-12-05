#!/usr/bin/env python3
"""Draw the launcher icons from the same geometry as the README banner icon.

The adaptive icon (API 26+) is a vector foreground on a solid blue background, so the
launcher's own mask decides the shape. Older devices and the Play Store get flat PNGs
with the squircle baked in, drawn here.

Geometry, in the 108x108 adaptive viewport, is the banner glyph scaled to the safe zone:
the whole mark stays inside a 33 dp radius circle around the centre, so no launcher mask
can crop it.
"""
from PIL import Image, ImageDraw

BLUE = (30, 58, 138)      # 1E3A8A, the banner icon square
WHITE = (255, 255, 255)
S = 4                     # supersampling factor

# glyph box inside a 108 viewport, matching drawable/ic_launcher_foreground.xml
BUBBLE = (33, 37, 75, 65)      # left, top, right, bottom
TAIL = [(44, 63), (44, 73.5), (56, 63)]
SHAFT = (42, 49, 60, 53)       # left, top, right, bottom
HEAD = [(60, 45), (60, 57), (68, 51)]


def draw_glyph(d, ox, oy, scale):
    """Bubble, tail and arrow, in viewport units scaled into the target canvas."""
    def px(x, y):
        return ((ox + x * scale) * S, (oy + y * scale) * S)

    box = [px(BUBBLE[0], BUBBLE[1])[0], px(BUBBLE[0], BUBBLE[1])[1],
           px(BUBBLE[2], BUBBLE[3])[0], px(BUBBLE[2], BUBBLE[3])[1]]
    radius = 7 * scale * S
    d.rounded_rectangle(box, radius=radius, fill=WHITE)
    d.polygon([px(*p) for p in TAIL], fill=WHITE)
    d.rectangle([px(SHAFT[0], SHAFT[1])[0], px(SHAFT[0], SHAFT[1])[1],
                 px(SHAFT[2], SHAFT[3])[0], px(SHAFT[2], SHAFT[3])[1]], fill=BLUE)
    d.polygon([px(*p) for p in HEAD], fill=BLUE)


def icon(size, shape):
    """shape: 'squircle' for the legacy square icon, 'circle' for ic_launcher_round."""
    big = size * S
    img = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    if shape == "circle":
        d.ellipse([0, 0, big - 1, big - 1], fill=BLUE)
    else:
        d.rounded_rectangle([0, 0, big - 1, big - 1], radius=round(big * 0.235), fill=BLUE)

    # the glyph is drawn in a 108-unit viewport that fills the icon, then scaled so the
    # mark keeps the banner's proportions: bubble 42/108 of the width, inside the safe zone
    unit = big / 108.0
    draw_glyph(d, 0, 0, unit)
    return img.resize((size, size), Image.LANCZOS)


DENSITIES = [("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)]

for name, size in DENSITIES:
    icon(size, "squircle").save(f"app/src/main/res/mipmap-{name}/ic_launcher.png")
    icon(size, "circle").save(f"app/src/main/res/mipmap-{name}/ic_launcher_round.png")
    print(f"mipmap-{name}: {size}px square + round")

icon(512, "squircle").save("docs/play-icon-512.png")
print("docs/play-icon-512.png: 512px")

# a check the launchers cannot crop the mark: every glyph point inside the 33 dp safe circle
import math
pts = [(BUBBLE[0], BUBBLE[1]), (BUBBLE[2], BUBBLE[1]),
       (BUBBLE[0], BUBBLE[3]), (BUBBLE[2], BUBBLE[3])] + TAIL + HEAD
worst = max(math.hypot(x - 54, y - 54) for x, y in pts)
assert worst <= 33, f"glyph reaches {worst:.1f} dp from the centre, safe zone is 33"
print(f"safe zone: furthest glyph point is {worst:.1f} dp from the centre (limit 33)")
