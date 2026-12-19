package com.kkabi.translator.domain

import com.kkabi.translator.domain.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLanguageTest {

    @Test
    fun `supports six languages with exact tags`() {
        assertEquals(6, AppLanguage.entries.size)
        val expected = mapOf(
            AppLanguage.KOREAN to ("ko-KR" to "ko"),
            AppLanguage.JAPANESE to ("ja-JP" to "ja"),
            AppLanguage.RUSSIAN to ("ru-RU" to "ru"),
            AppLanguage.SPANISH to ("es-ES" to "es"),
            AppLanguage.ITALIAN to ("it-IT" to "it"),
            AppLanguage.CHINESE to ("zh-CN" to "zh"),
        )
        expected.forEach { (language, pair) ->
            assertEquals(pair.first, language.bcp47)
            assertEquals(pair.second, language.mlKitTag)
            assertEquals(pair.first, language.locale.toLanguageTag())
        }
    }

    @Test
    fun `partner languages are five foreign languages excluding Korean`() {
        assertEquals(5, AppLanguage.PARTNER_LANGUAGES.size)
        assertFalse(AppLanguage.PARTNER_LANGUAGES.contains(AppLanguage.KOREAN))
        assertTrue(AppLanguage.PARTNER_LANGUAGES.containsAll(listOf(
            AppLanguage.JAPANESE,
            AppLanguage.RUSSIAN,
            AppLanguage.SPANISH,
            AppLanguage.ITALIAN,
            AppLanguage.CHINESE,
        )))
    }

    @Test
    fun `fromTag reads bcp47 and mlkit tags`() {
        assertEquals(AppLanguage.KOREAN, AppLanguage.fromTag("ko-KR"))
        assertEquals(AppLanguage.JAPANESE, AppLanguage.fromTag("ja-jp"))
        assertEquals(AppLanguage.SPANISH, AppLanguage.fromTag("es"))
        assertEquals(AppLanguage.CHINESE, AppLanguage.fromTag("zh-Latn"))
        assertEquals(AppLanguage.ITALIAN, AppLanguage.fromTag("it-IT"))
        assertNull(AppLanguage.fromTag(null))
        assertNull(AppLanguage.fromTag("  "))
        assertNull(AppLanguage.fromTag("en-US"))
    }

    @Test
    fun `fromTagOrDefault falls back to Japanese`() {
        assertEquals(AppLanguage.JAPANESE, AppLanguage.fromTagOrDefault("unknown"))
        assertEquals(AppLanguage.JAPANESE, AppLanguage.fromTagOrDefault(null))
        assertEquals(AppLanguage.RUSSIAN, AppLanguage.fromTagOrDefault("ru-RU"))
    }

    @Test
    fun `display name includes flag and native name`() {
        assertEquals("🇯🇵 日本語", AppLanguage.JAPANESE.displayName)
        assertEquals("🇰🇷 한국어", AppLanguage.KOREAN.displayName)
    }
}
