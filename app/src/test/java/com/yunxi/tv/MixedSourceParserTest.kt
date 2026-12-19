package com.yunxi.tv

import com.yunxi.tv.model.ChannelKind
import com.yunxi.tv.util.SourceParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MixedSourceParserTest {
    @Test
    fun classifiesLiveExtensionsAndWebpagesPerLine() {
        val parsed = SourceParser.parseMixed(
            """
            CCTV1综合 http://111.14.181.15:9901/tsfile/live/0001_1.m3u8?key=abc&playlive=1
            CCTV14 https://tv.cctv.com/live/cctvchild/m/
            抖音 https://www.douyin.com/
            卫视 https://cdn.example.com/live/channel.flv?token=x
            备用 rtsp://camera.example.com/live
            EBS少儿 https://ebsonairios.ebs.co.kr/ebsutablet500k/tablet500k/playlist.m3u8
            """.trimIndent()
        )
        assertTrue(parsed.errors.toString(), parsed.errors.isEmpty())
        assertEquals(
            listOf(
                ChannelKind.LIVE, ChannelKind.WEB, ChannelKind.WEB,
                ChannelKind.LIVE, ChannelKind.LIVE, ChannelKind.LIVE
            ),
            parsed.items.map { it.kind }
        )
        assertEquals("CCTV1综合", parsed.items[0].name)
        assertEquals("CCTV14", parsed.items[1].name)
        assertEquals("https://www.douyin.com/", parsed.items[2].url)
    }

    @Test
    fun m3uPlaylistIsTreatedAsLiveSources() {
        val parsed = SourceParser.parseMixed(
            "#EXTM3U\n#EXTINF:-1 group-title=\"测试\",频道一\nhttp://example.com/one.m3u8\n" +
                "#EXTINF:-1,频道二\nrtsp://example.com/two"
        )
        assertTrue(parsed.errors.toString(), parsed.errors.isEmpty())
        assertEquals(listOf(ChannelKind.LIVE, ChannelKind.LIVE), parsed.items.map { it.kind })
        assertEquals(listOf("频道一", "频道二"), parsed.items.map { it.name })
        assertEquals("测试", parsed.items[0].group)
    }

    @Test
    fun mediaExtensionsAndTsfilePathAreLive() {
        assertEquals(ChannelKind.LIVE, SourceParser.classifyKind("https://x.example/a.MP4?x=1"))
        assertEquals(ChannelKind.LIVE, SourceParser.classifyKind("http://x.example/tsfile/0001_1?key=1"))
        assertEquals(ChannelKind.LIVE, SourceParser.classifyKind("rtmps://x.example/live"))
        assertEquals(ChannelKind.WEB, SourceParser.classifyKind("https://x.example/live/cctvchild/m/"))
        assertEquals(ChannelKind.WEB, SourceParser.classifyKind("https://x.example/news.html"))
    }

    @Test
    fun badLinesAreReportedWithLineNumbers() {
        val parsed = SourceParser.parseMixed("没有链接的一行\n频道  http://x.example/a.m3u8")
        assertEquals(1, parsed.errors.size)
        assertTrue(parsed.errors[0].startsWith("第 1 行"))
        assertEquals(1, parsed.items.size)
        assertEquals(ChannelKind.LIVE, parsed.items[0].kind)
    }
}
