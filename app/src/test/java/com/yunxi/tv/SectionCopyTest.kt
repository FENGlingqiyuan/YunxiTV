package com.yunxi.tv

import com.yunxi.tv.model.ChannelItem
import com.yunxi.tv.model.ChannelKind
import com.yunxi.tv.util.SourceParser
import com.yunxi.tv.util.sectionCopyLines
import org.junit.Assert.assertEquals
import org.junit.Test

class SectionCopyTest {
    private fun item(id: String, name: String, kind: ChannelKind, url: String) =
        ChannelItem(id = id, name = name, kind = kind, url = url)

    @Test
    fun liveCopyIsNameAndUrlOnePerLine() {
        val items = listOf(
            item("a", "CCTV1综合", ChannelKind.LIVE, "http://live.example/1.m3u8?x=1"),
            item("b", "CCTV2财经", ChannelKind.LIVE, "http://live.example/2.m3u8"),
            item("c", "抖音", ChannelKind.WEB, "https://www.douyin.com/")
        )
        assertEquals(
            listOf(
                "CCTV1综合 http://live.example/1.m3u8?x=1",
                "CCTV2财经 http://live.example/2.m3u8"
            ),
            sectionCopyLines(items, ChannelKind.LIVE)
        )
    }

    @Test
    fun allCopyKeepsSectionOrderAndNamesWithSpaces() {
        val items = listOf(
            item("a", "新闻网页", ChannelKind.WEB, "https://news.example/"),
            item("b", "CCTV 4 中文", ChannelKind.LIVE, "http://live.example/4.m3u8"),
            item("c", "少儿网页", ChannelKind.WEB, "https://kids.example/")
        )
        assertEquals(
            listOf(
                "新闻网页 https://news.example/",
                "CCTV 4 中文 http://live.example/4.m3u8",
                "少儿网页 https://kids.example/"
            ),
            sectionCopyLines(items)
        )
    }

    @Test
    fun blankUrlsAreSkippedAndBlankNameFallsBackToUrl() {
        val items = listOf(
            item("a", "   ", ChannelKind.LIVE, " http://live.example/a.m3u8 "),
            item("b", "空链接", ChannelKind.LIVE, "   "),
            item("c", "网页", ChannelKind.WEB, "https://example.com/")
        )
        assertEquals(listOf("http://live.example/a.m3u8"), sectionCopyLines(items, ChannelKind.LIVE))
        assertEquals(
            listOf("http://live.example/a.m3u8", "网页 https://example.com/"),
            sectionCopyLines(items)
        )
    }

    @Test
    fun copiedLiveLinesCanBePastedStraightBackIntoAddLiveSource() {
        val original = listOf(
            item("a", "CCTV1综合", ChannelKind.LIVE, "http://live.example/1.m3u8?key=a&x=1"),
            item("b", "CCTV 4 中文", ChannelKind.LIVE, "http://live.example/4.m3u8")
        )
        val text = sectionCopyLines(original).joinToString("\n")
        val parsed = SourceParser.parseLive(text)
        assertEquals(emptyList<Any>(), parsed.errors)
        assertEquals(original.map { it.name }, parsed.items.map { it.name })
        assertEquals(original.map { it.url }, parsed.items.map { it.url })
    }
}
