package com.yunxi.tv.util

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.MalformedURLException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.net.UnknownHostException
import java.util.Locale
import javax.net.ssl.SSLException

data class SpeedTestResult(
    val ok: Boolean,
    val summary: String,
    val detail: String = "",
    val latencyMs: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val downloadedBytes: Long = 0L,
    /** 0 = failed/untested, 1 = slow, 2 = fair, 3 = good, 4 = excellent */
    val quality: Int = 0,
    val protocolName: String = ""
)

data class HlsPick(
    val nextPlaylistUrl: String? = null,
    val segmentUrl: String? = null,
    val resolution: String? = null
)

object HlsInspector {
    private val RESOLUTION = Regex("RESOLUTION=(\\d+x\\d+)", RegexOption.IGNORE_CASE)

    /**
     * Handles both master playlists (EXT-X-STREAM-INF) and media playlists.
     * For media playlists the most recent segment is used so live sliding
     * windows pick a segment that is likely still available.
     */
    fun inspect(text: String, baseUrl: String): HlsPick {
        val lines = text.replace("\r\n", "\n").replace('\r', '\n')
            .split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.none { it.startsWith("#EXTM3U", ignoreCase = true) } &&
            lines.none { it.startsWith("#EXT", ignoreCase = true) }
        ) {
            return HlsPick()
        }
        val streamInfoIndex = lines.indexOfFirst { it.startsWith("#EXT-X-STREAM-INF", ignoreCase = true) }
        if (streamInfoIndex >= 0) {
            for (i in streamInfoIndex until lines.size) {
                if (!lines[i].startsWith("#EXT-X-STREAM-INF", ignoreCase = true)) continue
                val uri = (i + 1 until lines.size)
                    .map { lines[it] }
                    .firstOrNull { !it.startsWith("#") }
                    ?: continue
                val resolution = RESOLUTION.find(lines[i])?.groupValues?.getOrNull(1)?.let { prettyResolution(it) }
                return HlsPick(nextPlaylistUrl = resolveUrl(baseUrl, uri), resolution = resolution)
            }
            return HlsPick()
        }
        val segments = lines.filter { !it.startsWith("#") }
        if (segments.isEmpty()) return HlsPick()
        return HlsPick(segmentUrl = resolveUrl(baseUrl, segments.last()))
    }

    fun resolveUrl(baseUrl: String, reference: String): String {
        val ref = reference.trim()
        return runCatching { URI(baseUrl).resolve(ref).toString() }.getOrElse { ref }
    }

    fun prettyResolution(raw: String): String {
        val height = raw.substringAfter('x', "").toIntOrNull() ?: return raw.uppercase(Locale.US)
        return when {
            height >= 2160 -> "4K"
            height >= 1080 -> "1080P"
            height >= 720 -> "720P"
            height >= 480 -> "480P"
            height >= 360 -> "360P"
            else -> raw.uppercase(Locale.US)
        }
    }
}

/**
 * Real network probe used by the speed-test page and error dialog.
 *
 * It is intentionally conservative: connect timeout 6s, read timeout 6s, at most
 * 4 MB per probe, and at most 3.5s of transfer measurement. No more than a small
 * amount of data is consumed for each source.
 */
object NetworkTester {
    const val DEFAULT_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

    private const val CONNECT_TIMEOUT_MS = 6000
    private const val READ_TIMEOUT_MS = 6000
    private const val MAX_REDIRECTS = 5
    private const val MAX_PLAYLIST_BYTES = 512 * 1024
    private const val MAX_STREAM_BYTES = 4 * 1024 * 1024
    private const val MAX_WEB_BYTES = 128 * 1024
    private const val STREAM_WINDOW_MS = 3500L
    private const val PLAYLIST_WINDOW_MS = 2500L
    private const val WEB_WINDOW_MS = 2500L

    private class CancelledProbe : RuntimeException()

    private class ProbeError(message: String, val detail: String = "") : IOException(message)

    private data class OpenResponse(
        val connection: HttpURLConnection,
        val code: Int,
        val finalUrl: String,
        val contentType: String,
        val ttfbMs: Long
    )

    private data class BodyProbe(
        val bytes: Long,
        val seconds: Double,
        val head: ByteArray
    )

