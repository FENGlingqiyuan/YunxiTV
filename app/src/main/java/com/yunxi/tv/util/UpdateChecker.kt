package com.yunxi.tv.util

/** Pure helpers for the GitHub release update check (JVM-testable). */
data class AvailableUpdate(
    val tagName: String,
    val versionName: String,
    val apkUrl: String
)

object UpdateChecker {
    const val GITHUB_OWNER = "FENGlingqiyuan"
    const val GITHUB_REPO = "YunxiTV"
    const val API_LATEST = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    const val WEB_LATEST = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    const val RELEASES_PAGE = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases"

    fun normalizeVersion(value: String): String =
        value.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+').trim()

    /** Returns negative when a is older, 0 when equal, positive when a is newer. */
    fun compareVersions(a: String, b: String): Int {
        val aa = normalizeVersion(a).split('.').map { it.toIntOrNull() ?: 0 }
        val bb = normalizeVersion(b).split('.').map { it.toIntOrNull() ?: 0 }
        val count = maxOf(aa.size, bb.size)
        for (i in 0 until count) {
            val x = aa.getOrElse(i) { 0 }
            val y = bb.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    fun isNewer(latestTag: String, currentVersion: String): Boolean =
        compareVersions(latestTag, currentVersion) > 0

    fun tagFromReleaseLocation(location: String?): String? {
        if (location.isNullOrBlank()) return null
        val match = Regex("""/releases/tag/([^/?#]+)""").find(location) ?: return null
        return match.groupValues[1].takeIf { it.isNotBlank() }
    }

    fun defaultApkUrl(tag: String): String {
        val clean = normalizeVersion(tag)
        return "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/download/$tag/YunxiTV-$clean-TV.apk"
    }

    fun expandedAssetsUrl(tag: String): String =
        "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/expanded_assets/$tag"

    /** Extract the first APK download link from GitHub's expanded release assets HTML. */
    fun findApkAssetInExpandedHtml(html: String): String? {
        val match = Regex("""href="([^"]*/releases/download/[^"]+?\.apk(?:\?[^"]*)?)""").find(html) ?: return null
        val href = match.groupValues[1].replace("&amp;", "&")
        return if (href.startsWith("http://") || href.startsWith("https://")) href else "https://github.com$href"
    }

    /**
     * Minimal parser for GitHub's releases/latest JSON. It deliberately does
     * not depend on org.json so version parsing can be JVM unit-tested.
     */
    fun parseLatestJson(json: String): AvailableUpdate? {
        val tag = Regex(""""tag_name"\s*:\s*"([^"]+)"""").find(json)?.groupValues?.get(1) ?: return null
        val version = normalizeVersion(tag)
        if (version.isBlank()) return null
        val urls = Regex(""""browser_download_url"\s*:\s*"([^"]+)"""").findAll(json)
            .map { it.groupValues[1].replace("\\/", "/") }
            .toList()
        val apk = urls.firstOrNull { it.endsWith(".apk", ignoreCase = true) && it.contains("-TV.apk", ignoreCase = true) }
            ?: urls.firstOrNull { it.endsWith(".apk", ignoreCase = true) }
            ?: defaultApkUrl(tag)
        return AvailableUpdate(tagName = tag, versionName = version, apkUrl = apk)
    }
}
