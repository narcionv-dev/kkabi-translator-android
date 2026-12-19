package com.kkabi.translator.speech

import android.speech.RecognizerIntent
import com.kkabi.translator.domain.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** SpeechRecognizer에 넘기는 언어 태그·침묵 힌트·결과 개수 설정 검증(2026-12-20 상대방 언어 인식 강화). */
class SpeechRecognizerConfigTest {

    @Test
    fun `every supported language passes its exact BCP-47 tag as recognition language`() {
        val expected = mapOf(
            AppLanguage.KOREAN to "ko-KR",
            AppLanguage.JAPANESE to "ja-JP",
            AppLanguage.RUSSIAN to "ru-RU",
            AppLanguage.SPANISH to "es-ES",
            AppLanguage.ITALIAN to "it-IT",
            AppLanguage.CHINESE to "zh-CN",
        )
        assertEquals(AppLanguage.entries.toSet(), expected.keys)
        expected.forEach { (language, tag) ->
            val extras = SpeechRecognizerConfig.extras(language)
            assertEquals("$language EXTRA_LANGUAGE", tag, extras[RecognizerIntent.EXTRA_LANGUAGE])
            assertEquals("$language EXTRA_LANGUAGE_PREFERENCE", tag, extras[RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE])
            assertEquals(tag, language.bcp47)
        }
    }

    @Test
    fun `extras for a raw locale tag keep the tag exactly and trim surrounding spaces`() {
        val extras = SpeechRecognizerConfig.extrasForTag(" ja-JP ")
        assertEquals("ja-JP", extras[RecognizerIntent.EXTRA_LANGUAGE])
        assertEquals("ja-JP", extras[RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE])
    }

    @Test
    fun `language model is free form`() {
        val extras = SpeechRecognizerConfig.extras(AppLanguage.JAPANESE)
        assertEquals(
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            extras[RecognizerIntent.EXTRA_LANGUAGE_MODEL],
        )
    }

    @Test
    fun `silence and minimum length hints are long enough not to cut off foreign speech mid-sentence`() {
        assertTrue(SpeechRecognizerConfig.COMPLETE_SILENCE_LENGTH_MILLIS in 1500L..3000L)
        assertTrue(SpeechRecognizerConfig.POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS in 1000L..2500L)
        assertTrue(
            SpeechRecognizerConfig.POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS <
                SpeechRecognizerConfig.COMPLETE_SILENCE_LENGTH_MILLIS,
        )
        assertTrue(SpeechRecognizerConfig.MINIMUM_LENGTH_MILLIS in 1000L..2500L)

        val extras = SpeechRecognizerConfig.extras(AppLanguage.CHINESE)
        assertEquals(
            SpeechRecognizerConfig.COMPLETE_SILENCE_LENGTH_MILLIS,
            extras[RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS],
        )
        assertEquals(
            SpeechRecognizerConfig.POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
            extras[RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS],
        )
        assertEquals(
            SpeechRecognizerConfig.MINIMUM_LENGTH_MILLIS,
            extras[RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS],
        )
    }

    @Test
    fun `partial results are requested and multiple candidate results are kept`() {
        assertTrue(SpeechRecognizerConfig.PARTIAL_RESULTS)
        assertTrue(SpeechRecognizerConfig.MAX_RESULTS >= 3)

        val extras = SpeechRecognizerConfig.extras(AppLanguage.RUSSIAN)
        assertEquals(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true, extras[RecognizerIntent.EXTRA_PARTIAL_RESULTS])
        assertEquals(
            SpeechRecognizerConfig.MAX_RESULTS,
            extras[RecognizerIntent.EXTRA_MAX_RESULTS],
        )
    }

    @Test
    fun `auto mode second attempt language maps to the partner locale tag`() {
        AppLanguage.PARTNER_LANGUAGES.forEach { partner ->
            val second = AutoRecognitionPolicy.secondAttemptLanguage(AppLanguage.KOREAN, partner)
            assertEquals(partner, second)
            val extras = SpeechRecognizerConfig.extras(second)
            assertEquals(partner.bcp47, extras[RecognizerIntent.EXTRA_LANGUAGE])
            assertNotNull(extras[RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE])

            // 첫 시도가 상대 언어였다면 반대인 한국어로 다시 듣는다.
            assertEquals(
                AppLanguage.KOREAN,
                AutoRecognitionPolicy.secondAttemptLanguage(partner, partner),
            )
            assertEquals(
                AppLanguage.KOREAN.bcp47,
                SpeechRecognizerConfig.extras(
                    AutoRecognitionPolicy.secondAttemptLanguage(partner, partner),
                )[RecognizerIntent.EXTRA_LANGUAGE],
            )
        }
    }
}
