# Yunxi TV 1.16.0 — Release Notes

**English** | [简体中文 / Chinese](README.zh-CN.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [Latina](README.la.md)

## English

Yunxi TV 1.16.0 focuses on TV use, with phone-layout fixes included.

### TV compatibility

- Main target: TV use.
- Tested on: **TCL 65V69E (Android 9)**.
- **Other TV brands have not been tested yet.** Remote keys, focus behavior and layouts may differ by brand. Please report your TV brand and Android version if you find an issue.

### Fixed

- **Phone: the channel/section gear menu is now compact.** It shows up to 8 actions on one screen, including **Delete section** at the bottom.
- Includes the phone web-settings scroll fix (1.15.0): the bottom native-playback switch and **Save settings** can now be reached by scrolling.
- Includes the per-web **Native ExoPlayer playback (experimental)** switch (1.14.0): off by default, with automatic return to the original webpage if native playback fails or shows no picture within about 10 seconds.

### Main updates since 1.4.0

- Unified **Add Live / Web** entry with automatic live/web detection.
- **Add TXT** from TV storage (built-in browser) or from a phone over local Wi-Fi.
- Custom TV wheel keys and edge auto-scroll, auto-fullscreen web video, and mobile/desktop web modes remain available.

### Download

- `YunxiTV-1.16.0-TV.apk` (3,045,705 bytes)
- SHA-256: `1BEA4965AB978F5AC1DD1B1CCE38DABD4118566BFFC6ECE3E4BEC7056EA62072`

**Note:** CCTV14's rolling m3u8 from its official web player kept buffering in ExoPlayer during testing. Leave **Native ExoPlayer playback** off for CCTV14 and use the original webpage.

## 中文

云汐电视 1.16.0 以电视使用为主要目标，同时包含手机端布局修复。

### 电视兼容性

- 主要目标：电视使用。
- 已实测：**TCL 65V69E（Android 9）**。
- **其他品牌的电视尚未测试。** 不同品牌的遥控器按键、焦点移动和界面表现可能不同；遇到问题请反馈电视品牌和 Android 版本。

### 修复

- **手机端：频道与分区的齿轮设置菜单改为紧凑布局。** 最多 8 个操作能一屏完整显示，底部「删除分区」不再被截断。
- 包含 1.15.0 的手机网页设置滑动修复：底部原生播放开关和「保存设置」现在可以滑动看到并点击。
- 包含 1.14.0 的每网页 **原生 ExoPlayer 播放（实验）** 开关：默认关闭；原生播放失败或约 10 秒内不出画面时会自动回到原网页。

### 1.4.0 以来的主要更新

- 合并 **添加直播源/网页** 入口，自动识别直播源和网页。
- 新增 **添加 TXT**：可从电视内部文件（内置文件浏览器）或通过同一 Wi-Fi 的手机网页上传。
- 保留电视滚轮键可改、边缘自动滚动、网页视频自动全屏、手机/电脑网页方式等功能。

### 下载

- `YunxiTV-1.16.0-TV.apk`（3,045,705 字节）
- SHA-256：`1BEA4965AB978F5AC1DD1B1CCE38DABD4118566BFFC6ECE3E4BEC7056EA62072`

**注意：** 测试中，CCTV14 官方网页播放器发出的滚动 m3u8 在 ExoPlayer 里一直处于缓冲状态。CCTV14 请关闭 **原生 ExoPlayer 播放**，继续使用原网页。
