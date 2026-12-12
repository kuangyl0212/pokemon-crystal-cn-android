"""Generate neutral placeholder launcher icons (no official artwork).

Draws a dark rounded card with a simple crystal glyph, so the repository can
build without shipping copyrighted cover art. Run from the repo root:

    python tools/make_placeholder_icons.py
"""

import os
from PIL import Image, ImageDraw

DENSITIES = {
    "mdpi": 1.0,
    "hdpi": 1.5,
    "xhdpi": 2.0,
    "xxhdpi": 3.0,
    "xxxhdpi": 4.0,
}

BG_TOP = (16, 26, 43, 255)
BG_BOTTOM = (27, 43, 68, 255)
CRYSTAL = (150, 214, 255, 255)
CRYSTAL_DARK = (86, 150, 210, 255)
EDGE = (236, 248, 255, 230)

SS = 4  # supersampling factor


def gradient(size):
    img = Image.new("RGBA", (size, size))
    d = ImageDraw.Draw(img)
    for y in range(size):
        t = y / max(1, size - 1)
        c = tuple(int(BG_TOP[i] * (1 - t) + BG_BOTTOM[i] * t) for i in range(4))
        d.line([(0, y), (size, y)], fill=c)
    return img


def crystal_polygon(size):
    # Normalized diamond with a bottom point, centered.
    w = size * 0.42
    h = size * 0.52
    cx, cy = size / 2, size / 2
    top = (cx, cy - h / 2)
    left = (cx - w / 2, cy - h * 0.12)
    right = (cx + w / 2, cy - h * 0.12)
    bottom = (cx, cy + h / 2)
    return [top, right, bottom, left]


def draw_crystal(img, size, with_card):
    d = ImageDraw.Draw(img)
    poly = crystal_polygon(size)
    d.polygon(poly, fill=CRYSTAL)
    # Facet: darker right half.
    cx, cy = size / 2, size / 2
    d.polygon([poly[0], poly[1], poly[2], (cx, cy)], fill=CRYSTAL_DARK)
    d.line(poly + [poly[0]], fill=EDGE, width=max(2, size // 90), joint="curve")
    d.line([poly[0], poly[2]], fill=EDGE, width=max(1, size // 140))
    return img


def rounded_mask(size, radius_ratio=0.22):
    m = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(m)
    d.rounded_rectangle([0, 0, size - 1, size - 1], radius=int(size * radius_ratio), fill=255)
    return m


def circle_mask(size):
    m = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(m)
    d.ellipse([0, 0, size - 1, size - 1], fill=255)
    return m


def make_legacy(dp, round_icon=False):
    size = int(round(48 * dp))
    big = size * SS
    img = gradient(big)
    draw_crystal(img, big, True)
    mask = circle_mask(big) if round_icon else rounded_mask(big)
    img.putalpha(mask)
    return img.resize((size, size), Image.LANCZOS)


def make_layer(dp, foreground):
    size = int(round(108 * dp))
    big = size * SS
    if foreground:
        img = Image.new("RGBA", (big, big), (0, 0, 0, 0))
        # Adaptive foreground safe zone: draw crystal at 62% of canvas.
        inner = Image.new("RGBA", (big, big), (0, 0, 0, 0))
        draw_crystal(inner, big, False)
        # Shrink to safe zone.
        small = inner.resize((int(big * 0.62), int(big * 0.62)), Image.LANCZOS)
        off = (big - small.width) // 2
        img.alpha_composite(small, (off, off))
    else:
        img = gradient(big)
    return img.resize((size, size), Image.LANCZOS)


def main():
    res = os.path.join("android", "app", "src", "main", "res")
    for name, dp in DENSITIES.items():
        out = os.path.join(res, "mipmap-" + name)
        os.makedirs(out, exist_ok=True)
        make_legacy(dp).save(os.path.join(out, "ic_launcher.png"))
        make_legacy(dp, True).save(os.path.join(out, "ic_launcher_round.png"))
        make_layer(dp, False).save(os.path.join(out, "ic_launcher_background.png"))
        make_layer(dp, True).save(os.path.join(out, "ic_launcher_foreground.png"))
        print("wrote", out)


if __name__ == "__main__":
    main()
