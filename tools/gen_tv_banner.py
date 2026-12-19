"""Generate the 320x180dp Android TV launcher banner (640x360 xhdpi)."""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont


ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "app/src/main/res/drawable-nodpi/tv_banner.png"
W, H = 640, 360


def lerp(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def font(name, size):
    return ImageFont.truetype(f"C:/Windows/Fonts/{name}", size)


def main():
    img = Image.new("RGB", (W, H), "#07141B")
    px = img.load()
    top_left = (5, 16, 23)
    top_right = (9, 43, 52)
    bottom = (3, 11, 17)
    for y in range(H):
        for x in range(W):
            a = lerp(top_left, top_right, x / (W - 1))
            col = lerp(a, bottom, y / (H - 1) * 0.75)
            # soft mint glow behind the logo
            gx, gy = (148 - x) / 260, (168 - y) / 200
            glow = max(0.0, 1 - (gx * gx + gy * gy)) * 0.11
            px[x, y] = tuple(min(255, round(c + (60 - c) * glow)) for c in col)

    draw = ImageDraw.Draw(img, "RGBA")
    # subtle dotted texture / horizon line
    for x in range(28, W, 28):
        for y in range(26, H, 28):
            draw.ellipse((x, y, x + 1, y + 1), fill=(107, 231, 217, 38))
    draw.line((36, 302, 604, 302), fill=(68, 230, 208, 65), width=1)

    # TV logo with glow
    glow_layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow_layer)
    gd.rounded_rectangle((51, 99, 232, 242), radius=26, outline=(51, 230, 207, 150), width=10)
    glow_layer = glow_layer.filter(ImageFilter.GaussianBlur(10))
    img.paste(glow_layer, (0, 0), glow_layer)

    draw.rounded_rectangle((51, 99, 232, 242), radius=26, fill=(8, 31, 37, 235), outline=(83, 238, 218, 255), width=7)
    draw.rounded_rectangle((67, 115, 216, 211), radius=12, fill=(6, 19, 25, 255))
    # play triangle
    draw.polygon([(126, 133), (126, 193), (171, 163)], fill=(84, 242, 218, 255))
    # stand
    draw.line((118, 243, 108, 266), fill=(83, 238, 218, 255), width=7)
    draw.line((165, 243, 175, 266), fill=(83, 238, 218, 255), width=7)
    draw.rounded_rectangle((88, 258, 195, 269), radius=5, fill=(83, 238, 218, 255))
    # signal arcs
    draw.arc((170, 95, 232, 156), start=-55, end=20, fill=(255, 193, 92, 235), width=4)
    draw.arc((185, 80, 248, 145), start=-55, end=20, fill=(255, 193, 92, 160), width=4)

    title_font = font("msyhbd.ttc", 74)
    title = "云汐电视"
    draw.text((270, 95), title, font=title_font, fill=(244, 250, 250, 255))
    # small accent underline
    draw.rounded_rectangle((274, 185, 337, 190), radius=2, fill=(82, 238, 218, 255))

    latin_font = font("segoeuib.ttf", 29)
    draw.text((273, 200), "Y U N X I   T V", font=latin_font, fill=(107, 231, 217, 255))
    tag_font = font("segoeuib.ttf", 16)
    draw.text((274, 246), "L I V E   ·   W E B   ·   L O C A L", font=tag_font, fill=(175, 201, 206, 225))

    # Decorative stripes at lower right
    for i, alpha in enumerate([35, 70, 120]):
        draw.rounded_rectangle((519 + i * 22, 322, 533 + i * 22, 344), radius=3, fill=(83, 238, 218, alpha))

    OUT.parent.mkdir(parents=True, exist_ok=True)
    img.save(OUT, optimize=True)
    print(f"wrote {OUT} ({W}x{H}, {OUT.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
