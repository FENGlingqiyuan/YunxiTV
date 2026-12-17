# Yunxi TV · 云汐电视

[简体中文](README.md) | **English**

A native Android landscape live-TV player that puts live streams, web pages and local videos in the same sections. Everything is configured inside the app and stored on your device.

Version: **1.4.0** · Minimum Android 8.0 (API 26) · Landscape · No ads, no account, no cloud upload

Download: [latest APK from GitHub Releases](https://github.com/639469715/YunxiTV/releases/latest)

![Yunxi TV preview](docs/preview.png)

## Quick start

1. **Install**: open [Releases](https://github.com/639469715/YunxiTV/releases/latest), download the latest `YunxiTV-1.4.0.apk`, allow "Install unknown apps" on your phone and install it. If an older version is already installed you can update in place.
2. **First launch**: tap the globe button at the top-right of the welcome screen to choose a language (including **System default language**). Once content exists, the app resumes the last channel you played.
3. **Add a live source**: tap "＋ Add live source", enter a section name, paste one channel per line as `Channel name URL`, for example `Channel Name 1  https://example.com/live.m3u8`, then tap "Save and play".
4. **Add a web page or local video**: tap "＋ Add webpage" for a web channel; tap "Add video section" and then "Select folder" to grant access to a video folder; "Import from M3U file" reads an M3U file from the phone.
5. **Play**: tap the left ~30% of the screen to open channels, the right ~30% to open settings, swipe up/down to switch channels. For local videos tap the centre to pause and show the seek bar; the speed button switches between 0.5x and 2.0x.
6. **Make it yours**: Settings → Language & appearance: choose System default or one of 8 languages, and the default, 12 colours or the Minecraft Creeper theme. The home-screen icon changes to match. Scroll to the bottom of Settings for author jini, the Bilibili profile, QQ group and Discord links.

## Features

- **Sectioned channel library**: create any number of sections (for example "News", "Kids" or "Movies") and mix live sources and web pages in one section.
- **In-app batch adding**: paste `channel name URL` one per line; spaces, `|` and `｜` separators are accepted. Every line is validated so bad entries are never silently dropped.
- **M3U import**: read an M3U file from the phone or paste M3U / EXTINF text. Imported entries are saved into the selected section; the first `group-title` can prefill the section name.
- **Web channels**: add `Channel name Web address` one per line. Each web entry has its own "Settings" button:
  - Mobile mode / Desktop mode (desktop UA + 1280px desktop viewport, automatically scaled on open);
  - Auto-fullscreen for videos, switched on per web page.
- **Video sections**: add `Section name folder path` one per line or pick a folder with the system picker. Video files in subfolders are scanned recursively and sorted by file name.
- **Welcome guide**: shown when the library is empty, with three steps and sample input. The samples use generic "Channel Name 1" and "Channel Name 2" placeholders. The top-right corner lets you choose a language before adding anything.
- **Remembers the last channel**: the app stores the last played channel/web page/video and its section, and starts there every time it opens. If that item is gone, it falls back to the first playable item in the last section, then any other non-empty section.
- **System default + 8 UI languages**: System default language follows the phone's system language; the concrete choices are Simplified Chinese, Traditional Chinese, English, Japanese, Korean, Latin (Latina), Russian and German. Language can be changed on the welcome screen and in Settings → Language & appearance → App language; changes apply immediately and are saved.
- **Software colours and Minecraft Creeper style**: default Yunxi mint, red, orange, yellow, green, cyan, blue, purple, black, white, gray, brown and pink, plus a Minecraft Creeper pixel-art theme (green blocks, square controls, pixel textures, creeper watermark and pixel face). Choose in Settings → Language & appearance → App color.
- **Launcher icon follows the theme**: all 14 themes have their own adaptive launcher icon. Selecting a theme updates the home-screen icon; theme switches reload the UI and return to Settings.
- **Remote and touch controls**: live/local/off-touch mode uses left ~30% for channels, right ~30% for Settings and vertical swipes for channel zapping. A D-pad works too: up/down switch channels, left/right open panels, centre confirms.
- **Local video controls**: tap the centre to pause and show the seek bar; drag to seek; speed 0.5x / 0.75x / 1.0x / 1.25x / 1.5x / 2.0x. Controls stay visible while paused and hide during playback.
- **Settings**: app language (System default + 8 languages), app color (default + 12 colours + MC Creeper), resolution cap, aspect ratio, auto-retry for live sources, allow web-page touch (global switch), speed-test center, clear-all, and author info.
- **Live source speed test**: test one or all sources; results show latency, download speed, protocol/quality details and a simple "Excellent / Good / Fair / Slow" estimate. HLS follows master playlist → media playlist → latest segment and reads at most about 4 MB / 3.5 seconds; plain live sources are downloaded for a short probe; web pages are checked for TTFB and reachability.
- **Error handling**: live sources retry once automatically (can be disabled); failures show an error message in the current UI language plus Reconnect and Speed test buttons. Web/DNS/HTTP and certificate errors have their own messages.
- **Local persistence**: channels, sections, playback history and settings are kept in the app-private `yunxi_store.json` with atomic writes. Nothing is uploaded to the cloud.
- **Author and contact footer**: original author **jini**, a round avatar, the Bilibili profile `https://m.bilibili.com/space/1496928901`, QQ group `1138144861` and Discord `https://discord.gg/Qv9WNzg3t`. The avatar is fetched from Bilibili on every app start and cached. Tap the Bilibili/Discord links to open them in the system browser or matching app; tap the QQ group number to copy it.

## Screenshots

| Welcome guide (language switch at top-right) | Settings · Language & appearance (System default + 8 languages, 14 themes) |
| --- | --- |
| ![Welcome guide](docs/screenshots/01-onboarding.png) | ![Settings](docs/screenshots/10-settings.png) |

| Settings footer: original author jini, Bilibili avatar, Bilibili profile, QQ group and Discord |
| --- |
| ![Author and contact info](docs/screenshots/18-author-footer.png) |

| Language chooser on first launch (System default + 8 languages) | English UI (System default language at the top) |
| --- | --- |
| ![Language chooser](docs/screenshots/17-language-dialog.png) | ![English settings](docs/screenshots/15-language-settings.png) |

| Minecraft Creeper theme (Japanese UI shown) | Touch-mode web page: only two floating pills respond |
| --- | --- |
| ![MC Creeper theme](docs/screenshots/16-mc-theme.png) | ![Touch-mode web page](docs/screenshots/14-touch-web.png) |

| Desktop-mode web video auto-fullscreen (header/nav hidden) | Desktop mode auto-fits the screen width |
| --- | --- |
| ![Desktop web video fullscreen](docs/screenshots/05-web-autofull.png) | ![Desktop mode](docs/screenshots/08-web-desktop.png) |

| Local video progress and speed | Speed-test center |
| --- | --- |
| ![Local video controls](docs/screenshots/06-local-controls.png) | ![Speed-test results](docs/screenshots/07-speed-test.png) |

| 4:3 aspect ratio | Chinese channel list |
| --- | --- |
| ![4:3 aspect ratio](docs/screenshots/09-aspect-4-3.png) | ![Channels and sections](docs/screenshots/03-channels-cn.png) |

| Add live sources | Webpage settings per page |
| --- | --- |
| ![Add live source](docs/screenshots/02-add-live.png) | ![Web settings](docs/screenshots/04-web-settings.png) |

More screenshots are in [docs/screenshots](docs/screenshots).

## Language and appearance

### Switch the UI language

- **On first launch**: the welcome screen has a globe icon with the current language at the top-right (for example "English ▾", or "System default language ▾" when that option is selected). The dialog always puts **System default language** first, followed by the eight languages in a compact two-row, four-column grid. The welcome screen switches instantly and the choice is saved.
- **While using the app**: open Settings → Language & appearance → App language. A full-width "System default language" option sits above the eight language chips. Selecting a language reloads the UI and returns to Settings automatically.
- Available choices: **System default language, Simplified Chinese, Traditional Chinese, English, Japanese, Korean, Latin (Latina), Russian, German**. The default is Simplified Chinese.
- **System default language** reads the phone's current system language: `zh-CN` / `zh-Hans` → Simplified Chinese; `zh-TW` / `zh-HK` / `zh-Hant` → Traditional Chinese; `en` → English; `ja` → Japanese; `ko` → Korean; `ru` → Russian; `de` → German; `la` → Latin. Unsupported phone languages fall back to English. Returning to the app after changing the system language reloads it.
- The language choice is stored locally in `yunxi_store.json`; clearing app data or reinstalling resets it.
- Switching language or theme reloads the Activity and restores the last played channel/video (web pages are reopened).
- Main UI text, dialogs, error messages and dynamic strings (counts, HUD, speed-test lines, etc.) follow the selected language. Text inside third-party web pages and raw filesystem/network errors is not translated.

### Software colour and the MC Creeper theme

- There are **14 themes**: Default (the original Yunxi mint), **Red, Orange, Yellow, Green, Cyan, Blue, Purple, Black, White, Gray, Brown, Pink**, and **Minecraft Creeper (MC)**.
- The picker is under Settings → Language & appearance → App color. The active theme is marked with a ring and a coloured label.
- Solid themes recolor buttons, selected states, switches, progress bars, cards, panels, loading and error screens. The black theme pairs a near-black background with a silver-white accent; the white theme uses a bright white accent.
- **MC Creeper**: green pixel-block backgrounds, square controls, a pixel grid texture, a pixel creeper face (welcome logo, swatch and launcher icon) and a creeper watermark on panels/welcome screens.
- Selecting a theme reloads the UI, returns to Settings, and switches the home-screen icon to the matching adaptive icon. The app reconciles icon/theme mismatches on startup (for example after clearing app data).

## Input formats

### Live sources

```text
Channel Name 1  https://example.com/live/channel1.m3u8
News Channel | https://example.com/news.m3u8
```

- One channel per line: `Channel name Live source URL`.
- Channel names may contain spaces; the URL must include a scheme.
- Supported schemes: `http://`, `https://`, `rtsp://`, `rtmps://`. Whether a link plays depends on its content and the device's decoders.
- Common playable formats: HLS (`.m3u8`), progressive HTTP MP4/FLV/TS, DASH (`.mpd`), RTSP.
- `rtmp://`, `udp://`, `rtp://` and `file://` are **not supported** as live sources. Invalid lines are reported and are not saved; convert them to HLS/HTTP first if needed.
- You can also paste M3U content directly:

```m3u
#EXTM3U
#EXTINF:-1 tvg-name="CCTV1" group-title="News",Channel 1
https://example.com/channel1.m3u8
```

### Web pages

```text
News page https://example.com/news
Kids page https://example.com/kids
```

Only `http://` and `https://` are accepted. Each web entry has a **Settings** button with:

- **Mobile mode**: Android Chrome-like identification and a mobile viewport.
- **Desktop mode**: Windows desktop Chrome UA. After the page loads, the WebView uses a 1280px desktop viewport and automatically applies an initial scale to fit the screen. For example, a 1600×900 screen at density 1.5 gets about 83% scale, so a 1280px desktop page fills the width immediately instead of appearing as a small block in the top-left.
- **Auto-fullscreen web video** (per page): for standard HTML5 `<video>` live or on-demand pages. When a video starts playing, it expands to fill the screen, hiding the page header, navigation, sidebars and other sibling branches; ancestor transforms/filters/contain/stacking contexts are neutralised. Pausing, ending or tapping "Exit web fullscreen" restores the original page layout. Videos inside same-page and cross-document iframes are supported when WebView document-start injection is available.
- The "Exit web fullscreen" button appears at the top-left during auto-fullscreen; after you exit, the video stays non-fullscreen until it starts playing again.
- Some large portal pages keep background requests open so `onPageFinished` never fires; the loading card is automatically dismissed after 7 seconds so it does not cover a usable page.

### Video sections

```text
My videos /storage/emulated/0/Movies
Documentaries /storage/emulated/0/Documents/Documentaries
```

- Separate the section name from the folder path with a space; folder paths may contain spaces.
- Prefer the "Select folder" picker in the video-section dialog; it persists SAF permission across restarts and needs no extra permission.
- If you type a device path manually on Android 11+, tap "Authorize access to device files" and enable All files access for the app (Android 8–10 uses the storage read permission).
- Folder scans are recursive and show up to 2000 videos. Files are sorted by name.
- Supported extensions: mp4, m4v, mkv, webm, mov, ts, m2ts, mts, flv, avi, wmv, mpg, mpeg, 3gp, 3g2, ogv, rmvb, rm, asf, m3u8, mpd. Actual playback depends on the device's hardware/software decoders; some AVI/WMV/RMVB or high-bitrate HEVC/AV1 files may show an error.
- If a folder cannot be read or contains no videos, an explanatory screen offers "Reselect folder" and "Rescan".

## How to use

### Main playback screen

| Action | Result |
| --- | --- |
| Tap the left ~30% | Open channels and sections |
| Tap the right ~30% | Open Settings |
| Swipe up / down | Next / previous channel, wrapping inside the section |
| Tap the centre | Live: show channel HUD; local video: pause and show the seek bar and speed entry |
| Drag the local-video seek bar | Seek |
| Tap the speed button | Choose 0.5x–2.0x; resets to 1.0x when a video changes |
| Back key | Close a panel / hide video controls / exit web fullscreen, then try WebView back |

### Last-played memory

- Choosing a channel/video, swiping to another channel or moving to another section records the last played item and its section in `yunxi_store.json` (`lastPlayedKey` and `lastSectionId`).
- Closing and reopening the app (swiping it away, system reclaim, or force-stop) resumes that exact item — not the first item in the section. It also survives language/theme reloads.
- If the saved item was deleted, a local video moved away or a folder became unavailable, startup falls back to the first playable item in the last section, then to any other non-empty section; with no content it shows the welcome guide.
- Renaming or editing a channel keeps its ID so the memory still works. Local videos are identified by section + file URI.
- The first launch after upgrading from an older version without this history behaves like before (plays the first playable item in the last section); every play from then on is remembered.

### Web touch switch

- **Allow web-page touch OFF** (default): the page is view-only; touches are handled by the player — tap the left ~30% for channels, right ~30% for Settings, swipe vertically to change channels. The floating pills are hidden.
- **Allow web-page touch ON**: Settings → Web browsing → Allow web-page touch.
  - The **whole web page** receives taps, scrolls and player-control interaction. Tapping or swiping any non-button area, including both screen edges, cannot open Channels or Settings.
  - Only two floating pills remain: "‹ Channels" on the left and "Settings ›" on the right. Everything outside the pills belongs to the page.
  - With touch on, vertical swipes scroll the page or operate the player instead of changing channels. To change channels, tap "‹ Channels" and choose, or turn the touch switch off.
  - The pills take a small amount of screen space; if they cover a page control, scroll the page or use the pills to open the side panels.
- The two pills and the top-left "Exit web fullscreen" button work the same way while a web video is auto-fullscreen.

### Channels and sections panel

- The left column lists sections. Tapping another section switches to it immediately and plays its first item (the panel stays open so you can pick another).
- The right column is the current section. Each web entry has:
  - **Settings**: mobile/desktop browsing, auto-fullscreen;
  - **⋮**: move up/down, edit name and URL, delete; web entries also have a shortcut to webpage settings.
- The gear at the top-right opens section management (rename, move up/down, rescan/reselect a video folder, clear a channel section, delete a section).
- The four footer buttons: `＋ Live source`, `＋ Webpage`, `＋ New section`, `Video section`.
- An empty section shows an empty-state panel after closing the side panel; swiping on an empty section automatically moves to the next non-empty section.

### Settings page

- **Resolution**: Auto / 1080P / 720P / 480P. This is a quality cap for multi-quality live streams; single-quality live sources, single-file videos and local videos play at their original quality (no transcoding).
- **Aspect ratio**: Fit / Zoom to fill / Stretch to fill / 16:9 / 4:3. Only applies to live and local video, not webpage layout. 16:9 and 4:3 create a centred, letterboxed/pillarboxed display (for example 4:3 on a 16:9 screen leaves black bars at the left and right).
- **Auto-retry when a live stream disconnects**: on by default; after the first failure it waits 2.5 seconds and retries once before showing the error screen.
- **Allow web-page touch**: described above.
- **Speed-test center**: test a single source ("Test" / "Retest"), "Test current" or "Test all" at the top. Local videos need no test. Testing briefly consumes data (up to about 4 MB per source).
- **Clear all channels and sections**: asks for confirmation; removes only app records, never videos stored on the device.
- **Language & appearance**: App language (System default + 8 languages) and App color (default + 12 colours + MC Creeper); the author card with the automatically refreshed avatar is at the bottom.
- **Original author & contact**: at the very bottom, scroll past "Storage & About":
  - Avatar: original author jini's Bilibili avatar, shown round. It is automatically fetched and updated from Bilibili on every app start. The downloaded image is cached in app-private `author_avatar.img`; the cached avatar is shown immediately next launch while the new one loads.
  - Original author: jini.
  - Bilibili profile: `https://m.bilibili.com/space/1496928901` — tap the link to open it in the system browser.
  - QQ group: `1138144861` — tap the number to copy it to the clipboard; a "QQ group number copied" toast confirms it.
  - Discord: `https://discord.gg/Qv9WNzg3t` — tap to open the invite with the system browser or an installed Discord app.

The avatar is fetched without any Bilibili login: the app first reads the public field `face` from `api.bilibili.com/x/web-interface/card?mid=1496928901&photo=true`; if that fails it extracts the avatar URL from the HTML of `m.bilibili.com/space/1496928901` (or the desktop space page). The image is decoded to validate it and written atomically to the app-private cache. No Bilibili account information is read or uploaded. If the network or Bilibili is unavailable, the previous cached avatar is kept; on a first run with no cache a generic person placeholder is shown while the author name and links still work.

## Installation and upgrades

1. Download the latest `YunxiTV-1.4.0.apk` from [GitHub Releases](https://github.com/639469715/YunxiTV/releases/latest) and copy it to your Android phone/tablet/TV box.
2. Allow "Install unknown apps" and tap the APK to install.
   - Users on 1.0.0 / 1.0.1 / 1.1.0 / 1.2.0 / 1.3.0 can install directly over the old version (versionCode 6, same signing key). Channels, sections and settings are kept, including the selected language, theme and launcher icon.
3. On first launch you get the welcome guide; you can also add a live source, web page, video section, or import an M3U file from there.
4. If you type a device folder path manually on Android 11+, grant "All files access" when prompted.

> The APKs on GitHub Releases are signed with the author's private release key. **The signing key and passwords are not included in this repository.** To update in place and keep data, install the signed APK from Releases. If you build from source and use a different signing key, Android treats it as a different signer: uninstall the old app or sign with the original release key.

## Building from source

Requirements: JDK 17 or newer, Android SDK Platform 35, Build-Tools 35.0.0, Gradle 8.9 (or the included wrapper).

```powershell
# From the repository root: debug build + unit tests
$env:ANDROID_HOME = "C:\Android\Sdk"
.\gradlew.bat testDebugUnitTest assembleDebug

# Optional: release build signed with YOUR OWN key
Copy-Item keystore.properties.example keystore.properties
# Edit keystore.properties: your keystore path, alias and passwords
.\gradlew.bat testDebugUnitTest assembleRelease
```

On macOS/Linux use `./gradlew` instead of `.\gradlew.bat`.

`gradle.properties` enables `android.overridePathCheck=true`, so Windows paths containing non-ASCII characters are supported. With `settings.gradle.kts`, the project can also be built from an ASCII drive letter (mapping a drive is optional).

Build outputs:

- Release: `app/build/outputs/apk/release/app-release.apk` (the `YunxiTV-1.4.0.apk` on [GitHub Releases](https://github.com/639469715/YunxiTV/releases/latest) is the author's release signed with the private key).
- Debug: `app/build/outputs/apk/debug/app-debug.apk` (application ID ends in `.debug`, can coexist with the release app).

Release signing is read at build time from a local `keystore.properties` (not committed; `keystore.properties`, `*.jks` and `*.keystore` are ignored by `.gitignore`). **Never commit signing keys or passwords to GitHub.** Without `keystore.properties`, `assembleRelease` falls back to the debug key for local testing only and cannot be used as an in-place update for the author-signed release.

The included Gradle Wrapper and Maven repositories use Tencent/Aliyun mirrors for reliable builds in mainland China. On networks where those are slow you can replace the URLs in `gradle/wrapper/gradle-wrapper.properties` and `settings.gradle.kts` with `services.gradle.org`, `google()` and `mavenCentral()`.

### Tech stack

Kotlin + Android Views/XML layouts, AndroidX Media3 ExoPlayer 1.5.1 (HLS/DASH/RTSP), AndroidX WebKit/WebView, Material Components 1.12.0, RecyclerView, and a lightweight runtime-translation dictionary in `assets/i18n`.

## Tests and verification

- 13 JVM unit tests: `SourceParserTest` covers batch live sources, M3U, names containing spaces, invalid lines, webpage protocol validation, video-folder parsing and HLS master/media playlist parsing; `ViewportScaleTest` covers the desktop-mode initial scale calculation; `AppOptionsTest` checks the 8 languages, 14 themes (default + 12 colours + MC) and system-language mapping for `zh-CN` / `zh-Hans` / `zh-TW` / `zh-Hant` / `en` / `ja` / `ko` / `ru` / `de` plus English fallback for unsupported languages.
- Regression tested on a MuMu Android 12L emulator (1600×900, density 1.5x) with local HTTP test sources: welcome guide, batch adding live/web entries, M3U/path parsing, auto-resume, swipe navigation, local-video pause/seek/speed/progress, 4:3 letterboxing, mobile/desktop webpage modes (1280px viewport), touch switch, webpage button clicks and scrolling, floating-pill side panels, right-docked Settings panel, web video auto-fullscreen, desktop webpage fullscreen with fixed headers/high z-index nav/transform ancestors, iframe fullscreen and exit restoration, speed-test center, empty folder states, error screens and persistence across restarts.
- 1.0.1 was additionally checked with the real **CCTV-1 live page on tv.cctv.com/live/cctv1/**: desktop mode used a 1280×720 viewport fitted to the screen width; auto-fullscreen hid the top menu, navigation and right-hand schedule completely; exiting restored the desktop page and video, with the header coming back. Public sites can change over time, but the generic HTML5-video handling does not depend on that site.
- 1.1.0 tested the welcome-screen language dialog and switching all 8 languages in the guide and Settings; default/pink/red/blue/Minecraft Creeper live theme switching; launcher icon changes (system resolved `LauncherRed` / `LauncherMc` / `LauncherBlue`; a red-themed icon was visible on the home screen); theme switching kept the process alive with one main screen and Settings reopened; clearing app data reconciled the icon back to the default theme.
- 1.2.0 tested last-played memory: after selecting the second item "News webpage" in the first section, force-stopping and reopening still played that page; switching to the US section's second item and reopening restored it; replacing the saved key with a nonexistent ID fell back to the first playable item; a language-recreate restored the last played page. "System default language" was verified at the top of both pickers on a Simplified Chinese emulator (selected/highlighted, label shown in the guide); mappings for other system languages are covered by unit tests (Android 12 in the test emulator lacks the `cmd locale` service, so a live locale switch could not be run there).
- 1.3.0 tested the new welcome examples, the author footer with the real Bilibili avatar (18,758-byte JPEG fetched via the API and cached as `author_avatar.img`), repeated launches refetching and updating the avatar (including the first launch after clearing data), the Bilibili link opening the browser and the QQ group number being copied with its toast.
- 1.4.0 tested the new Discord link at the bottom of the author card and confirmed tapping it handed `https://discord.gg/Qv9WNzg3t` to the system browser (Edge/Chrome handler); avatar refresh and the other links continued to work. The release build was upgraded in place from 1.3.0 to 1.4.0, keeping theme, language and channel data.
- `test-assets/` contains local verification material; it is not bundled in the APK. Large sample media and `.ts` segments are omitted from this repository.

## Known limitations

- **Live protocols**: playback uses AndroidX Media3/ExoPlayer, which does not support RTMP, UDP multicast, RTMPT, etc. Such URLs are rejected with a message when saving instead of being stored as a black-screen channel.
- **Live source content**: only codecs decodable by the device work (H.264/H.265/AV1 etc.). Some streams require anti-leech tokens, a specific User-Agent, CORS/Referer or are region-restricted; the app shows Retry and Speed test buttons rather than bypassing those restrictions.
- **Web pages** use the Android System WebView. Some sites detect WebView or block embedding/autoplay. DRM (Widevine etc.) and canvas-only custom players are not guaranteed to auto-fullscreen. Desktop mode is a desktop UA + 1280px desktop viewport + automatic initial scale, not full desktop Chrome; a few fixed-width pages much wider than 1280px may still need a pinch zoom.
- **Auto-fullscreen** depends on a standard HTML5 `<video>`. It temporarily hides page content outside the video's ancestor chain and neutralises ancestor transforms/filters/contain/z-index, restoring them on exit. Unusual DOM structures or continuously re-laid-out pages may not work perfectly; disable auto-fullscreen per page if needed.
- **Speed test** results are a single controlled sample (up to ~4 MB / 3.5 s; HLS measures a media segment) and do not represent the long-term stream bitrate. Non-HTTP(S) sources such as RTSP cannot use the download-speed test.
- **Local videos** depend on Android storage permissions, SAF grants and device decoders. Manually typed paths may behave differently under vendor storage policies; use "Select folder" when possible. Video names support Chinese and are sorted by file name.
- **Data backup**: channels and settings live only in the app's private storage; uninstalling or clearing app data removes them. There is no cloud sync or export backup.
- **Web touch mode**: with touch enabled the whole page is interactive; only the two floating pills open Channels/Settings. Vertical swipes scroll the page instead of changing channels.
- **UI translation**: Simplified Chinese is the source language. The other seven languages were generated with machine translation and core UI/theme terminology was manually reviewed; most buttons, Settings, dialogs and dynamic prompts are covered, but some longer help/error details may read awkwardly or contain English. Original text inside web pages or system/network errors is not translated.
- **System default language** follows the phone's system language; unsupported system languages use English. Changing the system language requires returning to the app (or restarting it) to reload.
- **Theme switching**: switching colour/MC theme reloads the UI and reopens Settings; it restores the last played channel and web pages reopen. A few launchers may delay or cache icon refreshes for a few seconds. Adaptive icons require Android 8.0+. The MC Creeper look is a pixel-sandbox-inspired visual theme and contains no Minecraft game content.
- **Clearing app data** removes channels, language, theme and avatar cache; if a non-default theme was active the icon is reconciled on next launch (the app may briefly reload).
- **Bilibili avatar**: the auto-update relies on public access to Bilibili's public API/space page; Bilibili may change the API or rate-limit requests. Failures keep the previous cache (or the placeholder on first run) and do not affect other features. The avatar is stored in app-private storage and the cache is removed when app data is cleared. Only the public endpoint is used; no Bilibili account or login is requested.
- **Discord link**: tapping hands the URL to Android's browser or installed Discord app; whether the invite opens depends on the installed app and network access to Discord. The app itself does not proxy or preload the invite page.

## Project layout

```text
app/src/main/
  java/com/yunxi/tv/
    MainActivity.kt              UI orchestration, player, gestures, navigation, sections/settings
    LauncherEntryActivity.kt     Transparent launcher entry decoupling icon aliases from the main task
    data/TvStore.kt              Local JSON persistence
    i18n/I18n.kt                 8 languages, runtime tree translation and dynamic sentence patterns
    theme/AppThemeManager.kt     14 themes and launcher-icon aliases
    model/Models.kt              Data models
    ui/                          List adapters, editor dialogs, webpage settings, speed test, shared widgets
    util/SourceParser.kt         Batch live/web/video path and M3U parsing
    util/ViewportScale.kt        Desktop 1280px viewport initial-scale calculation
    util/AuthorAvatar.kt         Author constants, Bilibili avatar fetch/parse/cache
    util/NetworkTester.kt        HTTP/HLS speed test and playlist parsing
    util/MediaScanner.kt         SAF tree and normal-folder video scanning
    web/WebController.kt         WebView setup, loading, errors, permissions and settings
    web/WebScripts.kt            Auto-fullscreen / iframe / desktop-viewport injection scripts
  res/layout/                    Landscape screens, side panels, dialogs
  res/drawable/                  Vector icons and themed backgrounds
  res/values/yx_theme_overlays.xml  Generated 14-theme overlays
  res/mipmap-anydpi-v26/          14 adaptive launcher icons
  assets/i18n/*.json              7 runtime translation dictionaries (Simplified Chinese is the source)
app/src/test/java/com/yunxi/tv/  JVM unit tests
tools/                           Theme/icon generators and preview builder
test-assets/                     HLS test playlists, test web pages and seed data (large media not committed)
docs/screenshots/                Regression screenshots
keystore.properties.example      Release signing template (no real key)
README.en.md                     English documentation
```

## Version history

### 1.4.0

- **Discord link in the author footer**: added the clickable `Discord https://discord.gg/Qv9WNzg3t` below QQ group; it opens with the system browser or installed Discord app.
- Keeps original author jini, the Bilibili avatar fetch/update on every launch, the Bilibili link and the QQ group copy feature.
- Version 1.4.0 (versionCode 6); installs over 1.3.0 / 1.2.0 / 1.1.0 / 1.0.1 / 1.0.0.

### 1.3.0

- **Welcome-screen sample channel names**: replaced "Liaoning TV / US News" and "Liaoning section / US section" samples with "Channel Name 1 / Channel Name 2", updating the seven translations; step 3 now says the next launch resumes the last channel.
- **Author footer at the bottom of Settings**: original author jini, round Bilibili avatar, Bilibili profile `https://m.bilibili.com/space/1496928901` and QQ group `1138144861`; link opens the browser, group number copies to clipboard with feedback.
- **Avatar updates on every launch**: background request to the public Bilibili API for the current avatar URL, HTML fallback, validation, atomic local cache replacement; falls back to the previous cache or a placeholder. Runs on its own background thread without blocking the UI.
- Version 1.3.0 (versionCode 5); installs over 1.2.0 / 1.1.0 / 1.0.1 / 1.0.0.

### 1.2.0

- **Remember the last played channel**: added `lastPlayedKey` (saved with `lastSectionId`), written whenever playback starts; startup restores that exact item in its section for live, web and local video (local video by section + file URI). Invalid/deleted entries fall back to the first playable item in the last section, then other non-empty sections. Also survives language/theme reloads.
- **System default language** is the first option in the welcome language dialog and in Settings; it resolves the phone locale to Simplified/Traditional Chinese, English, Japanese, Korean, Latin, Russian, German, or falls back to English; returning to the app after a system language change reloads it.
- The welcome language dialog was compacted: System default is a full-width first row and the eight concrete languages sit in two rows of four.
- Version 1.2.0 (versionCode 4); installs over 1.1.0 / 1.0.1 / 1.0.0.

### 1.1.0

- **8 UI languages**: Simplified Chinese, Traditional Chinese, English, Japanese, Korean, Latin (Latina), Russian, German; a language button was added at the top-right of the welcome guide and a Language & appearance → App language section in Settings. Selecting reloads and returns to the current screen; the choice is saved locally.
- **14 software themes**: default mint, red, orange, yellow, green, cyan, blue, purple, black, white, gray, brown, pink, and Minecraft Creeper pixel style (green blocks, square controls, pixel textures, watermark and pixel face).
- **Launcher icon follows the theme**: adaptive icons per theme switched through activity aliases; a transparent launcher entry keeps the main task alive and prevents duplicate screens; icon/theme state is reconciled at startup.
- Runtime static/dynamic text follows the language; all 1.0.1 fixes and regressions are retained.
- Version 1.1.0 (versionCode 3); installs over 1.0.1 / 1.0.0.

### 1.0.1

- Web touch enabled: only the two floating "Channels"/"Settings" pills open the side panels; every other touch including both edges belongs to the page, and vertical swipes scroll the page. Touch disabled keeps the original whole-screen gestures.
- Desktop mode auto-scales the 1280px desktop viewport to the screen width at open instead of showing a small block in the top-left.
- Settings panel now slides in docked to the right edge instead of appearing on the left.
- Reworked auto-fullscreen: hides the page header/navigation/sidebars and neutralises ancestor transforms/stacking contexts; iframes supported; page restores fully on exit/pause/end.
- Large portal pages that never finish loading no longer leave the loading card covering the page: it auto-dismisses after 7 seconds.
- Version 1.0.1 (versionCode 2); installs over 1.0.0.

### 1.0.0

- First complete release: sectioned channel management, live/web/video sections, touch and remote controls, local video seek and speed, mobile/desktop webpage modes, auto-fullscreen (including iframes), global web-touch switch, quality cap/aspect ratio, speed-test center and local persistence.

## Feedback and licence

- Original author: **jini**
- Bilibili: <https://m.bilibili.com/space/1496928901>
- QQ group: **1138144861**
- Discord: <https://discord.gg/Qv9WNzg3t>
- Issues and suggestions are welcome via GitHub Issues; including your Android version, device model and reproduction steps helps.
- This repository does not include an open-source LICENSE file yet; unless stated otherwise, the source and documentation remain the property of the original author. Third-party dependencies (AndroidX, Material Components, Media3/ExoPlayer, etc.) remain under their respective open-source licences.
