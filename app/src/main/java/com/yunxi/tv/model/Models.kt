package com.yunxi.tv.model

import java.util.UUID

enum class ChannelKind { LIVE, WEB }

enum class SectionKind { CHANNELS, VIDEO_FOLDER }

data class WebPrefs(
    val desktopMode: Boolean = false,
    val autoFullscreen: Boolean = false,
    /** Per-web-channel experiment: sniff HLS requests and try native ExoPlayer first. */
    val nativePlayer: Boolean = false
)

class ChannelItem(
    var id: String = UUID.randomUUID().toString(),
    var name: String,
    var kind: ChannelKind,
    var url: String,
    var web: WebPrefs = WebPrefs()
)

class TvSection(
    var id: String = UUID.randomUUID().toString(),
    var name: String,
    var kind: SectionKind = SectionKind.CHANNELS,
    var folder: String = "",
    val items: MutableList<ChannelItem> = mutableListOf()
)

enum class PlayKind { LIVE, WEB, LOCAL }

data class PlayItem(
    val key: String,
    val title: String,
    val kind: PlayKind,
    val url: String,
    val sectionId: String,
    val sectionName: String,
    val sourceItemId: String? = null,
    val webPrefs: WebPrefs = WebPrefs()
)

data class LocalVideo(
    val name: String,
    val uriString: String,
    val sizeBytes: Long = 0L
)

fun PlayItem.kindLabel(): String = when (kind) {
    PlayKind.LIVE -> "直播"
    PlayKind.WEB -> "网页"
    PlayKind.LOCAL -> "本地视频"
}
