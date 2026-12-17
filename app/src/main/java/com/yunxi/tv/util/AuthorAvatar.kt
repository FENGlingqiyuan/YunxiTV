package com.yunxi.tv.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Public profile details shown in the settings footer. */
object AuthorInfo {
    const val NAME = "jini"
    const val BILIBILI_MID = "1496928901"
    const val BILIBILI_SPACE_URL = "https://m.bilibili.com/space/1496928901"
    const val QQ_GROUP = "1138144861"
    const val DISCORD_URL = "https://discord.gg/Qv9WNzg3t"
    const val AVATAR_CACHE_NAME = "author_avatar.img"
}

/**
 * Fetches the avatar of the Bilibili space owner at app start and caches the
 * bitmap locally. Network calls must run on a background thread. A successful
 * download replaces the cache atomically; failures keep the previous avatar.
 */
object AuthorAvatarLoader {
    private const val TAG = "YunxiAvatar"
    private const val MAX_IMAGE_BYTES = 4 * 1024 * 1024
    private const val MAX_TEXT_BYTES = 1_500_000
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 12; Pixel 6) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    private val FACE_REGEX = Regex(
        """(?:https?:)?//i\d\.hdslb\.com/bfs/face/[0-9A-Za-z]+\.(?:jpg|jpeg|png|webp|gif)""",
        RegexOption.IGNORE_CASE
    )

    fun loadCachedBitmap(context: Context): Bitmap? = runCatching {
        val file = File(context.filesDir, AuthorInfo.AVATAR_CACHE_NAME)
        if (!file.exists() || file.length() <= 0L) return null
        val bytes = file.readBytes()
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()

    /** Blocking network call; returns the freshly downloaded avatar on success. */
    fun fetchAndCacheAvatar(context: Context): Bitmap? {
        val avatarUrl = resolveAvatarUrl() ?: run {
            Log.w(TAG, "Unable to locate Bilibili avatar URL")
            return null
        }
        val bytes = download(avatarUrl, "https://www.bilibili.com/", MAX_IMAGE_BYTES) ?: run {
            Log.w(TAG, "Unable to download avatar image")
            return null
        }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: run {
            Log.w(TAG, "Downloaded avatar is not a decodable image")
            return null
        }
        runCatching {
            val dir = context.filesDir
            val temp = File(dir, AuthorInfo.AVATAR_CACHE_NAME + ".tmp")
            val target = File(dir, AuthorInfo.AVATAR_CACHE_NAME)
            temp.writeBytes(bytes)
            if (!temp.renameTo(target)) {
                target.writeBytes(bytes)
                temp.delete()
            }
            Log.d(TAG, "Avatar updated (${bytes.size} bytes) from $avatarUrl")
        }.onFailure { Log.w(TAG, "Unable to cache avatar", it) }
        return bitmap
    }

    private fun resolveAvatarUrl(): String? {
        val mid = AuthorInfo.BILIBILI_MID
        val cardApi = "https://api.bilibili.com/x/web-interface/card?mid=$mid&photo=true"
        fetchText(cardApi, "https://space.bilibili.com/$mid")?.let { body ->
            parseCardFace(body)?.let { return it }
        }
        // Fallback: the mobile/desktop space HTML contains the current face URL.
        for (page in listOf("https://m.bilibili.com/space/$mid", "https://space.bilibili.com/$mid")) {
            fetchText(page, "https://www.bilibili.com/")?.let { html ->
                extractFaceFromHtml(html)?.let { return it }
            }
        }
        return null
    }

    private fun parseCardFace(body: String): String? = runCatching {
        val root = JSONObject(body)
        if (root.optInt("code", -1) != 0) return null
        val data = root.optJSONObject("data") ?: return null
        val card = data.optJSONObject("card")
        normalizeAvatarUrl(card?.optString("face")?.takeIf { it.isNotBlank() } ?: data.optString("face"))
    }.getOrNull()

    private fun extractFaceFromHtml(html: String): String? =
        FACE_REGEX.find(html)?.value?.let { normalizeAvatarUrl(it) }

    private fun normalizeAvatarUrl(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        var url = raw.trim().replace("\\/", "/")
        if (url.startsWith("//")) url = "https:$url"
        return url.takeIf { it.startsWith("https://") || it.startsWith("http://") }
    }

    private fun fetchText(url: String, referer: String): String? = runCatching {
        val bytes = download(url, referer, MAX_TEXT_BYTES) ?: return null
        bytes.toString(Charsets.UTF_8)
    }.getOrNull()

    private fun download(url: String, referer: String, maxBytes: Int): ByteArray? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 8000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Referer", referer)
                setRequestProperty("Accept", "application/json,text/html,image/avif,image/webp,image/*,*/*;q=0.8")
                setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.7")
            }
            if (connection.responseCode !in 200..299) return null
            if (connection.contentLengthLong > maxBytes) return null
            connection.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > maxBytes) return null
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Avatar request failed: ${t.javaClass.simpleName}")
            null
        } finally {
            connection?.disconnect()
        }
    }
}
