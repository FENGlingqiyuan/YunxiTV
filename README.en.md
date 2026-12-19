# Yunxi TV

**English** | [简体中文](README.zh-CN.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [Latina](README.la.md)

Yunxi TV is a lightweight native Android player for live streams, web pages and local videos. Use it on a TV or phone in landscape. No ads, no account, no cloud upload.

> **TV compatibility:** Yunxi TV is mainly designed for TV use. It has been tested on a **TCL 65V69E (Android 9)**. Other TV brands have **not been tested yet**; remote keys, focus movement and layouts may differ. Please report issues with your TV brand and Android version.

**Latest version:** 1.17.0 · **Android:** 8.0+ (API 26) · **Orientation:** landscape

**[Download the latest APK](https://github.com/FENGlingqiyuan/YunxiTV/releases/latest)** · [All releases](https://github.com/FENGlingqiyuan/YunxiTV/releases) · [Release notes](docs/RELEASE_NOTES.md)

![Yunxi TV preview](docs/preview.png)

## Install

1. Open [Releases](https://github.com/FENGlingqiyuan/YunxiTV/releases/latest) and download `YunxiTV-1.16.0-TV.apk` (or the install ZIP).
2. Allow installing unknown apps when Android asks, then install the APK.
3. Updating an older version keeps your channels and settings.

## Quick start

### 1. Add channels

Open **Channels & sections** (tap the left side of the player, or press OK on a TV remote).

- **＋ Add Live / Web** — enter a section name, then one line per channel: `Channel name URL`.
  The app detects the type automatically: `.m3u8`, `.m3u`, `.flv`, `.ts`, `.mpd`, `.mp4` and similar media links (or RTSP/RTMP) become **Live**; other HTTP/HTTPS links become **Web**; a full M3U/M3U8 playlist becomes Live.
- **＋ Add TXT** — easier for a long list, especially on a TV with a 200-character remote-input limit. Choose:
  - **Select from TV storage** — a built-in file browser opens (Download first; `.txt`, `.m3u`, `.m3u8` and folders; go up to `/storage` for USB drives).
  - **Send via web** — the TV shows `http://TV-IP:port/`. On a phone connected to the same Wi-Fi, open that address, pick a TXT file or paste text, then send it. The TV opens the import preview. Files stay on your local network (max 2 MB).
- **＋ New section** and **Video section** add empty sections or local video folders.
- Tap **Settings** on a web channel to edit its own options. Use the gear next to a section for rename, move, copy or delete actions.

### 2. Play

- Tap the left side for channels; tap the right side for global settings.
- Swipe up/down (or use the D-pad) to switch channels.
- For local videos, tap the centre to show controls and change speed (0.5x–2.0x).
- TV remotes: wheel keys **8 / 0** scroll up/down by default. You can assign other keys and change the speed in Settings. Lists auto-scroll when the cursor reaches an edge.
- **Copy all live / web / all (name + URL)** in the section gear copies lines such as `Channel name http://…`, ready to paste back into the app.

### 3. Per-web settings

Each web channel has its own **Web settings** dialog:

- **Mobile mode / Desktop mode** — choose a mobile or desktop browser identity and viewport.
- **Auto-fullscreen web video** — enlarges a playing HTML5 video until it is paused or ends.
- **Native ExoPlayer playback (experimental)** — **off by default**.
  - Off: always use the original web page.
  - On: load the page normally. When the page requests an `.m3u8` / `.m3u` stream, the app tries to switch to native ExoPlayer and forwards the page's Referer, User-Agent, Cookie and related headers.
  - If native playback fails, or does not produce a picture within about **10 seconds**, the app automatically returns to the original web page.
  - The saved web channel and its URL are not changed.

> **Known limitation:** in testing, CCTV14's rolling m3u8 from the official CCTV web player stayed in a buffering state in ExoPlayer even though it had buffered data and initialized its decoders. Keep **Native ExoPlayer playback** off for CCTV14 and use the original web page. Other standard HLS pages may work.

### 4. Check for updates

- Open **Settings** → scroll to the bottom → **Check for updates**.
- The app also checks GitHub Releases silently once each time it starts. If a newer version exists, a closable update dialog appears; if you already have the latest version, nothing pops up.
- Choose **Download and update**: the APK is downloaded from GitHub. After it finishes, the system installer opens. On Android 8+, allow "Install unknown apps" for Yunxi TV if asked, then confirm the installation.

## What's new

### Yunxi TV 1.17.0

- **New: in-app update check.** Settings → bottom → **Check for updates** asks GitHub for the latest version and compares it with yours.
- **Startup check:** the app checks GitHub Releases silently each time it opens. Only a newer version shows a closable update dialog; if you are on the latest version, nothing appears.
- **Download and install:** after confirming, the app downloads the new APK from GitHub with progress and a Cancel button, then opens the system installer. On Android 8+, allow "Install unknown apps" for Yunxi TV when asked.

#### Yunxi TV 1.16.0

- **Phone fix:** the channel/section gear menu is now compact. Up to 8 actions fit on screen without clipping the bottom **Delete section** action.
- The web settings dialog is scrollable on short phone screens (1.15.0), so the bottom switch and **Save settings** are reachable.
- Per-web **Native ExoPlayer playback (experimental)** setting with automatic fallback (1.14.0).

### Highlights since 1.4.0

- Unified **Add Live / Web** entry with automatic source-type detection.
- **Add TXT** from TV storage (built-in file browser) or a phone web upload over local Wi-Fi.
- Customizable TV wheel keys, edge auto-scroll, and fixed menu layouts on phones.
- Auto-fullscreen web video, mobile/desktop web modes, copy name + URL, local video speed controls, speed testing, 8 UI languages and theme options remain available.

## Notes

- The app stores your library locally in its private app storage and does not upload your channel list.
- To report an issue or request a feature, open a GitHub Issue in this repository.