    fun test(
        url: String,
        web: Boolean = false,
        shouldStop: () -> Boolean = { Thread.currentThread().isInterrupted }
    ): SpeedTestResult {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return SpeedTestResult(
                ok = false,
                summary = "这个链接不支持网速测试",
                detail = if (web) "网页测速仅支持 HTTP(S) 链接" else "直播源测速仅支持 HTTP(S) 链接，RTSP 实时流无法用下载速度衡量"
            )
        }
        return try {
            if (web) testWeb(trimmed, shouldStop) else testStream(trimmed, shouldStop)
        } catch (e: CancelledProbe) {
            SpeedTestResult(ok = false, summary = "测速已取消")
        } catch (e: ProbeError) {
            SpeedTestResult(ok = false, summary = e.message ?: "测速失败", detail = e.detail)
        } catch (e: SocketTimeoutException) {
            SpeedTestResult(ok = false, summary = "连接超时", detail = "服务器在限定时间内没有响应，请检查链接或当前网络")
        } catch (e: UnknownHostException) {
            SpeedTestResult(ok = false, summary = "无法解析域名", detail = "请检查直播源域名是否正确，或确认设备已联网")
        } catch (e: SSLException) {
            SpeedTestResult(ok = false, summary = "HTTPS 证书校验失败", detail = "请确认直播源地址安全可信")
        } catch (e: MalformedURLException) {
            SpeedTestResult(ok = false, summary = "链接格式不正确", detail = "无法解析这个链接，请检查是否完整")
        } catch (e: IOException) {
            SpeedTestResult(ok = false, summary = "连接失败", detail = e.message?.take(120).orEmpty().ifBlank { "服务器拒绝连接或网络不可达" })
        } catch (e: Exception) {
            SpeedTestResult(ok = false, summary = "测速失败", detail = e.message?.take(120).orEmpty().ifBlank { "未知错误" })
        }
    }

    private fun testWeb(url: String, shouldStop: () -> Boolean): SpeedTestResult {
        val response = openChecked(url, shouldStop)
        val probe = try {
            readBody(response.connection, MAX_WEB_BYTES, WEB_WINDOW_MS, 0, shouldStop)
        } finally {
            response.connection.disconnect()
        }
        val quality = when {
            response.ttfbMs <= 1200 -> 3
            response.ttfbMs <= 2800 -> 2
            else -> 1
        }
        val qualityLabel = qualityLabel(quality)
        return SpeedTestResult(
            ok = true,
            summary = "延迟 ${response.ttfbMs} ms · 网页可访问",
            detail = "网页 · HTTP ${response.code} · 已读取 ${formatBytes(probe.bytes)} · 响应$qualityLabel",
            latencyMs = response.ttfbMs,
            speedBytesPerSec = (probe.bytes / probe.seconds).toLong(),
            downloadedBytes = probe.bytes,
            quality = quality,
            protocolName = "网页"
        )
    }

    private fun testStream(url: String, shouldStop: () -> Boolean): SpeedTestResult {
        val response = openChecked(url, shouldStop)
        val contentType = response.contentType
        if (isHlsHint(url, contentType)) {
            response.connection.disconnect()
            return testHls(url, shouldStop)
        }
        val probe = try {
            readBody(response.connection, MAX_STREAM_BYTES, STREAM_WINDOW_MS, 512, shouldStop)
        } finally {
            response.connection.disconnect()
        }
        if (probe.bytes <= 0L) {
            throw ProbeError("源返回了空内容", "HTTP ${response.code}，服务器没有发送任何数据")
        }
        val headText = String(probe.head, Charsets.UTF_8).trimStart('\uFEFF', ' ', '\t', '\n', '\r')
        if (headText.startsWith("#EXTM3U", ignoreCase = true)) {
            // Some servers use a generic content type for HLS. Re-fetch with the
            // playlist-aware probe so we measure a real media segment.
            return testHls(url, shouldStop)
        }
        val speed = (probe.bytes / probe.seconds).toLong()
        val quality = streamQuality(speed, response.ttfbMs)
        val protocol = guessProtocol(url, contentType)
        return SpeedTestResult(
            ok = true,
            summary = "延迟 ${response.ttfbMs} ms · ${formatSpeed(speed)}",
            detail = "$protocol · 已采样 ${formatBytes(probe.bytes)} · 质量${qualityLabel(quality)}",
            latencyMs = response.ttfbMs,
            speedBytesPerSec = speed,
            downloadedBytes = probe.bytes,
            quality = quality,
            protocolName = protocol
        )
    }

    private fun testHls(url: String, shouldStop: () -> Boolean): SpeedTestResult {
        // 1. Fetch the original playlist (master or media).
        var response = openChecked(url, shouldStop)
        var body = try {
            readBody(response.connection, MAX_PLAYLIST_BYTES, PLAYLIST_WINDOW_MS, MAX_PLAYLIST_BYTES, shouldStop)
        } finally {
            response.connection.disconnect()
        }
        var text = String(body.head, Charsets.UTF_8)
        var pick = HlsInspector.inspect(text, response.finalUrl)
        var totalLatency = response.ttfbMs
        val resolution = pick.resolution

        // 2. If this is a master playlist, fetch the first variant playlist.
        val next = pick.nextPlaylistUrl
        if (!next.isNullOrBlank()) {
            response = openChecked(next, shouldStop)
            body = try {
                readBody(response.connection, MAX_PLAYLIST_BYTES, PLAYLIST_WINDOW_MS, MAX_PLAYLIST_BYTES, shouldStop)
            } finally {
                response.connection.disconnect()
            }
            text = String(body.head, Charsets.UTF_8)
            pick = HlsInspector.inspect(text, response.finalUrl)
            totalLatency += response.ttfbMs
        }

        val segment = pick.segmentUrl
        if (segment.isNullOrBlank()) {
            val looksLikeHls = text.trimStart('\uFEFF', ' ', '\t', '\n', '\r').startsWith("#EXTM3U", ignoreCase = true)
            throw ProbeError(
                if (looksLikeHls) "播放列表里没有找到视频分片" else "返回内容不是有效的 HLS 播放列表",
                "请确认这是可播放的 .m3u8 直播源"
            )
        }

        // 3. Measure the newest media segment, capped at 4 MB / 3.5 seconds.
        response = openChecked(segment, shouldStop)
        val segmentProbe = try {
            readBody(response.connection, MAX_STREAM_BYTES, STREAM_WINDOW_MS, 0, shouldStop)
        } finally {
            response.connection.disconnect()
        }
        if (segmentProbe.bytes <= 0L) {
            throw ProbeError("直播分片返回了空内容", "服务器没有发送视频数据，直播源可能暂时不可用")
        }
        val speed = (segmentProbe.bytes / segmentProbe.seconds).toLong()
        val quality = streamQuality(speed, totalLatency)
        val parts = mutableListOf("HLS")
        if (!resolution.isNullOrBlank()) parts.add(resolution)
        parts.add("分片 ${formatBytes(segmentProbe.bytes)}")
        parts.add("质量${qualityLabel(quality)}")
        return SpeedTestResult(
            ok = true,
            summary = "延迟 $totalLatency ms · ${formatSpeed(speed)}",
            detail = parts.joinToString(" · "),
            latencyMs = totalLatency,
            speedBytesPerSec = speed,
            downloadedBytes = segmentProbe.bytes,
            quality = quality,
            protocolName = "HLS"
        )
    }

    private fun openChecked(url: String, shouldStop: () -> Boolean): OpenResponse {
        if (shouldStop()) throw CancelledProbe()
        val start = System.nanoTime()
        val connection = openFollowing(url)
        val code = connection.responseCode
        val ttfb = elapsedMs(start)
        if (shouldStop()) {
            connection.disconnect()
            throw CancelledProbe()
        }
        if (code !in 200..299) {
            val reason = connection.responseMessage.orEmpty().take(80)
            connection.disconnect()
            throw when (code) {
                401, 403 -> ProbeError("链接被拒绝（HTTP $code）", "可能需要登录或鉴权，也可能是链接已过期")
                404, 410 -> ProbeError("链接不存在（HTTP $code）", "请检查直播源地址是否仍然有效")
                429 -> ProbeError("请求过于频繁（HTTP 429）", "服务器暂时限制了访问，请稍后再测")
                in 500..599 -> ProbeError("源服务器出错（HTTP $code）", reason.ifBlank { "服务器暂时不可用，请稍后再试" })
                else -> ProbeError("服务器返回 HTTP $code", reason.ifBlank { "直播源没有正常响应" })
            }
        }
        val contentType = connection.contentType.orEmpty()
        return OpenResponse(connection, code, connection.url.toString(), contentType, ttfb)
    }

    private fun openFollowing(url: String): HttpURLConnection {
        var current = url
        for (attempt in 0..MAX_REDIRECTS) {
            val connection = URL(current).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.instanceFollowRedirects = false
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.useCaches = false
            connection.setRequestProperty("User-Agent", DEFAULT_USER_AGENT)
            connection.setRequestProperty("Accept", "*/*")
            connection.setRequestProperty("Accept-Encoding", "identity")
            connection.setRequestProperty("Cache-Control", "no-cache")
            connection.connect()
            val code = connection.responseCode
            if (code in 300..399 && code != 304) {
                val location = connection.getHeaderField("Location")
                if (!location.isNullOrBlank()) {
                    connection.disconnect()
                    current = HlsInspector.resolveUrl(current, location)
                    continue
                }
            }
            return connection
        }
        throw ProbeError("重定向次数过多", "链接连续跳转超过 $MAX_REDIRECTS 次")
    }

    private fun readBody(
        connection: HttpURLConnection,
        maxBytes: Int,
        maxWindowMs: Long,
        captureHeadBytes: Int,
        shouldStop: () -> Boolean
    ): BodyProbe {
        val input = connection.inputStream
        val buffer = ByteArray(16 * 1024)
        val head = ByteArrayOutputStream(minOf(captureHeadBytes, 64 * 1024))
        var total = 0L
        var firstByteAt = -1L
        var lastByteAt = -1L
        try {
            while (total < maxBytes.toLong()) {
                if (shouldStop()) throw CancelledProbe()
                if (firstByteAt >= 0 && (System.nanoTime() - firstByteAt) / 1_000_000L >= maxWindowMs) break
                val read = input.read(buffer)
                if (read < 0) break
                if (read == 0) continue
                val now = System.nanoTime()
                if (firstByteAt < 0) firstByteAt = now
                lastByteAt = now
                total += read
                val remainingHead = captureHeadBytes - head.size()
                if (remainingHead > 0) {
                    head.write(buffer, 0, minOf(read, remainingHead))
                }
            }
        } finally {
            runCatching { input.close() }
        }
        if (shouldStop()) throw CancelledProbe()
        val seconds = if (firstByteAt >= 0 && lastByteAt >= firstByteAt) {
            ((lastByteAt - firstByteAt) / 1_000_000_000.0).coerceAtLeast(0.05)
        } else {
            0.05
        }
        return BodyProbe(total, seconds, head.toByteArray())
    }

    private fun elapsedMs(startNanos: Long): Long = (System.nanoTime() - startNanos) / 1_000_000L

    private fun isHlsHint(url: String, contentType: String): Boolean {
        val lowerType = contentType.lowercase(Locale.US)
        val path = url.substringBefore('?').substringBefore('#').lowercase(Locale.US)
        return path.contains(".m3u8") ||
            lowerType.contains("mpegurl") ||
            lowerType.contains("vnd.apple.mpegurl")
    }

    private fun guessProtocol(url: String, contentType: String): String {
        val path = url.substringBefore('?').lowercase(Locale.US)
        val type = contentType.lowercase(Locale.US)
        return when {
            path.contains(".mpd") || type.contains("dash+xml") -> "DASH"
            path.contains(".flv") || type.contains("x-flv") -> "FLV"
            path.contains(".mp4") || path.contains(".m4v") -> "MP4"
            path.contains(".ts") || type.contains("mp2t") -> "TS"
            path.contains(".mkv") || path.contains(".webm") || type.contains("matroska") || type.contains("webm") -> "MKV/WebM"
            else -> "HTTP(S)"
        }
    }

    private fun streamQuality(speedBps: Long, latencyMs: Long): Int {
        val kb = 1024L
        val mb = kb * 1024L
        return when {
            speedBps >= 2 * mb && latencyMs <= 1200 -> 4
            speedBps >= 700 * kb && latencyMs <= 2200 -> 3
            speedBps >= 200 * kb && latencyMs <= 4500 -> 2
            else -> 1
        }
    }

    fun qualityLabel(quality: Int): String = when (quality) {
        4 -> "优秀"
        3 -> "良好"
        2 -> "一般"
        1 -> "较慢"
        else -> "未知"
    }
}
