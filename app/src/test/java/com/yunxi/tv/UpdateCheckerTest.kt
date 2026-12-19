package com.yunxi.tv

import com.yunxi.tv.util.UpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {
    @Test
    fun versionComparisonHandlesTagsSuffixesAndMissingParts() {
        assertTrue(UpdateChecker.isNewer("v1.17.0", "1.16.0"))
        assertTrue(UpdateChecker.isNewer("v1.10.0", "1.9.9"))
        assertFalse(UpdateChecker.isNewer("v1.17.0", "1.17.0-debug"))
        assertFalse(UpdateChecker.isNewer("v1.16.0", "1.16.0"))
        assertEquals(0, UpdateChecker.compareVersions("v1.17", "1.17.0"))
        assertEquals("1.17.0", UpdateChecker.normalizeVersion("v1.17.0-debug"))
    }

    @Test
    fun parsesRedirectTagAndExpandedAssetUrl() {
        assertEquals(
            "v1.17.0",
            UpdateChecker.tagFromReleaseLocation("https://github.com/FENGlingqiyuan/YunxiTV/releases/tag/v1.17.0")
        )
        assertEquals(
            "https://github.com/FENGlingqiyuan/YunxiTV/releases/download/v1.17.0/YunxiTV-1.17.0-TV.apk",
            UpdateChecker.findApkAssetInExpandedHtml(
                """<a href="/FENGlingqiyuan/YunxiTV/releases/download/v1.17.0/YunxiTV-1.17.0-TV.apk">apk</a>"""
            )
        )
        assertEquals(
            "https://github.com/FENGlingqiyuan/YunxiTV/releases/download/v1.17.0/YunxiTV-1.17.0-TV.apk",
            UpdateChecker.defaultApkUrl("v1.17.0")
        )
    }

    @Test
    fun parsesLatestReleaseJsonAndPrefersTvApkAsset() {
        val json = """
            {
              "tag_name": "v1.17.0",
              "assets": [
                {"name":"source.zip","browser_download_url":"https://github.com/FENGlingqiyuan/YunxiTV/releases/download/v1.17.0/source.zip"},
                {"name":"YunxiTV-1.17.0-TV.apk","browser_download_url":"https://github.com/FENGlingqiyuan/YunxiTV/releases/download/v1.17.0/YunxiTV-1.17.0-TV.apk"}
              ]
            }
        """.trimIndent()
        val parsed = UpdateChecker.parseLatestJson(json)
        assertNotNull(parsed)
        assertEquals("v1.17.0", parsed!!.tagName)
        assertEquals("1.17.0", parsed.versionName)
        assertTrue(parsed.apkUrl.endsWith("/YunxiTV-1.17.0-TV.apk"))
    }
}
