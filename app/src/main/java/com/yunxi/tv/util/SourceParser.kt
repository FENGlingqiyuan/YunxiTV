package com.yunxi.tv.util

import com.yunxi.tv.model.ChannelKind
import java.net.URLDecoder
import java.util.Locale

data class ParsedSource(
    val name: String,
    val url: String,
    val group: String? = null
)

data class SourceParseResult(
    val items: List<ParsedSource>,
    val errors: List<String>
)

data class MixedParsedSource(
    val name: String,
    val url: String,
    val kind: ChannelKind,
    val group: String? = null
)

data class MixedParseResult(
    val items: List<MixedParsedSource>,
    val errors: List<String>
)

data class VideoFolderEntry(val name: String, val folder: String)

data class VideoParseResult(
    val entries: List<VideoFolderEntry>,
    val errors: List<String>
)

/**
 * Parses the user-facing bulk format:
 *
 *   频道名 链接
 *   频道名 | 链接
 *
 * It also accepts ordinary and extended M3U content (EXTINF + URL). The parser is
 * deliberately independent from Android so every edge case can be unit tested.
 */
object SourceParser {
    // Match any scheme here; validateUrl() is responsible for giving a useful
    // message for unsupported schemes (e.g. rtmp:// or ftp://).
    private val ANY_URL = Regex("(?i)[a-zA-Z][a-zA-Z0-9+.-]*://[^\\s<>\"']+")
    private val SCHEME = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*)://")
    private val TRAILING_PUNCTUATION = charArrayOf('，', '。', '；', ';', ',', '）', ')', '】', ']', '>', '、')
    private val VIDEO_PATH_TRAILING = charArrayOf('"', '\'', '，', '。', '；', ';', ',', '）', ')', '】', ']')

    fun parseLive(input: String): SourceParseResult = parse(input, web = false)

    fun parseWeb(input: String): SourceParseResult = parse(input, web = true)

    private val MEDIA_EXTENSIONS = setOf(
        "m3u8", "m3u", "flv", "ts", "mpd", "mp4", "webm", "mkv",
        "m4v", "mov", "aac", "mp3", "ogg", "wav", "m4s"
    )

    /**
     * Decide whether a link in the unified editor is a live source or a webpage.
     * Media extensions and non-HTTP stream schemes are live; ordinary http(s)
     * URLs default to webpage. A missing scheme is left to validateUrl() to
     * report; it is classified as web so that message is friendly.
     */
    fun classifyKind(url: String): ChannelKind {
        val scheme = schemeOf(url)?.lowercase(Locale.US) ?: return ChannelKind.WEB
        if (scheme != "http" && scheme != "https") return ChannelKind.LIVE
        val clean = url.trim()
            .substringBefore('#')
            .substringBefore('?')
            .lowercase(Locale.US)
        val filename = clean.substringAfterLast('/', "")
        val ext = if (filename.contains('.')) filename.substringAfterLast('.') else ""
        if (ext in MEDIA_EXTENSIONS || clean.contains("tsfile")) return ChannelKind.LIVE
        return ChannelKind.WEB
    }

    /**
     * Unified import: each plain line is "频道名 链接" and its kind is detected
     * per line. M3U input is treated as a live playlist.
     */
    fun parseMixed(input: String): MixedParseResult {
        val normalized = input.replace("\r\n", "\n").replace('\r', '\n')
        val trimmedStart = normalized.trimStart('\uFEFF', ' ', '\t', '\n')
        val isM3u = trimmedStart.startsWith("#EXTM3U", ignoreCase = true) ||
            normalized.contains("#EXTINF", ignoreCase = true)
        if (isM3u) {
            val playlist = parseM3u(normalized, web = false)
            return MixedParseResult(
                playlist.items.map { MixedParsedSource(it.name, it.url, ChannelKind.LIVE, it.group) },
                playlist.errors
            )
        }
        val items = mutableListOf<MixedParsedSource>()
        val errors = mutableListOf<String>()
        normalized.split('\n').forEachIndexed { index, raw ->
            val line = raw.trim().trimStart('\uFEFF').trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEachIndexed
            val match = ANY_URL.find(line)
            if (match == null) {
                errors.add("第 ${index + 1} 行：没有找到链接，请按“频道名 链接”填写")
                return@forEachIndexed
            }
            val url = cleanUrl(match.value)
            val kind = classifyKind(url)
            val before = line.substring(0, match.range.first).trim().trim('|', '｜', ',', '，').trim()
            val name = before.ifBlank { deriveName(url, kind == ChannelKind.WEB) }
            val problem = validateUrl(url, kind == ChannelKind.WEB)
            if (problem != null) {
                errors.add("第 ${index + 1} 行：$problem")
            } else {
                items.add(MixedParsedSource(name.take(80), url, kind))
            }
        }
        return MixedParseResult(items, errors)
    }

    private fun parse(input: String, web: Boolean): SourceParseResult {
        val normalized = input.replace("\r\n", "\n").replace('\r', '\n')
        val trimmedStart = normalized.trimStart('\uFEFF', ' ', '\t', '\n')
        val isM3u = trimmedStart.startsWith("#EXTM3U", ignoreCase = true) ||
            normalized.contains("#EXTINF", ignoreCase = true)
        return if (isM3u) parseM3u(normalized, web) else parsePlain(normalized, web)
    }

    private fun parsePlain(input: String, web: Boolean): SourceParseResult {
        val items = mutableListOf<ParsedSource>()
        val errors = mutableListOf<String>()
        input.split('\n').forEachIndexed { index, raw ->
            val line = raw.trim().trimStart('\uFEFF').trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEachIndexed
            val match = ANY_URL.find(line)
            if (match == null) {
                errors.add("第 ${index + 1} 行：没有找到链接，请按“频道名 链接”填写")
                return@forEachIndexed
            }
            val url = cleanUrl(match.value)
            val before = line.substring(0, match.range.first).trim().trim('|', '｜', ',', '，').trim()
            val name = before.ifBlank { deriveName(url, web) }
            val problem = validateUrl(url, web)
            if (problem != null) {
                errors.add("第 ${index + 1} 行：$problem")
            } else {
                items.add(ParsedSource(name.take(80), url))
            }
        }
        return SourceParseResult(items, errors)
    }

    private fun parseM3u(input: String, web: Boolean): SourceParseResult {
        val items = mutableListOf<ParsedSource>()
        val errors = mutableListOf<String>()
        var pendingName = ""
        var pendingGroup: String? = null
        var pendingLine = 0

        input.split('\n').forEachIndexed { index, raw ->
            val line = raw.trim().trimStart('\uFEFF').trim()
            if (line.isEmpty()) return@forEachIndexed
            if (line.startsWith("#EXTINF", ignoreCase = true)) {
                if (pendingLine > 0) {
                    errors.add("第 $pendingLine 行：频道信息后缺少链接，已忽略")
                }
                pendingLine = index + 1
                val comma = line.indexOf(',')
                val attrs = if (comma >= 0) line.substring(0, comma) else line
                val trailingName = if (comma >= 0) line.substring(comma + 1).trim() else ""
                val tvgName = Regex("tvg-name=\"([^\"]*)\"", RegexOption.IGNORE_CASE)
                    .find(attrs)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                pendingName = trailingName.ifBlank { tvgName }
                pendingGroup = Regex("group-title=\"([^\"]*)\"", RegexOption.IGNORE_CASE)
                    .find(attrs)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
                return@forEachIndexed
            }
            if (line.startsWith("#")) return@forEachIndexed

            val match = ANY_URL.find(line)
            val url = cleanUrl(match?.value ?: line)
            val before = if (match != null) {
                line.substring(0, match.range.first).trim().trim('|', '｜', ',', '，').trim()
            } else {
                ""
            }
            val name = pendingName.ifBlank { before }.ifBlank { deriveName(url, web) }
            val sourceLine = if (pendingLine > 0) pendingLine else index + 1
            val problem = validateUrl(url, web)
            if (problem != null) {
                errors.add("第 $sourceLine 行：$problem")
            } else {
                items.add(ParsedSource(name.take(80), url, pendingGroup))
            }
            pendingName = ""
            pendingGroup = null
            pendingLine = 0
        }
        if (pendingLine > 0) {
            errors.add("第 $pendingLine 行：频道信息后缺少链接，已忽略")
        }
        return SourceParseResult(items, errors)
    }

    private fun cleanUrl(raw: String): String {
        var value = raw.trim()
        while (value.isNotEmpty() && value.last() in TRAILING_PUNCTUATION) {
            value = value.dropLast(1)
        }
        return value
    }

    fun schemeOf(url: String): String? = SCHEME.find(url.trim())?.groupValues?.getOrNull(1)?.lowercase(Locale.US)

    private fun validateUrl(url: String, web: Boolean): String? {
        val scheme = schemeOf(url)
            ?: return "链接格式不正确，需要以 http(s):// 开头"
        if (url.substringAfter("://").isBlank()) return "链接不完整"
        val allowed = if (web) setOf("http", "https") else setOf("http", "https", "rtsp", "rtmps")
        if (scheme in allowed) return null
        return if (web) {
            "网页仅支持 http:// 或 https:// 链接"
        } else {
            when (scheme) {
                "rtmp", "udp", "rtp", "file" ->
                    "当前播放内核不支持 $scheme://，请使用 HTTP(S) 或 RTSP 直播链接"
                else -> "不支持的直播源协议 $scheme://，请使用 HTTP(S) 或 RTSP 链接"
            }
        }
    }

    fun deriveName(url: String, web: Boolean): String {
        val withoutTail = url.substringBefore('#').substringBefore('?')
        val afterScheme = withoutTail.substringAfter("://", "")
        val host = afterScheme.substringBefore('/')
        val path = afterScheme.substringAfter('/', "")
        val rawPart = if (web) host else if (path.isNotBlank()) path.trimEnd('/').substringAfterLast('/') else host
        val decoded = runCatching { URLDecoder.decode(rawPart, "UTF-8") }.getOrDefault(rawPart)
        val withoutExtension = if (decoded.contains('.') && !decoded.endsWith('.')) {
            decoded.substringBeforeLast('.')
        } else {
            decoded
        }
        var clean = withoutExtension.replace(Regex("[_+]+"), " ").trim()
        if (clean.equals("index", ignoreCase = true) || clean.isBlank()) clean = host
        return clean.ifBlank { if (web) "未命名网页" else "未命名频道" }.take(40)
    }

    fun inferGroupTitle(text: String): String? {
        return Regex("group-title=\"([^\"]+)\"", RegexOption.IGNORE_CASE)
            .findAll(text)
            .map { it.groupValues[1].trim() }
            .firstOrNull { it.isNotBlank() }
    }

    /**
     * Video-folder lines use the same name-then-value shape, but the value is a
     * folder, so any spaces in the folder path are kept.
     */
    fun parseVideoFolders(input: String): VideoParseResult {
        val entries = mutableListOf<VideoFolderEntry>()
        val errors = mutableListOf<String>()
        input.replace("\r\n", "\n").replace('\r', '\n').split('\n').forEachIndexed { index, raw ->
            val line = raw.trim().trimStart('\uFEFF').trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEachIndexed
            val splitAt = line.indexOfFirst { it.isWhitespace() || it == '|' || it == '｜' }
            if (splitAt <= 0) {
                errors.add("第 ${index + 1} 行：请按“分区名 文件夹路径”填写，中间用空格分隔")
                return@forEachIndexed
            }
            val name = line.substring(0, splitAt).trim()
            var folder = line.substring(splitAt + 1).trim().trimStart('|', '｜').trim()
            while (folder.isNotEmpty() && folder.last() in VIDEO_PATH_TRAILING) {
                folder = folder.dropLast(1)
            }
            if (folder.startsWith("\"") && folder.endsWith("\"")) {
                folder = folder.substring(1, folder.length - 1).trim()
            }
            if (folder.isEmpty()) {
                errors.add("第 ${index + 1} 行：缺少文件夹路径")
                return@forEachIndexed
            }
            val normalized = normalizeFolderSpec(folder)
            if (normalized == null) {
                errors.add("第 ${index + 1} 行：文件夹路径应以 / 开头，或通过“选择文件夹”填入")
                return@forEachIndexed
            }
            val entry = VideoFolderEntry(name.take(40), normalized)
            val oldIndex = entries.indexOfFirst { it.name.equals(entry.name, ignoreCase = true) }
            if (oldIndex >= 0) entries.removeAt(oldIndex)
            entries.add(entry)
        }
        return VideoParseResult(entries, errors)
    }

    fun normalizeFolderSpec(folder: String): String? {
        val value = folder.trim()
        if (value.isEmpty()) return null
        return when {
            value.startsWith("content://", ignoreCase = true) -> value
            value.startsWith("file://", ignoreCase = true) -> value
            value.startsWith("/") -> value.trimEnd('/').ifEmpty { "/" }
            value.startsWith("storage/", ignoreCase = true) -> "/${value.trimEnd('/')}"
            else -> null
        }
    }
}
