# -*- coding: utf-8 -*-
"""
Glass Dock material preview renderer.

Renders the ColorOS (Aquamorphic) style frosted-glass dock so the material can be
approved before the Android implementation is written.

Run: python render_preview.py
"""
import math
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont, ImageChops

SS = 2                      # supersampling factor
W, H = 1080, 2400           # logical resolution
FONT = r"C:\Windows\Fonts\msyh.ttc"
FONT_BOLD = r"C:\Windows\Fonts\msyhbd.ttc"

# ------------------------------------------------------------------ tokens
TOKENS = {
    "dark": {
        "tint_top": (255, 255, 255, 0.20),
        "tint_bottom": (255, 255, 255, 0.07),
        "stroke": (255, 255, 255, 0.16),
        "highlight": (255, 255, 255, 0.45),
        "shadow": (0, 0, 0, 0.45),
        "icon_ring": (255, 255, 255, 0.14),
        "blur": 60,
    },
    "light": {
        "tint_top": (255, 255, 255, 0.62),
        "tint_bottom": (255, 255, 255, 0.38),
        "stroke": (255, 255, 255, 0.60),
        "highlight": (255, 255, 255, 0.95),
        "shadow": (54, 62, 80, 0.26),
        "icon_ring": (255, 255, 255, 0.85),
        "blur": 56,
    },
}

# geometry: design canvas is 360dp wide scaled 3x -> 1080px
DOCK_W = 984          # 360dp - 2*16dp 边距 = 328dp
DOCK_H = 216          # 72dp
DOCK_R = 66           # 22dp
DOCK_BOTTOM = 72      # 24dp
ICON = 156            # 52dp


def font(size, bold=False):
    try:
        return ImageFont.truetype(FONT_BOLD if bold else FONT, size)
    except Exception:
        return ImageFont.load_default()


# ------------------------------------------------------------------ wallpaper
def make_wallpaper(w, h, dark=True):
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    nx, ny = xx / w, yy / h

    if dark:
        base = np.array([10, 14, 24], np.float32)
        blobs = [
            (0.18, 0.20, 0.62, (36, 96, 220)),
            (0.86, 0.08, 0.55, (120, 70, 230)),
            (0.10, 0.62, 0.70, (18, 150, 190)),
            (0.92, 0.55, 0.52, (210, 80, 140)),
            (0.45, 0.92, 0.75, (30, 120, 160)),
        ]
        strength = 0.75
    else:
        base = np.array([238, 243, 250], np.float32)
        blobs = [
            (0.16, 0.16, 0.60, (120, 180, 255)),
            (0.88, 0.10, 0.55, (190, 160, 255)),
            (0.08, 0.60, 0.65, (140, 225, 235)),
            (0.90, 0.58, 0.55, (255, 180, 205)),
            (0.42, 0.90, 0.78, (170, 210, 255)),
        ]
        strength = 0.55

    img = np.zeros((h, w, 3), np.float32)
    img[:] = base
    for cx, cy, rad, col in blobs:
        d = np.sqrt((nx - cx) ** 2 + ((ny - cy) * h / w) ** 2)
        t = np.clip(1.0 - d / rad, 0.0, 1.0) ** 1.8
        t = (t * strength)[..., None]
        img = img * (1 - t) + np.array(col, np.float32) * t

    vign = (1.0 - 0.35 * np.clip((ny - 0.55) / 0.6, 0, 1))[..., None]
    img = img * vign
    img = np.clip(img, 0, 255).astype(np.uint8)
    pil = Image.fromarray(img).filter(ImageFilter.GaussianBlur(w * 0.04))

    arr = np.asarray(pil).astype(np.float32)
    arr = np.clip(arr + np.random.normal(0, 2.0, arr.shape), 0, 255).astype(np.uint8)
    return Image.fromarray(arr)


