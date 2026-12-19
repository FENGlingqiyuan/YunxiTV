"""Add translations for the language/colour picker strings added in 1.1.0."""
import json
import os
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
I18N = ROOT / "app" / "src" / "main" / "assets" / "i18n"

EXTRAS = {
    "en": {
        "切换软件语言": "Change app language",
        "系统默认语言": "System default language",
        "选择软件语言": "Choose app language",
        "选中后软件界面会立即切换，并自动保存设置。": "The interface switches immediately and your choice is saved automatically.",
        "语言与外观": "Language & appearance",
        "软件语言": "App language",
        "选择软件界面语言，选中后立即生效。": "Choose the interface language. Changes take effect immediately.",
        "软件颜色": "App color",
        "选择软件主题颜色；桌面图标也会同步换成相应颜色和样式。": "Choose a theme color. The home-screen icon changes to match.",
        "默认": "Default", "红": "Red", "橙": "Orange", "黄": "Yellow", "绿": "Green", "青": "Cyan",
        "蓝": "Blue", "紫": "Purple", "黑": "Black", "白": "White", "灰": "Gray", "棕": "Brown",
        "粉": "Pink", "苦力怕": "Creeper",
    },
    "ja": {
        "切换软件语言": "アプリの言語を切り替える",
        "系统默认语言": "システムの既定の言語",
        "选择软件语言": "アプリの言語を選択",
        "选中后软件界面会立即切换，并自动保存设置。": "選択するとインターフェースがすぐに切り替わり、設定は自動的に保存されます。",
        "语言与外观": "言語と外観",
        "软件语言": "アプリの言語",
        "选择软件界面语言，选中后立即生效。": "表示言語を選択すると、すぐに反映されます。",
        "软件颜色": "アプリのカラー",
        "选择软件主题颜色；桌面图标也会同步换成相应颜色和样式。": "テーマカラーを選択すると、ホーム画面のアイコンも同じ色とスタイルに変わります。",
        "默认": "デフォルト", "红": "赤", "橙": "オレンジ", "黄": "黄", "绿": "緑", "青": "シアン",
        "蓝": "ブルー", "紫": "紫", "黑": "黒", "白": "白", "灰": "灰", "棕": "茶", "粉": "ピンク",
        "苦力怕": "クリーパー",
    },
    "ko": {
        "切换软件语言": "앱 언어 변경",
        "系统默认语言": "시스템 기본 언어",
        "选择软件语言": "앱 언어 선택",
        "选中后软件界面会立即切换，并自动保存设置。": "선택하면 인터페이스가 즉시 전환되고 설정이 자동으로 저장됩니다.",
        "语言与外观": "언어 및 모양",
        "软件语言": "앱 언어",
        "选择软件界面语言，选中后立即生效。": "인터페이스 언어를 선택하면 즉시 적용됩니다.",
        "软件颜色": "앱 색상",
        "选择软件主题颜色；桌面图标也会同步换成相应颜色和样式。": "테마 색상을 선택하면 홈 화면 아이콘도 같은 색상과 스타일로 바뀝니다.",
        "默认": "기본", "红": "빨강", "橙": "주황", "黄": "노랑", "绿": "초록", "青": "청록",
        "蓝": "파랑", "紫": "보라", "黑": "검정", "白": "흰색", "灰": "회색", "棕": "갈색",
        "粉": "분홍", "苦力怕": "크리퍼",
    },
    "ru": {
        "切换软件语言": "Сменить язык приложения",
        "系统默认语言": "Системный язык по умолчанию",
        "选择软件语言": "Выберите язык приложения",
        "选中后软件界面会立即切换，并自动保存设置。": "Интерфейс переключится сразу, а выбор сохранится автоматически.",
        "语言与外观": "Язык и оформление",
        "软件语言": "Язык приложения",
        "选择软件界面语言，选中后立即生效。": "Выберите язык интерфейса — изменения вступают в силу сразу.",
        "软件颜色": "Цвет приложения",
        "选择软件主题颜色；桌面图标也会同步换成相应颜色和样式。": "Выберите цвет темы — значок на главном экране тоже примет соответствующий цвет и стиль.",
        "默认": "Стандарт", "红": "Красный", "橙": "Оранжевый", "黄": "Жёлтый", "绿": "Зелёный",
        "青": "Голубой", "蓝": "Синий", "紫": "Фиолетовый", "黑": "Чёрный", "白": "Белый",
        "灰": "Серый", "棕": "Коричневый", "粉": "Розовый", "苦力怕": "Крипер",
    },
    "de": {
        "切换软件语言": "App-Sprache wechseln",
        "系统默认语言": "Systemstandardsprache",
        "选择软件语言": "App-Sprache auswählen",
        "选中后软件界面会立即切换，并自动保存设置。": "Die Oberfläche wird sofort umgestellt und die Auswahl automatisch gespeichert.",
        "语言与外观": "Sprache & Erscheinungsbild",
        "软件语言": "App-Sprache",
        "选择软件界面语言，选中后立即生效。": "Oberflächensprache wählen – Änderungen werden sofort übernommen.",
        "软件颜色": "App-Farbe",
        "选择软件主题颜色；桌面图标也会同步换成相应颜色和样式。": "Wähle eine Themenfarbe – auch das Startbildschirm-Symbol erhält die passende Farbe und Optik.",
        "默认": "Standard", "红": "Rot", "橙": "Orange", "黄": "Gelb", "绿": "Grün", "青": "Cyan",
        "蓝": "Blau", "紫": "Violett", "黑": "Schwarz", "白": "Weiß", "灰": "Grau", "棕": "Braun",
        "粉": "Rosa", "苦力怕": "Creeper",
    },
    "la": {
        "切换软件语言": "Linguam applicationis mutare",
        "系统默认语言": "Lingua systematis implicita",
        "选择软件语言": "Linguam applicationis elige",
        "选中后软件界面会立即切换，并自动保存设置。": "Selecta lingua, species applicationis statim mutatur et optio sua sponte servatur.",
        "语言与外观": "Lingua et species",
        "软件语言": "Lingua applicationis",
        "选择软件界面语言，选中后立即生效。": "Elige linguam speciei; statim inducetur.",
        "软件颜色": "Color applicationis",
        "选择软件主题颜色；桌面图标也会同步换成相应颜色和样式。": "Elige colorem thematis; signum in pagina prima eodem colore atque forma mutabitur.",
        "默认": "Implicitum", "红": "Ruber", "橙": "Aurantiacus", "黄": "Flavus", "绿": "Viridis",
        "青": "Cyanus", "蓝": "Caeruleus", "紫": "Purpureus", "黑": "Niger", "白": "Albus",
        "灰": "Canus", "棕": "Fuscus", "粉": "Roseus", "苦力怕": "Creeper",
    },
}

BASE_FILE = {"en": "en.json", "ja": "ja-auto.json", "ko": "ko-auto.json", "ru": "ru-auto.json",
             "de": "de.json", "la": "la.json"}


def main():
    sys.path.insert(0, os.path.join(os.environ.get("TEMP", ""), "opencc_pkg"))
    try:
        from opencc import OpenCC
        cc = OpenCC("s2twp")
    except Exception:
        cc = None
    for target, base in BASE_FILE.items():
        d = json.loads((I18N / base).read_text(encoding="utf-8"))
        d.setdefault("exact", {}).update(EXTRAS[target])
        d.setdefault("patterns", [])
        (I18N / (target + ".json")).write_text(json.dumps(d, ensure_ascii=False, indent=2), encoding="utf-8")
    tw = json.loads((I18N / "zh-TW.json").read_text(encoding="utf-8"))
    for k in EXTRAS["en"]:
        tw["exact"][cc.convert(k) if cc else k] = cc.convert(k) if cc else k
    (I18N / "zh-TW.json").write_text(json.dumps(tw, ensure_ascii=False, indent=2), encoding="utf-8")
    print("merged extras into 7 dictionaries")


if __name__ == "__main__":
    main()
