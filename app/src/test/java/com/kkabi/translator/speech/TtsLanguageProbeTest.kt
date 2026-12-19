package com.kkabi.translator.speech

import com.kkabi.translator.domain.model.AppLanguage
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsLanguageProbeTest {

    private val supportedResults = setOf(0, 1, 2) // LANG_AVAILABLE · LANG_COUNTRY_AVAILABLE · LANG_COUNTRY_VAR_AVAILABLE
    private val missingOrUnsupported = -1            // LANG_MISSING_DATA · LANG_NOT_SUPPORTED

    @Test
    fun `probes every language and maps supported result codes`() {
        val calls = mutableListOf<Locale>()
        val results = mapOf(
            AppLanguage.KOREAN to 0,
            AppLanguage.JAPANESE to 1,
            AppLanguage.RUSSIAN to -2,
            AppLanguage.SPANISH to 2,
            AppLanguage.ITALIAN to missingOrUnsupported,
            AppLanguage.CHINESE to 0,
        )

        val availability = TtsLanguageProbe.probe(
            languages = AppLanguage.entries,
            currentLanguage = { Locale.US },
            setLanguage = { locale ->
                calls.add(locale)
                results.entries.firstOrNull { it.key.locale == locale }?.value ?: 0
            },
            supportedResults = supportedResults,
            fallbackLanguage = AppLanguage.KOREAN.locale,
        )

        // 각 언어는 한 번씩 검사되고, 마지막 호출은 기본 언어 복원이다.
        assertEquals(AppLanguage.entries.map { it.locale } + Locale.US, calls)
        assertTrue(availability.getValue(AppLanguage.KOREAN))
        assertTrue(availability.getValue(AppLanguage.JAPANESE))
        assertFalse(availability.getValue(AppLanguage.RUSSIAN))
        assertTrue(availability.getValue(AppLanguage.SPANISH))
        assertFalse(availability.getValue(AppLanguage.ITALIAN))
        assertTrue(availability.getValue(AppLanguage.CHINESE))
    }

    @Test
    fun `restores the previous engine language after probing`() {
        val calls = mutableListOf<Locale>()
        val previous = Locale.US

        TtsLanguageProbe.probe(
            languages = AppLanguage.entries,
            currentLanguage = { previous },
            setLanguage = { locale -> calls.add(locale); 0 },
            supportedResults = supportedResults,
            fallbackLanguage = AppLanguage.KOREAN.locale,
        )

        assertEquals(AppLanguage.entries.size + 1, calls.size)
        // 마지막 호출은 마지막 검사 언어(중국어)가 아니라 검사 전 기본 언어로 복원한 것이다.
        assertEquals(previous, calls.last())
        assertEquals(AppLanguage.CHINESE.locale, calls[AppLanguage.entries.size - 1])
    }

    @Test
    fun `falls back to Korean when no previous language is set`() {
        val calls = mutableListOf<Locale>()

        TtsLanguageProbe.probe(
            languages = AppLanguage.entries,
            currentLanguage = { null },
            setLanguage = { locale -> calls.add(locale); 0 },
            supportedResults = supportedResults,
            fallbackLanguage = AppLanguage.KOREAN.locale,
        )

        assertEquals(AppLanguage.KOREAN.locale, calls.last())
    }

    @Test
    fun `restores Korean even when reading the previous language throws`() {
        val calls = mutableListOf<Locale>()

        val availability = TtsLanguageProbe.probe(
            languages = listOf(AppLanguage.JAPANESE, AppLanguage.CHINESE),
            currentLanguage = { throw IllegalStateException("engine not ready") },
            setLanguage = { locale -> calls.add(locale); 0 },
            supportedResults = supportedResults,
            fallbackLanguage = AppLanguage.KOREAN.locale,
        )

        assertEquals(AppLanguage.KOREAN.locale, calls.last())
        assertTrue(availability.getValue(AppLanguage.JAPANESE))
        assertTrue(availability.getValue(AppLanguage.CHINESE))
    }

    @Test
    fun `a language whose setLanguage throws is reported unsupported and probing continues`() {
        val calls = mutableListOf<Locale>()

        val availability = TtsLanguageProbe.probe(
            languages = listOf(AppLanguage.JAPANESE, AppLanguage.RUSSIAN, AppLanguage.CHINESE),
            currentLanguage = { Locale.KOREA },
            setLanguage = { locale ->
                calls.add(locale)
                if (locale == AppLanguage.RUSSIAN.locale) throw IllegalStateException("boom")
                0
            },
            supportedResults = supportedResults,
            fallbackLanguage = AppLanguage.KOREAN.locale,
        )

        assertTrue(availability.getValue(AppLanguage.JAPANESE))
        assertFalse(availability.getValue(AppLanguage.RUSSIAN))
        assertTrue(availability.getValue(AppLanguage.CHINESE))
        assertEquals(Locale.KOREA, calls.last())
    }

    @Test
    fun `restore is still attempted even when restoring throws`() {
        val calls = mutableListOf<Locale>()

        val availability = TtsLanguageProbe.probe(
            languages = listOf(AppLanguage.JAPANESE),
            currentLanguage = { Locale.US },
            setLanguage = { locale ->
                calls.add(locale)
                if (locale == Locale.US && calls.size > 1) throw IllegalStateException("restore failed")
                0
            },
            supportedResults = supportedResults,
            fallbackLanguage = AppLanguage.KOREAN.locale,
        )

        assertTrue(availability.getValue(AppLanguage.JAPANESE))
        assertEquals(Locale.US, calls.last())
    }
}
