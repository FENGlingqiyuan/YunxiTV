package com.yunxi.tv.util

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.yunxi.tv.model.LocalVideo
import java.io.File
import java.util.Locale

data class ScanResult(
    val videos: List<LocalVideo>,
    val error: String? = null,
    val truncated: Boolean = false
)

/**
 * Enumerates videos from either a SAF tree URI (preferred, no broad permission
 * required) or a plain filesystem folder. Scanning recurses into subfolders.
 */
object MediaScanner {
    private val VIDEO_EXTENSIONS = setOf(
        "mp4", "m4v", "mkv", "webm", "mov", "ts", "m2ts", "mts", "flv",
        "avi", "wmv", "mpg", "mpeg", "3gp", "3g2", "ogv", "rmvb", "rm", "asf",
        "m3u8", "mpd"
    )
    private const val MAX_DEPTH = 8
    private const val MAX_FILES = 2000

    fun scan(context: Context, folderSpec: String): ScanResult {
        val spec = folderSpec.trim()
        if (spec.isEmpty()) return ScanResult(emptyList(), "还没有设置视频文件夹")
        return if (spec.startsWith("content://", ignoreCase = true)) {
            scanTree(context, spec)
        } else {
            scanFilesystem(spec)
        }
    }

    private fun scanFilesystem(spec: String): ScanResult {
        val file = when {
            spec.startsWith("file://", ignoreCase = true) ->
                runCatching { File(Uri.parse(spec).path ?: "") }.getOrNull()
            else -> File(spec)
        } ?: return ScanResult(emptyList(), "文件夹路径格式不正确")
        if (!file.exists()) return ScanResult(emptyList(), "找不到这个文件夹：${file.absolutePath}\n请检查路径，或改用“选择文件夹”。")
        if (!file.isDirectory) return ScanResult(emptyList(), "这个路径不是文件夹：${file.absolutePath}")
        if (!file.canRead()) {
            return ScanResult(
                emptyList(),
                "无法读取这个文件夹。请点击“授权读取设备文件”后重试，或改用“选择文件夹”。"
            )
        }
        val videos = mutableListOf<LocalVideo>()
        val visitedDirs = mutableSetOf<String>()
        var truncated = false
        try {
            fun walk(dir: File, depth: Int) {
                if (depth > MAX_DEPTH) return
                val canonical = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
                if (!visitedDirs.add(canonical) || visitedDirs.size > 5000) return
                val children = dir.listFiles() ?: return
                for (child in children) {
                    if (videos.size >= MAX_FILES) {
                        truncated = true
                        return
                    }
                    if (child.name.startsWith(".")) continue
                    if (child.isDirectory) {
                        walk(child, depth + 1)
                    } else if (child.isFile && isVideoFile(child.name, null)) {
                        videos.add(
                            LocalVideo(
                                name = child.name,
                                uriString = Uri.fromFile(child).toString(),
                                sizeBytes = child.length()
                            )
                        )
                    }
                }
            }
            walk(file, 0)
        } catch (t: SecurityException) {
            return ScanResult(emptyList(), "系统拒绝了文件夹访问权限，请改用“选择文件夹”重新授权。")
        } catch (t: Throwable) {
            return ScanResult(emptyList(), "扫描文件夹时出错：${t.message ?: "未知错误"}")
        }
        sortVideos(videos)
        return ScanResult(videos, truncated = truncated)
    }

    private fun scanTree(context: Context, spec: String): ScanResult {
        val treeUri = Uri.parse(spec)
        val resolver = context.contentResolver
        val videos = mutableListOf<LocalVideo>()
        val visited = mutableSetOf<String>()
        var truncated = false
        try {
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            fun walk(parentDocId: String, depth: Int) {
                if (depth > MAX_DEPTH || !visited.add(parentDocId)) return
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
                val projection = arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE
                )
                val cursor = resolver.query(childrenUri, projection, null, null, null)
                    ?: throw SecurityException("No access to document tree")
                cursor.use { c ->
                    while (c.moveToNext()) {
                        if (videos.size >= MAX_FILES) {
                            truncated = true
                            return
                        }
                        val docId = c.getString(0) ?: continue
                        val name = c.getString(1) ?: "未命名视频"
                        val mime = c.getString(2)
                        if (name.startsWith(".")) continue
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (depth < MAX_DEPTH) walk(docId, depth + 1)
                        } else if (isVideoFile(name, mime)) {
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            videos.add(LocalVideo(name, docUri.toString()))
                        }
                    }
                }
            }
            walk(rootDocId, 0)
        } catch (t: SecurityException) {
            return ScanResult(emptyList(), "没有这个文件夹的长期访问权限，请点击“重新选择文件夹”重新授权。")
        } catch (t: Throwable) {
            return ScanResult(emptyList(), "扫描文件夹时出错：${t.message ?: "未知错误"}")
        }
        sortVideos(videos)
        return ScanResult(videos, truncated = truncated)
    }

    private fun sortVideos(videos: MutableList<LocalVideo>) {
        videos.sortWith(
            compareBy<LocalVideo> { it.name.lowercase(Locale.getDefault()) }
                .thenBy { it.uriString }
        )
    }

    fun isVideoFile(name: String, mime: String?): Boolean {
        if (!mime.isNullOrBlank()) {
            if (mime.startsWith("video/", ignoreCase = true)) return true
            // HLS playlists are often reported as application/vnd.apple.mpegurl.
            if (mime.contains("mpegurl", ignoreCase = true) && name.endsWith(".m3u8", true)) return true
            if (mime.contains("dash+xml", ignoreCase = true) && name.endsWith(".mpd", true)) return true
        }
        val extension = name.substringAfterLast('.', "").lowercase(Locale.US)
        return extension in VIDEO_EXTENSIONS
    }
}
