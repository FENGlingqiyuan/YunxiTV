package com.yunxi.tv.util

import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Small GitHub release client made from HttpURLConnection: no extra dependency,
 * and a non-API fallback in case GitHub's anonymous API rate limit is hit.
 */
object UpdateClient {
    private const val TAG = "YunxiUpdate"
    private const val USER_AGENT = "YunxiTV-Update"

    fun fetchLatest(): AvailableUpdate? {
        try {
            val json = fetchText(
                UpdateChecker.API_LATEST,
                mapOf("Accept" to "application/vnd.github+json")
            )
            val parsed = json?.let { UpdateChecker.parseLatestJson(it) }
            if (parsed != null) {
                Log.i(TAG, "api latest=${parsed.tagName} apk=${parsed.apkUrl}")
                return parsed
            }
        } catch (t: Throwable) {
            Log.w(TAG, "api check failed", t)
        }
        return try {
            val location = fetchLatestLocation()
            val tag = UpdateChecker.tagFromReleaseLocation(location)
            if (tag == null) {
                Log.w(TAG, "could not resolve latest release tag (location=$location)")
                null
            } else {
                val html = fetchText(
                    UpdateChecker.expandedAssetsUrl(tag),
                    mapOf("Accept" to "text/html")
                )
                val apk = html?.let { UpdateChecker.findApkAssetInExpandedHtml(it) }
                    ?: UpdateChecker.defaultApkUrl(tag)
                val version = UpdateChecker.normalizeVersion(tag)
                Log.i(TAG, "html latest=$tag apk=$apk")
                AvailableUpdate(tagName = tag, versionName = version, apkUrl = apk)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "html check failed", t)
            null
        }
    }

    private fun open(url: String, headers: Map<String, String>, followRedirects: Boolean): HttpURLConnection {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = followRedirects
        connection.connectTimeout = 15000
        connection.readTimeout = 20000
        connection.setRequestProperty("User-Agent", USER_AGENT)
        for ((key, value) in headers) connection.setRequestProperty(key, value)
        return connection
    }

    private fun fetchText(url: String, headers: Map<String, String>): String? {
        val connection = open(url, headers, true)
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                Log.w(TAG, "GET $url -> HTTP $code")
                return null
            }
            val text = StringBuilder()
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val buffer = CharArray(4096)
                while (true) {
                    val n = reader.read(buffer)
                    if (n < 0) break
                    text.append(buffer, 0, n)
                    if (text.length > 1_200_000) break
                }
            }
            return text.toString()
        } finally {
            connection.disconnect()
        }
    }

    private fun fetchLatestLocation(): String? {
        val connection = open(UpdateChecker.WEB_LATEST, mapOf("Accept" to "text/html"), false)
        try {
            val code = connection.responseCode
            Log.i(TAG, "GET releases/latest -> HTTP $code")
            return connection.getHeaderField("Location")
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Downloads the APK to a caller-owned file. Throws IOException on HTTP or
     * file errors, and when [isCancelled] becomes true between chunks.
     */
    fun downloadApk(
        url: String,
        destination: File,
        onProgress: (downloaded: Long, total: Long) -> Unit,
        isCancelled: () -> Boolean
    ): File {
        destination.parentFile?.mkdirs()
        val part = File(destination.parentFile, destination.name + ".part")
        part.delete()
        var connection: HttpURLConnection? = null
        try {
            connection = open(url, mapOf("Accept" to "application/octet-stream"), true)
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("GitHub 返回 HTTP $code")
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: -1L
            var downloaded = 0L
            var lastReported = -1L
            connection.inputStream.use { input ->
                FileOutputStream(part).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        if (isCancelled()) throw IOException("下载已取消")
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        downloaded += n
                        if (downloaded - lastReported >= 128 * 1024) {
                            lastReported = downloaded
                            onProgress(downloaded, total)
                        }
                    }
                    output.flush()
                }
            }
            onProgress(downloaded, total)
            if (total > 0 && downloaded != total) throw IOException("下载不完整（$downloaded / $total 字节）")
            if (downloaded < 100_000) throw IOException("下载的文件太小，不是有效的 APK")
            val magic = part.inputStream().use { input ->
                val bytes = ByteArray(2)
                val n = input.read(bytes)
                if (n == 2) bytes else null
            }
            if (magic == null || magic[0] != 'P'.code.toByte() || magic[1] != 'K'.code.toByte()) {
                throw IOException("下载的文件不是有效的 APK")
            }
            if (destination.exists()) destination.delete()
            if (!part.renameTo(destination)) {
                part.copyTo(destination, overwrite = true)
                part.delete()
            }
            return destination
        } catch (t: Throwable) {
            part.delete()
            throw t
        } finally {
            connection?.disconnect()
        }
    }
}
