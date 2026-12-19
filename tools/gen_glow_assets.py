"""Generate soft PNG glow backgrounds that are safe on Android 8/9.

Android 9 (API 28) crashes when a <gradient> mixes a theme attribute color
with a literal/resource color (the error misleadingly says gradientRadius is
missing). These decorative glows used ?attr/yxAccentGlow + #00000000, so ship
pre-rasterised RGBA bitmaps instead of runtime shape gradients.
"""
from pathlib import Path
from PIL import Image


ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "app/src/main/res/drawable-nodpi"
SIZE = 256
MAX_ALPHA = 58  # same 0x3A alpha as yxAccentGlow


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for name, rgb in (("bg_glow_teal", (56, 224, 196)), ("bg_glow_blue", (88, 184, 255))):
        img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
        px = img.load()
        for y in range(SIZE):
            dy = (y + 0.5) / SIZE * 2 - 1
            for x in range(SIZE):
                dx = (x + 0.5) / SIZE * 2 - 1
                r = (dx * dx + dy * dy) ** 0.5
                if r < 1:
                    alpha = round(MAX_ALPHA * (1 - r) ** 1.7)
                    if alpha > 0:
                        px[x, y] = (rgb[0], rgb[1], rgb[2], alpha)
        out = OUT / (name + ".png")
        img.save(out, optimize=True)
        print(out, out.stat().st_size)


if __name__ == "__main__":
    main()
