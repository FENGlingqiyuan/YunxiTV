"""Build the README / delivery preview sheet from real app screenshots."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
SHOTS = ROOT / "docs" / "screenshots"
TILES = [
    ("01-onboarding.png", "首次使用引导 · 频道名称示例"),
    ("10-settings.png", "设置 · 语言与主题"),
    ("18-author-footer.png", "设置页底部 · 作者 / B站 / QQ群 / Discord"),
    ("16-mc-theme.png", "Minecraft 苦力怕风格"),
]

BG = (6, 16, 24)
CARD = (12, 30, 42)
TEXT = (239, 247, 250)
ACCENT = (56, 224, 196)


def font(size: int):
    for name in ("msyhbd.ttc", "msyh.ttc", "simhei.ttf"):
        for folder in (Path("C:/Windows/Fonts"), Path("/usr/share/fonts/truetype")):
            path = folder / name
            if path.exists():
                return ImageFont.truetype(str(path), size)
    return ImageFont.load_default()


def main():
    tile_w, tile_h = 800, 450
    gap, pad, label_h = 16, 22, 34
    w = pad * 2 + tile_w * 2 + gap
    h = pad * 2 + (tile_h + label_h) * 2 + gap
    sheet = Image.new("RGB", (w, h), BG)
    draw = ImageDraw.Draw(sheet)
    title_font = font(19)
    for i, (name, label) in enumerate(TILES):
        row, col = divmod(i, 2)
        x = pad + col * (tile_w + gap)
        y = pad + row * (tile_h + label_h + gap)
        draw.rounded_rectangle((x - 2, y - 2, x + tile_w + 1, y + tile_h + label_h), 15, fill=CARD)
        im = Image.open(SHOTS / name).convert("RGB").resize((tile_w, tile_h), Image.Resampling.LANCZOS)
        mask = Image.new("L", (tile_w, tile_h), 0)
        md = ImageDraw.Draw(mask)
        md.rounded_rectangle((0, 0, tile_w - 1, tile_h - 1), 12, fill=255)
        sheet.paste(im, (x, y), mask)
        # Small accent tick + caption
        draw.rounded_rectangle((x + 4, y + tile_h + 13, x + 8, y + tile_h + 27), 2, fill=ACCENT)
        draw.text((x + 16, y + tile_h + 8), label, font=title_font, fill=TEXT)
    out = ROOT / "docs" / "preview.png"
    sheet.save(out, optimize=True)
    print(out, sheet.size)


if __name__ == "__main__":
    main()
