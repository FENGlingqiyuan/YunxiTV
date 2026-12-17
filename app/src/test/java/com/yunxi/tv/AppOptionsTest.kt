package com.yunxi.tv

import com.yunxi.tv.i18n.AppLanguage
import com.yunxi.tv.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class AppOptionsTest {
    @Test
    fun offersEightUiLanguages() {
        assertEquals(8, AppLanguage.all.size)
        assertEquals(
            listOf("zh-CN", "zh-TW", "en", "ja", "ko", "la", "ru", "de"),
            AppLanguage.all.map { it.code }
        )
        assertEquals("简体中文", AppLanguage.fromCode("zh-CN").nativeName)
        assertEquals("简体中文", AppLanguage.fromCode("unknown").nativeName)
    }

    @Test
    fun offersDefaultPlusTwelveColoursAndCreeperTheme() {
        assertEquals(14, AppTheme.all.size)
        assertEquals(AppTheme.DEFAULT, AppTheme.all.first())
        assertEquals("mc", AppTheme.all.last().id)
        assertTrue(AppTheme.all.last().isMc)
        assertEquals(
            listOf("red", "orange", "yellow", "green", "cyan", "blue", "purple", "black", "white", "gray", "brown", "pink"),
            AppTheme.all.drop(1).dropLast(1).map { it.id }
        )
    }

    @Test
    fun systemDefaultResolvesSupportedLocalesAndFallsBackToEnglish() {
        assertEquals(AppLanguage.SIMPLIFIED_CHINESE, AppLanguage.fromLocale(Locale.forLanguageTag("zh-CN")))
        assertEquals(AppLanguage.SIMPLIFIED_CHINESE, AppLanguage.fromLocale(Locale.forLanguageTag("zh-Hans-SG")))
        assertEquals(AppLanguage.TRADITIONAL_CHINESE, AppLanguage.fromLocale(Locale.forLanguageTag("zh-TW")))
        assertEquals(AppLanguage.TRADITIONAL_CHINESE, AppLanguage.fromLocale(Locale.forLanguageTag("zh-Hant-HK")))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromLocale(Locale.forLanguageTag("en-US")))
        assertEquals(AppLanguage.JAPANESE, AppLanguage.fromLocale(Locale.forLanguageTag("ja-JP")))
        assertEquals(AppLanguage.KOREAN, AppLanguage.fromLocale(Locale.forLanguageTag("ko-KR")))
        assertEquals(AppLanguage.RUSSIAN, AppLanguage.fromLocale(Locale.forLanguageTag("ru-RU")))
        assertEquals(AppLanguage.GERMAN, AppLanguage.fromLocale(Locale.forLanguageTag("de-DE")))
        // An unsupported phone language falls back to English.
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromLocale(Locale.forLanguageTag("fr-FR")))
    }
}