# ------------------------------------------------------------------ shapes
def rounded_mask(size, radius, ss=3):
    w, h = int(size[0] * ss), int(size[1] * ss)
    m = Image.new("L", (w, h), 0)
    ImageDraw.Draw(m).rounded_rectangle(
        [0, 0, w - 1, h - 1], radius=max(1, int(radius * ss)), fill=255)
    return m.resize((int(size[0]), int(size[1])), Image.LANCZOS)


def squircle_mask(size, ss=4, n=5.0):
    s = size * ss
    yy, xx = np.mgrid[0:s, 0:s].astype(np.float32)
    c = (s - 1) / 2.0
    u = np.abs((xx - c) / c)
    v = np.abs((yy - c) / c)
    m = ((u ** n + v ** n) <= 1.0).astype(np.uint8) * 255
    return Image.fromarray(m).resize((size, size), Image.LANCZOS)


def vgradient(size, top, bottom):
    w, h = size
    t = np.linspace(0, 1, h, dtype=np.float32)[:, None, None]
    rgb = np.array(top[:3], np.float32) * (1 - t) + np.array(bottom[:3], np.float32) * t
    rgb = np.repeat(rgb, w, axis=1)
    rgba = np.concatenate(
        [np.clip(rgb, 0, 255), np.full((h, w, 1), 255, np.float32)], axis=2)
    return Image.fromarray(rgba.astype(np.uint8))


