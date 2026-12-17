package com.yunxi.tv

import com.yunxi.tv.util.HlsInspector
import com.yunxi.tv.util.SourceParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceParserTest {
    @Test
    fun parsesPlainNameAndUrlLines() {
        val result = SourceParser.parseLive(
            "辽宁卫视 https://example.com/live/ln.m3u8\n" +
                "CCTV 1 | http://example.com/cctv1.m3u8\n" +
                "News Channel, https://example.com/news.php?id=1\n"
        )
        assertTrue(result.errors.toString(), result.errors.isEmpty())
        assertEquals(3, result.items.size)
        assertEquals("辽宁卫视", result.items[0].name)
        assertEquals("CCTV 1", result.items[1].name)
        assertEquals("News Channel", result.items[2].name)
        assertEquals("https://example.com/news.php?id=1", result.items[2].url)
    }

    @Test
    fun urlOnlyLineGetsDerivedName() {
        val result = SourceParser.parseLive("https://cdn.example.com/live/Shanghai_Night.m3u8?token=abc")
        assertEquals(1, result.items.size)
        assertEquals("Shanghai Night", result.items[0].name)
    }

    @Test
    fun badLineIsReportedAndDoesNotDisappearSilently() {
        val result = SourceParser.parseLive(
            "Good https://example.com/good.m3u8\n" +
                "Missing link here\n" +
                "Bad rtmp://example.com/live/stream\n"
        )
        assertEquals(1, result.items.size)
        assertEquals(2, result.errors.size)
        assertTrue(result.errors[0].contains("第 2 行"))
        assertTrue(result.errors[1].contains("不支持 rtmp"))
    }

    @Test
    fun parsesExtendedM3uAndKeepsNamesWithSpaces() {
        val m3u = """
            #EXTM3U
            #EXTINF:-1 tvg-name="CCTV1" group-title="央视",CCTV-1 综合
            https://example.com/cctv1.m3u8
            #EXTINF:-1 group-title="卫视",浙江卫视
            #EXTVLCOPT:http-user-agent=Demo
            https://example.com/zhejiang.m3u8
            #EXTINF:-1,缺少链接的频道
        """.trimIndent()
        val result = SourceParser.parseLive(m3u)
        assertEquals(2, result.items.size)
        assertEquals("CCTV-1 综合", result.items[0].name)
        assertEquals("央视", result.items[0].group)
        assertEquals("浙江卫视", result.items[1].name)
        assertEquals("卫视", result.items[1].group)
        assertEquals(1, result.errors.size)
        assertTrue(result.errors[0].contains("缺少链接"))
        assertEquals("央视", SourceParser.inferGroupTitle(m3u))
    }

    @Test
    fun webSourcesRejectNonHttpSchemes() {
        val result = SourceParser.parseWeb(
            "页面一 https://example.com/one\n" +
                "页面二 ftp://example.com/two\n" +
                "Local file:///sdcard/a.html\n"
        )
        assertEquals(1, result.items.size)
        assertEquals(2, result.errors.size)
        assertEquals("网页仅支持 http:// 或 https:// 链接", result.errors[0].substringAfter("："))
    }

    @Test
    fun parsesVideoFolderLinesWithSpacesAndPipe() {
        val result = SourceParser.parseVideoFolders(
            "电影 /storage/emulated/0/My Movies\n" +
                "纪录片 | /storage/emulated/0/Documents/纪录片\n" +
                "本地集合 content://com.android.externalstorage.documents/tree/primary%3AMovies\n" +
                "没有路径\n"
        )
        assertEquals(3, result.entries.size)
        assertEquals("电影", result.entries[0].name)
        assertEquals("/storage/emulated/0/My Movies", result.entries[0].folder)
        assertEquals("/storage/emulated/0/Documents/纪录片", result.entries[1].folder)
        assertEquals("content://com.android.externalstorage.documents/tree/primary%3AMovies", result.entries[2].folder)
        assertEquals(1, result.errors.size)
    }

    @Test
    fun videoFolderParserNormalizesStoragePrefixAndRejectsRelativePath() {
        val result = SourceParser.parseVideoFolders(
            "相对路径 Movies/Demo\n" +
                "正常 storage/emulated/0/Movies\n"
        )
        assertEquals(1, result.entries.size)
        assertEquals("/storage/emulated/0/Movies", result.entries[0].folder)
        assertEquals(1, result.errors.size)
    }

    @Test
    fun hlsInspectorHandlesMasterAndMediaPlaylists() {
        val master = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=2500000,RESOLUTION=1280x720
            720p/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=900000,RESOLUTION=640x360
            360p/index.m3u8
        """.trimIndent()
        val masterPick = HlsInspector.inspect(master, "https://cdn.example.com/live/master.m3u8")
        assertNotNull(masterPick.nextPlaylistUrl)
        assertEquals("https://cdn.example.com/live/720p/index.m3u8", masterPick.nextPlaylistUrl)
        assertEquals("720P", masterPick.resolution)
        assertNull(masterPick.segmentUrl)

        val media = """
            #EXTM3U
            #EXT-X-TARGETDURATION:4
            #EXTINF:4.0,
            seg1.ts
            #EXTINF:4.0,
            seg2.ts
        """.trimIndent()
        val mediaPick = HlsInspector.inspect(media, "https://cdn.example.com/live/720p/index.m3u8")
        assertEquals("https://cdn.example.com/live/720p/seg2.ts", mediaPick.segmentUrl)
        assertNull(mediaPick.nextPlaylistUrl)
    }

    @Test
    fun hlsInspectorRejectsOrdinaryTextAndHandlesAbsoluteSegment() {
        assertTrue(HlsInspector.inspect("hello world", "https://example.com/").segmentUrl == null)
        val pick = HlsInspector.inspect(
            "#EXTM3U\n#EXTINF:2,\nhttps://other.example.com/part.ts",
            "https://example.com/live/index.m3u8"
        )
        assertEquals("https://other.example.com/part.ts", pick.segmentUrl)
        assertEquals("4K", HlsInspector.prettyResolution("3840x2160"))
        assertEquals("480P", HlsInspector.prettyResolution("854x480"))
    }
}
