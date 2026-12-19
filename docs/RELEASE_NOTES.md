# Yunxi TV 1.17.0 — Release Notes

**English** | [简体中文 / Chinese](README.zh-CN.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [Latina](README.la.md)

## English

Yunxi TV 1.17.0 focuses on TV use and adds in-app updates, with phone-layout fixes included.

### New

- **Check for updates:** at the bottom of **Settings**, tap **Check for updates**. The app queries the latest GitHub Release and compares it with the installed version.
- **Automatic startup check:** each time the app opens, it checks GitHub Releases silently. A newer version shows a closable update dialog; the latest version shows nothing.
- **Download and install from GitHub:** confirm in the update dialog to download the APK with progress and a Cancel option. When the download finishes, the system installer opens. On Android 8+, allow "Install unknown apps" for Yunxi TV if asked, then confirm the installation.

### TV compatibility

- Main target: TV use.
- Tested on: **TCL 65V69E (Android 9)**.
- **Other TV brands have not been tested yet.** Remote keys, focus behavior and layouts may differ by brand. Please report your TV brand and Android version if you find an issue.

### Included from 1.14–1.16

- Per-web **Native ExoPlayer playback (experimental)** switch with automatic return to the original webpage after about 10 seconds without a picture.
- Phone web-settings dialog is scrollable (1.15.0).
- Phone channel/section gear menu is compact and shows up to 8 actions without clipping (1.16.0).

### Download

- `YunxiTV-1.17.0-TV.apk` (3,058,083 bytes)
- SHA-256: `65EF7FF84AC0534053B6C34603F191E3B32CAF5A9C8A66214B4F5E869A99F2F5`

**Note:** CCTV14's rolling m3u8 from its official web player kept buffering in ExoPlayer during testing. Leave **Native ExoPlayer playback** off for CCTV14 and use the original webpage.

## 中文

云汐电视 1.17.0 以电视使用为主要目标，新增应用内更新，同时包含手机端布局修复。

### 新增

- **检测更新：** 在设置页最底部点「检测更新」，应用会查询 GitHub 最新 Release 并与当前已安装版本比较。
- **启动自动检查：** 每次打开软件都会静默检查 GitHub Releases。发现更高版本时弹出可关闭的更新提示；已经是最新版则不弹提示。
- **从 GitHub 下载并安装：** 在更新弹窗中确认后会下载 APK（显示进度，可取消）。下载完成后打开系统安装器。Android 8+ 如提示权限，请允许云汐电视“安装未知应用”，再确认安装。

### 电视兼容性

- 主要目标：电视使用。
- 已实测：**TCL 65V69E（Android 9）**。
- **其他品牌的电视尚未测试。** 不同品牌的遥控器按键、焦点移动和界面表现可能不同；遇到问题请反馈电视品牌和 Android 版本。

### 包含 1.14–1.16 的更新

- 每个网页独立的 **原生 ExoPlayer 播放（实验）** 开关；约 10 秒不出画面会自动回到原网页。
- 手机端网页设置可以上下滑动（1.15.0）。
- 手机端频道与分区的齿轮菜单改为紧凑布局，最多 8 项操作一屏完整显示（1.16.0）。

### 下载

- `YunxiTV-1.17.0-TV.apk`（3,058,083 字节）
- SHA-256：`65EF7FF84AC0534053B6C34603F191E3B32CAF5A9C8A66214B4F5E869A99F2F5`

**注意：** 测试中，CCTV14 官方网页播放器发出的滚动 m3u8 在 ExoPlayer 里一直处于缓冲状态。CCTV14 请关闭 **原生 ExoPlayer 播放**，继续使用原网页。