# ------------------------------------------------------------------ icons
def make_icon(size, c1, c2, glyph_fn, ring):
    s = size
    icon = vgradient((s, s), c1, c2)

    glow = Image.new("L", (s, s), 0)
    ImageDraw.Draw(glow).ellipse([-s * .35, -s * .55, s * .75, s * .45], fill=255)
    glow = glow.filter(ImageFilter.GaussianBlur(s * .10)).point(lambda v: int(v * .30))
    icon = Image.composite(Image.new("RGBA", (s, s), (255, 255, 255, 255)), icon, glow)

    glyph = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    glyph_fn(ImageDraw.Draw(glyph), s)
    icon.alpha_composite(glyph)

    mask = squircle_mask(s)
    out = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    out.paste(icon, (0, 0), mask)

    edge = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    ImageDraw.Draw(edge).rounded_rectangle(
        [0, 0, s - 1, s - 1], radius=int(s * .27), outline=ring, width=max(2, s // 70))
    edge.putalpha(ImageChops.multiply(edge.split()[3], mask))
    out.alpha_composite(edge)
    return out


def glyph_music(d, s):
    u = s / 100.0
    d.ellipse([26 * u, 58 * u, 48 * u, 76 * u], fill=(255, 255, 255, 240))
    d.ellipse([58 * u, 48 * u, 80 * u, 66 * u], fill=(255, 255, 255, 240))
    d.rounded_rectangle([43 * u, 24 * u, 48 * u, 70 * u], radius=2 * u, fill=(255, 255, 255, 240))
    d.rounded_rectangle([75 * u, 16 * u, 80 * u, 60 * u], radius=2 * u, fill=(255, 255, 255, 240))
    d.polygon([(43 * u, 24 * u), (80 * u, 16 * u), (80 * u, 24 * u), (43 * u, 32 * u)],
              fill=(255, 255, 255, 240))


def glyph_camera(d, s):
    u = s / 100.0
    d.rounded_rectangle([18 * u, 30 * u, 82 * u, 76 * u], radius=12 * u, fill=(255, 255, 255, 235))
    d.rounded_rectangle([36 * u, 20 * u, 64 * u, 34 * u], radius=6 * u, fill=(255, 255, 255, 235))
    d.ellipse([34 * u, 36 * u, 66 * u, 68 * u], fill=(88, 94, 108, 255))
    d.ellipse([41 * u, 43 * u, 59 * u, 61 * u], fill=(255, 255, 255, 235))
    d.ellipse([70 * u, 36 * u, 76 * u, 42 * u], fill=(255, 255, 255, 200))


def glyph_chat(d, s):
    u = s / 100.0
    d.rounded_rectangle([16 * u, 24 * u, 84 * u, 68 * u], radius=20 * u, fill=(255, 255, 255, 240))
    d.polygon([(34 * u, 62 * u), (48 * u, 62 * u), (32 * u, 80 * u)], fill=(255, 255, 255, 240))
    for i in range(3):
        cx = 36 + i * 14
        d.ellipse([cx * u, 42 * u, (cx + 7) * u, 49 * u], fill=(110, 110, 120, 255))


def glyph_gear(d, s):
    u = s / 100.0
    cx = cy = 50 * u
    for i in range(8):
        a = i * math.pi / 4
        x, y = cx + math.cos(a) * 22 * u, cy + math.sin(a) * 22 * u
        d.rounded_rectangle([x - 5 * u, y - 5 * u, x + 5 * u, y + 5 * u],
                            radius=3 * u, fill=(255, 255, 255, 240))
    d.ellipse([26 * u, 26 * u, 74 * u, 74 * u], fill=(255, 255, 255, 240))
    d.ellipse([41 * u, 41 * u, 59 * u, 59 * u], fill=(120, 126, 140, 255))


# ------------------------------------------------------------------ dock
def rgba(c):
    return (int(c[0]), int(c[1]), int(c[2]), int(round(c[3] * 255)))


def build_dock(screen, mode):
    tk = TOKENS[mode]
    s = SS
    x0 = (W - DOCK_W) // 2
    y0 = H - DOCK_BOTTOM - DOCK_H
    x1, y1 = x0 + DOCK_W, y0 + DOCK_H
    pw, ph = DOCK_W * s, DOCK_H * s

    # 1) drop shadow
    pad = 60
    sh = Image.new("RGBA", (W * s, H * s), (0, 0, 0, 0))
    ImageDraw.Draw(sh).rounded_rectangle(
        [(x0 - pad) * s, (y0 + 16) * s, (x1 + pad) * s, (y1 + 52) * s],
        radius=(DOCK_R + 18) * s, fill=rgba(tk["shadow"]))
    screen.alpha_composite(sh.filter(ImageFilter.GaussianBlur(30 * s)))

    # 2) backdrop blur: crop -> blur -> paste back through the dock shape
    bp = 40
    region = screen.crop(((x0 - bp) * s, (y0 - bp) * s, (x1 + bp) * s, (y1 + bp) * s))
    region = region.filter(ImageFilter.GaussianBlur(tk["blur"] * s * 0.5))
    panel_blur = region.crop((bp * s, bp * s, (bp + DOCK_W) * s, (bp + DOCK_H) * s))
    mask = rounded_mask((pw, ph), DOCK_R * s)
    screen.paste(panel_blur, (x0 * s, y0 * s), mask)

    # 3) glass tint (brighter at the top)
    tint = vgradient((pw, ph), tk["tint_top"], tk["tint_bottom"])
    a = np.linspace(tk["tint_top"][3], tk["tint_bottom"][3], ph, dtype=np.float32)[:, None]
    a = np.repeat(a, pw, axis=1)
    tm = Image.fromarray((a * 255).astype(np.uint8), "L")
    tm = ImageChops.multiply(tm, mask)
    screen.paste(tint, (x0 * s, y0 * s), tm)

    # 4) film grain
    g = np.clip(np.abs(np.random.normal(0, 3.2, (ph, pw))) * 2.0, 0, 22).astype(np.uint8)
    gimg = Image.new("RGBA", (pw, ph), (255, 255, 255, 255))
    gimg.putalpha(Image.fromarray(g, "L"))
    gimg.putalpha(ImageChops.multiply(gimg.split()[3], mask))
    screen.alpha_composite(gimg, (x0 * s, y0 * s))

    # 5) rim stroke + top highlight
    stroke = Image.new("RGBA", (W * s, H * s), (0, 0, 0, 0))
    ImageDraw.Draw(stroke).rounded_rectangle(
        [x0 * s, y0 * s, x1 * s - 1, y1 * s - 1], radius=DOCK_R * s,
        outline=rgba(tk["stroke"]), width=max(2, int(1.2 * s)))
    screen.alpha_composite(stroke)

    hl = Image.new("RGBA", (W * s, H * s), (0, 0, 0, 0))
    ImageDraw.Draw(hl).rounded_rectangle(
        [x0 * s, y0 * s, x1 * s - 1, y1 * s - 1], radius=DOCK_R * s,
        outline=rgba(tk["highlight"]), width=max(2, int(1.6 * s)))
    fade = Image.new("L", (W * s, H * s), 0)
    ImageDraw.Draw(fade).rectangle([0, 0, W * s, int((y0 + DOCK_H * 0.45) * s)], fill=255)
    fade = fade.filter(ImageFilter.GaussianBlur(22 * s))
    hl.putalpha(ImageChops.multiply(hl.split()[3], fade))
    screen.alpha_composite(hl)

    # 6) icons
    icons = [
        ((196, 88, 255), (86, 42, 200), glyph_music),
        ((60, 64, 76), (22, 24, 30), glyph_camera),
        ((96, 220, 140), (28, 168, 96), glyph_chat),
        ((178, 184, 198), (108, 116, 134), glyph_gear),
    ]
    gap = (DOCK_W - ICON * 4) // 5
    ring = rgba(tk["icon_ring"])
    for i, (c1, c2, gfn) in enumerate(icons):
        ic = make_icon(ICON * s, c1, c2, gfn, ring)
        ix = x0 + gap + i * (ICON + gap)
        iy = y0 + (DOCK_H - ICON) // 2
        screen.alpha_composite(ic, (ix * s, iy * s))


def build_phone(mode):
    wp = make_wallpaper(W * SS, H * SS, dark=(mode == "dark"))
    screen = wp.convert("RGBA")
    build_dock(screen, mode)
    return screen.resize((W, H), Image.LANCZOS)


def main():
    dark = build_phone("dark")
    light = build_phone("light")

    cw, ch = 1500, 1620
    canvas = Image.new("RGB", (cw, ch), (12, 13, 17))
    bg = Image.new("RGBA", (cw, ch), (0, 0, 0, 0))
    bd = ImageDraw.Draw(bg)
    bd.ellipse([-260, -300, 760, 620], fill=(60, 90, 220, 46))
    bd.ellipse([820, 980, 1760, 1900], fill=(150, 70, 200, 40))
    canvas.paste(bg.filter(ImageFilter.GaussianBlur(160)), (0, 0), bg)

    d = ImageDraw.Draw(canvas)
    d.text((cw // 2, 62), "ColorOS 风格玻璃 Dock · 材质预览", font=font(38, True),
           fill=(240, 242, 248), anchor="mm")
    d.text((cw // 2, 108), "Glass Dock Material — blur / tint / rim light / grain",
           font=font(19), fill=(140, 148, 165), anchor="mm")

    pw, ph = 470, 1044
    gapx = 110
    x_left = (cw - (pw * 2 + gapx)) // 2
    y_top = 175

    for i, (img, label) in enumerate([(dark, "深色玻璃  Dark"), (light, "浅色玻璃  Light")]):
        x = x_left + i * (pw + gapx)
        sh = Image.new("RGBA", (cw, ch), (0, 0, 0, 0))
        ImageDraw.Draw(sh).rounded_rectangle(
            [x - 8, y_top + 18, x + pw + 8, y_top + ph + 30], radius=52, fill=(0, 0, 0, 165))
        canvas.paste(sh, (0, 0), sh.filter(ImageFilter.GaussianBlur(26)))

        thumb = img.resize((pw, ph), Image.LANCZOS)
        canvas.paste(thumb, (x, y_top), rounded_mask((pw, ph), 46, ss=2))
        ImageDraw.Draw(canvas).rounded_rectangle(
            [x, y_top, x + pw - 1, y_top + ph - 1], radius=46,
            outline=(255, 255, 255, 30), width=2)
        d.text((x + pw // 2, y_top + ph + 64), label, font=font(24, True),
               fill=(206, 212, 226), anchor="mm")

    out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "dock_preview.png")
    canvas.save(out)
    print("saved", out, canvas.size)


if __name__ == "__main__":
    main()
