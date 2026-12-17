"""Generate adaptive launcher icons for every Yunxi TV colour theme."""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res"
DR = RES / "drawable"
MP = RES / "mipmap-anydpi-v26"

THEMES = [
    ("default", "38E0C4", "06211F"), ("red", "FF5F6D", "2B080D"),
    ("orange", "FF9D45", "2C1500"), ("yellow", "F4D548", "2B2400"),
    ("green", "69DB6F", "04240B"), ("cyan", "28D8F5", "032430"),
    ("blue", "5DA2FF", "041731"), ("purple", "BE8CFF", "190829"),
    ("black", "D7DBE2", "0A0C10"), ("white", "F3F6FA", "12161C"),
    ("gray", "9FACB9", "10161D"), ("brown", "C58B5C", "211006"),
    ("pink", "FF83BB", "2F0618"),
]


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def blend(fg, bg, a):
    f, b = rgb(fg), rgb(bg)
    return "".join(f"{round(f[i] * a + b[i] * (1 - a)):02X}" for i in range(3))


def vector(w, h, body):
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        f'<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        f'    android:width="{w}dp" android:height="{h}dp"\n'
        f'    android:viewportWidth="108" android:viewportHeight="108">\n{body}\n</vector>\n'
    )


def adaptive(name, bg, fg):
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        f'    <background android:drawable="@drawable/{bg}" />\n'
        f'    <foreground android:drawable="@drawable/{fg}" />\n'
        '</adaptive-icon>\n'
    )


def theme_icon(tid, accent, on):
    start = "0A2633" if tid == "default" else blend(accent, "0A2633", 0.30)
    end = "071019" if tid == "default" else blend(accent, "071019", 0.10)
    bg = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">\n'
        f'    <gradient android:angle="315" android:startColor="#{start}" android:endColor="#{end}" />\n'
        '</shape>\n'
    )
    (DR / f"ic_launcher_bg_{tid}.xml").write_text(bg, encoding="utf-8")
    body_color = "122D3A" if tid == "default" else blend(accent, "122D3A", 0.16)
    arc = "58B8FF" if tid == "default" else blend(accent, "FFFFFF", 0.45)
    paths = (
        f'    <path android:fillColor="#{body_color}" android:pathData="M28,32 L80,32 A12,12 0,0 1,92 44 L92,68 A12,12 0,0 1,80 80 L28,80 A12,12 0,0 1,16 68 L16,44 A12,12 0,0 1,28 32 Z" />\n'
        f'    <path android:fillColor="#FF{accent}" android:pathData="M30,36 L78,36 A9,9 0,0 1,87 45 L87,67 A9,9 0,0 1,78 76 L30,76 A9,9 0,0 1,21 67 L21,45 A9,9 0,0 1,30 36 Z" />\n'
        f'    <path android:fillColor="#FF{on}" android:pathData="M47,45 L66,56 L47,67 Z" />\n'
        f'    <path android:fillColor="#FF{arc}" android:strokeColor="#FF{arc}" android:strokeLineCap="round" android:strokeWidth="3" android:pathData="M41,23 Q54,14 67,23" />\n'
    )
    (DR / f"ic_launcher_fg_{tid}.xml").write_text(vector(108, 108, paths), encoding="utf-8")
    (MP / f"ic_launcher_{tid}.xml").write_text(
        adaptive(f"ic_launcher_{tid}", f"ic_launcher_bg_{tid}", f"ic_launcher_fg_{tid}"),
        encoding="utf-8",
    )


def mc_icon():
    # Pixel-grid green background (12×12 cells of 9px) with subtle block variation.
    cells = []
    for r in range(12):
        for c in range(12):
            v = (r * 7 + c * 3 + r * c) % 5
            if v in (0, 1):
                col = "#FF397831" if (r + c) % 2 == 0 else "#FF2E6326"
            elif v == 2:
                col = "#FF428536"
            else:
                col = "#FF316D29" if (r + c) % 2 else "#FF265420"
            cells.append(f"M{c * 9},{r * 9} h9 v9 h-9 Z")
    bg_paths = (
        f'    <path android:fillColor="#FF265420" android:pathData="M0,0 h108 v108 h-108 Z" />\n'
        f'    <path android:fillColor="#FF397831" android:pathData="{" ".join(cells[:72])}" />\n'
        f'    <path android:fillColor="#FF2E6326" android:pathData="{" ".join(cells[72:])}" />\n'
    )
    (DR / "ic_launcher_bg_mc.xml").write_text(vector(108, 108, bg_paths), encoding="utf-8")
    # Coloured pixel Creeper face foreground with a blocky dark-green drop shadow.
    face = (
        '    <path android:fillColor="#FF163B17" android:pathData="M36,27 H78 V34 H85 V76 H78 V83 H36 V76 H29 V34 H36 Z" />\n'
        '    <path android:fillColor="#FF6AD84E" android:pathData="M33,24 H75 V31 H82 V73 H75 V80 H33 V73 H26 V31 H33 Z" />\n'
        '    <path android:fillColor="#FF7DEB62" android:pathData="M33,38 H40 V45 H33 Z M68,45 H75 V52 H68 Z M47,66 H54 V73 H47 Z" />\n'
        '    <path android:fillColor="#FF4EB73C" android:pathData="M68,59 H75 V66 H68 Z M33,66 H40 V73 H33 Z M75,31 H82 V38 H75 Z" />\n'
        '    <path android:fillColor="#FF071505" android:pathData="M33,38 H47 V52 H33 Z M61,38 H75 V52 H61 Z M47,52 H61 V59 H47 Z M40,59 H68 V66 H40 Z M40,66 H47 V80 H40 Z M61,66 H68 V80 H61 Z" />\n'
    )
    (DR / "ic_launcher_fg_mc.xml").write_text(vector(108, 108, face), encoding="utf-8")
    (MP / "ic_launcher_mc.xml").write_text(
        adaptive("ic_launcher_mc", "ic_launcher_bg_mc", "ic_launcher_fg_mc"), encoding="utf-8"
    )


def main():
    MP.mkdir(parents=True, exist_ok=True)
    for tid, accent, on in THEMES:
        theme_icon(tid, accent, on)
    mc_icon()
    print("generated", len(THEMES) + 1, "adaptive launcher icons")


if __name__ == "__main__":
    main()
