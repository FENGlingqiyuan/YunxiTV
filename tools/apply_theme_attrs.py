"""One-off refactor: replace fixed accent/navy colours with runtime theme attributes."""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res"

COLOR_MAP = {
    "#3A38E0C4": "?attr/yxAccentGlow", "#0038E0C4": "#00000000",
    "#3358B8FF": "?attr/yxAccentGlow", "#0058B8FF": "#00000000",
    "#B938E0C4": "?attr/yxAccent", "#6638E0C4": "?attr/yxAccentContainer",
    "#38E0C4": "?attr/yxAccent", "#06211F": "?attr/yxOnAccent",
    "#3338E0C4": "#33FFFFFF", "#4438E0C4": "#44FFFFFF",
    "#102837": "?attr/yxButtonBg", "#2D4C5E": "?attr/yxOutline",
    "#193645": "?attr/yxButtonSoft", "#0E202D": "?attr/yxCard",
    "#244253": "?attr/yxOutline", "#112A39": "?attr/yxCardSoft",
    "#0F2634": "?attr/yxChipBg", "#284656": "?attr/yxOutline",
    "#193F41": "?attr/yxAccentContainer", "#0C1E2B": "?attr/yxDialogBg",
    "#2B4759": "?attr/yxOutline", "#0E2432": "?attr/yxPanelStart",
    "#081721": "?attr/yxPanelEnd", "#294556": "?attr/yxOutline",
    "#0A222D": "?attr/yxOnboardingStart", "#07131C": "?attr/yxOnboardingCenter",
    "#03090E": "?attr/yxOnboardingEnd", "#EB10232F": "?attr/yxHudBg",
    "#354D5E": "?attr/yxOutline", "#C20B1B27": "?attr/yxEdgeBg",
    "#47657A": "?attr/yxOutline", "#F20B1B27": "?attr/yxSpeedMenuBg",
    "#365063": "?attr/yxOutline", "#081823": "?attr/yxInputBg",
    "#091822": "?attr/yxInputBg", "#2C4B5D": "?attr/yxOutline",
    "#0A1924": "?attr/yxChipBg", "#294657": "?attr/yxOutline",
    "#193E41": "?attr/yxAccentContainer", "#152D3C": "?attr/yxButtonSoft",
    "#183A3D": "?attr/yxAccentContainer", "#60798B": "?attr/yxOutline",
}

CORNER_ATTR = {
    "bg_btn_primary": "yxCornerButton", "bg_btn_outline": "yxCornerButton",
    "bg_btn_soft": "yxCornerButton", "bg_btn_danger": "yxCornerButton",
    "bg_btn_ghost": "yxCornerButton", "bg_card": "yxCornerCard",
    "bg_card_soft": "yxCornerHud", "bg_speed_menu": "yxCornerHud",
    "bg_hud": "yxCornerHud", "bg_edge_hint": "yxCornerPill",
    "bg_chip_normal": "yxCornerPill", "bg_chip_selected": "yxCornerPill",
    "bg_option_normal": "yxCornerButton", "bg_option_selected": "yxCornerButton",
    "bg_input": "yxCornerInput", "bg_icon_button": "yxCornerSmall",
    "bg_icon_button_transparent": "yxCornerSmall", "bg_round_accent": "yxCornerSmall",
    "bg_dialog": "yxCornerDialog", "bg_badge_live": "yxCornerBadge",
    "bg_badge_web": "yxCornerBadge", "bg_badge_local": "yxCornerBadge",
    "bg_panel_left": "yxCornerPanel", "bg_panel_right": "yxCornerPanel",
}


def main():
    changed = []
    files = list((RES / "drawable").glob("bg_*.xml")) + [
        RES / "drawable" / "seek_progress.xml", RES / "drawable" / "seek_thumb.xml",
    ]
    for p in files:
        if p.name.startswith("bg_color_dot") or p.name in ("bg_center_play.xml", "bg_controls_gradient.xml", "bg_controls_top.xml", "bg_dialog_error.xml", "bg_round_red.xml"):
            continue
        old = p.read_text(encoding="utf-8")
        new = old
        for k in sorted(COLOR_MAP, key=len, reverse=True):
            new = new.replace(k, COLOR_MAP[k])
        attr = CORNER_ATTR.get(p.stem)
        if attr:
            # Replace literal dp radii with the matching runtime corner attribute.
            import re
            new = re.sub(r'android:radius="\d+(?:\.\d+)?dp"', f'android:radius="?attr/{attr}"', new)
            new = re.sub(r'android:(topRightRadius|bottomRightRadius|topLeftRadius|bottomLeftRadius)="\d+(?:\.\d+)?dp"',
                         lambda m: f'android:{m.group(1)}="?attr/{attr}"', new)
        if new != old:
            p.write_text(new, encoding="utf-8")
            changed.append(p.name)

    bg_ref = {
        "view_onboarding.xml": ("@drawable/bg_onboarding", "?attr/yxOnboardingBackground"),
        "view_message_state.xml": ("@drawable/bg_onboarding", "?attr/yxOnboardingBackground"),
        "view_channel_panel.xml": ("@drawable/bg_panel_left", "?attr/yxPanelLeftBackground"),
        "view_settings_panel.xml": ("@drawable/bg_panel_right", "?attr/yxPanelRightBackground"),
    }
    for p in (RES / "layout").glob("*.xml"):
        old = p.read_text(encoding="utf-8")
        new = old.replace("@color/accent", "?attr/yxAccent").replace("#06211F", "?attr/yxOnAccent")
        new = new.replace("#1D3748", "?attr/yxDivider").replace("#1D3849", "?attr/yxDivider")
        if p.name in bg_ref:
            a, b = bg_ref[p.name]
            new = new.replace(a, b)
        if new != old:
            p.write_text(new, encoding="utf-8")
            changed.append(p.name)
    print("changed", len(changed), "files")
    print(" ".join(changed))


if __name__ == "__main__":
    main()
