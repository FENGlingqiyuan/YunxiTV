package com.yunxi.tv.util

import java.net.URLDecoder
import java.util.Locale

fun formatPlaybackTime(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val total = (ms + 500L) / 1000L
    val hours = total / 3600L
    val minutes = (total % 3600L) / 60L
    val seconds = total % 60L
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatSpeed(bytesPerSecond: Long): String {
    if (bytesPerSecond < 0) return "--"
    val kb = 1024.0
    val mb = kb * 1024.0
    return when {
        bytesPerSecond >= mb -> String.format(Locale.US, "%.1f MB/s", bytesPerSecond / mb)
        bytesPerSecond >= kb -> String.format(Locale.US, "%.0f KB/s", bytesPerSecond / kb)
        else -> String.format(Locale.US, "%d B/s", bytesPerSecond)
    }
}

fun formatBytes(bytes: Long): String {
    val kb = 1024.0
    val mb = kb * 1024.0
    return when {
        bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

fun hostOf(url: String): String {
    val value = url.trim()
    val after = value.substringAfter("://", value).substringBefore('/').substringBefore('?')
    return after.substringAfterLast('@').ifBlank { value }.take(42)
}

fun folderShortName(spec: String): String {
    val raw = spec.trim()
    if (raw.isEmpty()) return "未设置文件夹"
    val decoded = runCatching { URLDecoder.decode(raw.substringBefore('?'), "UTF-8") }
        .getOrDefault(raw.substringBefore('?'))
    val withoutScheme = decoded.substringAfter("://", decoded)
    val clean = when {
        raw.startsWith("content://") -> withoutScheme
            .substringAfter("/tree/", withoutScheme)
            .substringAfter("/document/", withoutScheme)
        raw.startsWith("file://") -> withoutScheme
        else -> raw
    }
    val withoutColon = clean.substringAfter(':', clean)
    val tail = withoutColon.trimEnd('/').substringAfterLast('/')
    return tail.ifBlank { clean.trimEnd('/').substringAfterLast('/').ifBlank { "文件夹" } }.take(40)
}

fun webBrowsingLabel(desktopMode: Boolean): String = if (desktopMode) "电脑浏览" else "手机浏览"
