package com.kkabi.translator.speech

import com.kkabi.translator.domain.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 연속 대화(자동 턴 교대) 규칙 검증. */
class ContinuousConversationPolicyTest {

    @Test
    fun `transient silence is limited to no match and speech timeout errors`() {
        assertTrue(ContinuousConversationPolicy.isTransientSilence(SpeechRecognitionError.NoMatch))
        assertTrue(ContinuousConversationPolicy.isTransientSilence(SpeechRecognitionError.NoSpeech))

        assertFalse(ContinuousConversationPolicy.isTransientSilence(SpeechRecognitionError.InsufficientPermission))
        assertFalse(ContinuousConversationPolicy.isTransientSilence(SpeechRecognitionError.Unavailable))
        assertFalse(ContinuousConversationPolicy.isTransientSilence(SpeechRecognitionError.Network))
        assertFalse(ContinuousConversationPolicy.isTransientSilence(SpeechRecognitionError.Busy))
        assertFalse(ContinuousConversationPolicy.isTransientSilence(SpeechRecognitionError.LanguageUnavailable))
        assertFalse(ContinuousConversationPolicy.isTransientSilence(SpeechRecognitionError.Unknown()))
    }

    @Test
    fun `next turn language alternates between Korean and the partner language`() {
        AppLanguage.PARTNER_LANGUAGES.forEach { partner ->
            // 한국어 → 상대 언어 번역의 대상은 상대 언어 → 다음 턴은 상대 언어.
            assertEquals(
                partner,
                ContinuousConversationPolicy.nextTurnLanguage(partner, partner),
            )
            // 상대 언어 → 한국어 번역의 대상은 한국어 → 다음 턴은 한국어.
            assertEquals(
                AppLanguage.KOREAN,
                ContinuousConversationPolicy.nextTurnLanguage(AppLanguage.KOREAN, partner),
            )
        }
        // 지원 상대 언어가 아닌 대상은 한국어로 안전하게 돌아간다.
        assertEquals(
            AppLanguage.KOREAN,
            ContinuousConversationPolicy.nextTurnLanguage(AppLanguage.SPANISH, AppLanguage.JAPANESE),
        )
    }

    @Test
    fun `tts wait timeout grows with utterance length and has a safe base`() {
        val short = ContinuousConversationPolicy.ttsWaitTimeoutMillis("네")
        val long = ContinuousConversationPolicy.ttsWaitTimeoutMillis("가".repeat(40))
        assertTrue(short >= ContinuousConversationPolicy.TTS_WAIT_BASE_MS)
        assertTrue(long > short)
        assertEquals(
            ContinuousConversationPolicy.TTS_WAIT_BASE_MS + 40 * ContinuousConversationPolicy.TTS_WAIT_PER_CHAR_MS,
            long,
        )
    }

    @Test
    fun `silence limit and cooldown constants are set reasonably`() {
        assertEquals(3, ContinuousConversationPolicy.MAX_CONSECUTIVE_SILENCES)
        assertTrue(ContinuousConversationPolicy.ECHO_COOLDOWN_MS in 100L..1_000L)
        assertEquals("음성이 입력되지 않아 연속 대화를 마쳤습니다.", ContinuousConversationPolicy.SILENCE_LIMIT_MESSAGE)
    }
}
