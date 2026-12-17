"""Generate the runtime ThemeOverlay styles for all Yunxi TV colour themes."""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "app" / "src" / "main" / "res" / "values" / "yx_theme_overlays.xml"

RGB = lambda h: tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))
PAD = lambda t: "".join(f"{max(0, min(255, round(v))):02X}" for v in t)


def blend(fg, bg, a):
    return PAD(tuple(fg[i] * a + bg[i] * (1 - a) for i in range(3)))


def alpha(prefix, rgb):
    return prefix + rgb


def color_theme(tid, accent_hex, on_hex, mc=False, black=False):
    a = RGB(accent_hex)
    if tid == "default":
        return {
            "accent": "38E0C4", "on": "06211F", "container": "193F41", "glow": "3A38E0C4",
            "outline": "2D4C5E", "divider": "1D3748", "buttonBg": "102837", "buttonSoft": "193645",
            "panelStart": "0E2432", "panelEnd": "081721", "card": "0E202D", "cardSoft": "112A39",
            "inputBg": "091822", "hudBg": "EB10232F", "edgeBg": "C20B1B27", "speedMenuBg": "F20B1B27",
            "dialogBg": "0C1E2B", "chipBg": "0F2634", "onboardingStart": "0A222D",
            "onboardingCenter": "07131C", "onboardingEnd": "03090E", "rootBg": "050C13",
        }
    if mc:
        return {
            "accent": "6BD64A", "on": "071505", "container": "1C4A1B", "glow": "556BD64A",
            "outline": "4E7D3E", "divider": "2D5227", "buttonBg": "1A3818", "buttonSoft": "2A5324",
            "panelStart": "1A3518", "panelEnd": "0D2110", "card": "1C3419", "cardSoft": "264522",
            "inputBg": "0E1D0D", "hudBg": "EB142711", "edgeBg": "E6122411", "speedMenuBg": "F20D2010",
            "dialogBg": "102512", "chipBg": "1C3819", "onboardingStart": "233F1D",
            "onboardingCenter": "10240F", "onboardingEnd": "061006", "rootBg": "071107",
            "cornerButton": "0dp", "cornerCard": "0dp", "cornerPanel": "0dp", "cornerSmall": "0dp",
            "cornerPill": "0dp", "cornerDialog": "0dp", "cornerInput": "0dp", "cornerBadge": "0dp",
            "cornerHud": "0dp", "onboardingBg": "@drawable/bg_onboarding_mc",
            "panelLeftBg": "@drawable/bg_panel_left_mc", "panelRightBg": "@drawable/bg_panel_right_mc",
        }
    if black:
        return {
            "accent": "D7DBE2", "on": "0A0C10", "container": "2A3038", "glow": "3AD7DBE2",
            "outline": "4A535E", "divider": "292F36", "buttonBg": "13171C", "buttonSoft": "1F252C",
            "panelStart": "12151A", "panelEnd": "080A0D", "card": "111418", "cardSoft": "1A1F25",
            "inputBg": "0B0E11", "hudBg": "EB101318", "edgeBg": "C20B0E12", "speedMenuBg": "F20D1115",
            "dialogBg": "101318", "chipBg": "13181D", "onboardingStart": "1B2026",
            "onboardingCenter": "0F1216", "onboardingEnd": "040506", "rootBg": "030405",
        }
    d = {
        "panelStart": "0E2432", "panelEnd": "081721", "card": "0E202D", "cardSoft": "112A39",
        "buttonBg": "102837", "buttonSoft": "193645", "chipBg": "0F2634", "inputBg": "091822",
        "hudBg": "10232F", "edgeBg": "0B1B27", "speedMenuBg": "0B1B27", "dialogBg": "0C1E2B",
        "onboardingStart": "0A222D", "onboardingCenter": "07131C", "onboardingEnd": "03090E",
        "rootBg": "050C13", "containerBg": "0E202D", "outlineBg": "2A4557", "dividerBg": "1D3748",
    }
    b = lambda key, w: blend(a, RGB(d[key]), w)
    return {
        "accent": accent_hex, "on": on_hex, "container": b("containerBg", 0.20),
        "glow": alpha("3A", accent_hex), "outline": blend(a, RGB(d["outlineBg"]), 0.30),
        "divider": blend(a, RGB(d["dividerBg"]), 0.16), "buttonBg": b("buttonBg", 0.10),
        "buttonSoft": b("buttonSoft", 0.22), "panelStart": b("panelStart", 0.05),
        "panelEnd": b("panelEnd", 0.03), "card": b("card", 0.04), "cardSoft": b("cardSoft", 0.07),
        "inputBg": b("inputBg", 0.04), "hudBg": alpha("EB", b("hudBg", 0.10)),
        "edgeBg": alpha("C2", b("edgeBg", 0.08)), "speedMenuBg": alpha("F2", b("speedMenuBg", 0.12)),
        "dialogBg": b("dialogBg", 0.06), "chipBg": b("chipBg", 0.08),
        "onboardingStart": b("onboardingStart", 0.14), "onboardingCenter": b("onboardingCenter", 0.07),
        "onboardingEnd": b("onboardingEnd", 0.03), "rootBg": b("rootBg", 0.03),
    }


THEMES = [
    ("default", "Default", "38E0C4", "06211F", False, False),
    ("red", "Red", "FF5F6D", "2B080D", False, False),
    ("orange", "Orange", "FF9D45", "2C1500", False, False),
    ("yellow", "Yellow", "F4D548", "2B2400", False, False),
    ("green", "Green", "69DB6F", "04240B", False, False),
    ("cyan", "Cyan", "28D8F5", "032430", False, False),
    ("blue", "Blue", "5DA2FF", "041731", False, False),
    ("purple", "Purple", "BE8CFF", "190829", False, False),
    ("black", "Black", "D7DBE2", "0A0C10", False, True),
    ("white", "White", "F3F6FA", "12161C", False, False),
    ("gray", "Gray", "9FACB9", "10161D", False, False),
    ("brown", "Brown", "C58B5C", "211006", False, False),
    ("pink", "Pink", "FF83BB", "2F0618", False, False),
    ("mc", "Mc", "6BD64A", "071505", True, False),
]

DEFAULT_CORNERS = {
    "cornerButton": "13dp", "cornerCard": "20dp", "cornerPanel": "28dp", "cornerSmall": "12dp",
    "cornerPill": "20dp", "cornerDialog": "24dp", "cornerInput": "12dp", "cornerBadge": "10dp",
    "cornerHud": "16dp",
}


def emit_style(tid, suffix, accent, on, mc, black):
    c = color_theme(tid, accent, on, mc=mc, black=black)
    corners = {k: c.get(k, DEFAULT_CORNERS[k]) for k in DEFAULT_CORNERS}
    lines = [f'    <style name="ThemeOverlay.Yunxi.Color{suffix}" parent="">']
    vals = [
        ("colorPrimary", "#FF" + c["accent"]), ("colorOnPrimary", "#FF" + c["on"]),
        ("colorSecondary", "#FF" + c["accent"]), ("colorAccent", "#FF" + c["accent"]),
        ("colorControlActivated", "#FF" + c["accent"]),
        ("colorControlHighlight", "#33" + c["accent"]),
        ("yxAccent", "#FF" + c["accent"]), ("yxOnAccent", "#FF" + c["on"]),
        ("yxAccentContainer", "#FF" + c["container"]), ("yxAccentGlow", "#" + c["glow"]),
        ("yxOutline", "#FF" + c["outline"]), ("yxDivider", "#FF" + c["divider"]),
        ("yxButtonBg", "#FF" + c["buttonBg"]), ("yxButtonSoft", "#FF" + c["buttonSoft"]),
        ("yxPanelStart", "#FF" + c["panelStart"]), ("yxPanelEnd", "#FF" + c["panelEnd"]),
        ("yxCard", "#FF" + c["card"]), ("yxCardSoft", "#FF" + c["cardSoft"]),
        ("yxInputBg", "#FF" + c["inputBg"]), ("yxHudBg", "#" + c["hudBg"]),
        ("yxEdgeBg", "#" + c["edgeBg"]), ("yxSpeedMenuBg", "#" + c["speedMenuBg"]),
        ("yxDialogBg", "#FF" + c["dialogBg"]), ("yxChipBg", "#FF" + c["chipBg"]),
        ("yxOnboardingStart", "#FF" + c["onboardingStart"]),
        ("yxOnboardingCenter", "#FF" + c["onboardingCenter"]),
        ("yxOnboardingEnd", "#FF" + c["onboardingEnd"]), ("yxRootBg", "#FF" + c["rootBg"]),
        ("yxOnboardingBackground", c.get("onboardingBg", "@drawable/bg_onboarding")),
        ("yxPanelLeftBackground", c.get("panelLeftBg", "@drawable/bg_panel_left")),
        ("yxPanelRightBackground", c.get("panelRightBg", "@drawable/bg_panel_right")),
    ]
    for k, v in vals:
        lines.append(f'        <item name="{k}">{v}</item>')
    for k, dim in corners.items():
        attr = "yx" + k[0].upper() + k[1:]
        lines.append(f'        <item name="{attr}">{dim}</item>')
    lines.append("    </style>")
    return "\n".join(lines)


def main():
    styles = [emit_style(*t) for t in THEMES]
    text = '<?xml version="1.0" encoding="utf-8"?>\n<!-- Generated by tools/gen_theme_resources.py -->\n<resources>\n' + "\n\n".join(styles) + "\n</resources>\n"
    OUT.write_text(text, encoding="utf-8")
    print(OUT, len(text))


if __name__ == "__main__":
    main()
