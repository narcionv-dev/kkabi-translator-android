package com.kkabi.translator.speech

import com.kkabi.translator.domain.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoRecognitionPolicyTest {

    private fun confident(language: AppLanguage, confidence: Float = 0.9f) =
        LanguageDetection(language, confidence, DetectionReason.SCRIPT_AND_MLKIT)

    private fun ambiguous() = LanguageDetection(null, 0.3f, DetectionReason.UNCERTAIN)

    private fun attempt(
        requested: AppLanguage,
        text: String,
        confidence: Float = 0.9f,
        detection: LanguageDetection,
    ) = RecognitionAttempt(requested, text, confidence, detection)

    @Test
    fun `long clear utterance in requested language does not need second attempt`() {
        val first = attempt(
            requested = AppLanguage.KOREAN,
            text = "오늘 날씨가 정말 좋네요 감사합니다",
            detection = confident(AppLanguage.KOREAN),
        )
        assertFalse(AutoRecognitionPolicy.needsSecondAttempt(first, AppLanguage.JAPANESE))
    }

    @Test
    fun `short utterance needs second attempt`() {
        val first = attempt(AppLanguage.KOREAN, "네", detection = confident(AppLanguage.KOREAN))
        assertTrue(AutoRecognitionPolicy.needsSecondAttempt(first, AppLanguage.JAPANESE))
    }

    @Test
    fun `blank result needs second attempt`() {
        val first = attempt(AppLanguage.KOREAN, "", detection = LanguageDetection(null, 0f, DetectionReason.NO_TEXT))
        assertTrue(AutoRecognitionPolicy.needsSecondAttempt(first, AppLanguage.JAPANESE))
    }

    @Test
    fun `low recognition confidence needs second attempt`() {
        val first = attempt(
            AppLanguage.KOREAN,
            "오늘 날씨가 정말 좋네요 감사합니다",
            confidence = 0.4f,
            detection = confident(AppLanguage.KOREAN),
        )
        assertTrue(AutoRecognitionPolicy.needsSecondAttempt(first, AppLanguage.JAPANESE))
    }

    @Test
    fun `zero recognition confidence is treated as unknown not low`() {
        val first = attempt(
            AppLanguage.KOREAN,
            "오늘 날씨가 정말 좋네요 감사합니다",
            confidence = 0f,
            detection = confident(AppLanguage.KOREAN),
        )
        assertFalse(AutoRecognitionPolicy.needsSecondAttempt(first, AppLanguage.JAPANESE))
    }

    @Test
    fun `ambiguous detection needs second attempt`() {
        val first = attempt(
            AppLanguage.KOREAN,
            "오늘 날씨가 정말 좋네요 감사합니다",
            detection = ambiguous(),
        )
        assertTrue(AutoRecognitionPolicy.needsSecondAttempt(first, AppLanguage.JAPANESE))
    }

    @Test
    fun `detected other language needs second attempt`() {
        val first = attempt(
            AppLanguage.KOREAN,
            "오늘 날씨가 정말 좋네요 감사합니다",
            detection = confident(AppLanguage.JAPANESE),
        )
        assertTrue(AutoRecognitionPolicy.needsSecondAttempt(first, AppLanguage.JAPANESE))
    }

    @Test
    fun `chooseBest prefers confident detection matching requested language`() {
        val first = attempt(AppLanguage.KOREAN, "ありがとう", detection = ambiguous())
        val second = attempt(AppLanguage.JAPANESE, "ありがとう", detection = confident(AppLanguage.JAPANESE, 0.95f))
        val best = AutoRecognitionPolicy.chooseBest(first, second, AppLanguage.JAPANESE)
        assertEquals(second, best)
    }

    @Test
    fun `chooseBest keeps first when it is stronger`() {
        val first = attempt(AppLanguage.KOREAN, "안녕하세요 반갑습니다", detection = confident(AppLanguage.KOREAN, 0.95f))
        val second = attempt(AppLanguage.JAPANESE, "안녕하세요", detection = ambiguous())
        val best = AutoRecognitionPolicy.chooseBest(first, second, AppLanguage.JAPANESE)
        assertEquals(first, best)
    }

    @Test
    fun `chooseBest returns first when second is null`() {
        val first = attempt(AppLanguage.KOREAN, "안녕하세요", detection = confident(AppLanguage.KOREAN))
        assertEquals(first, AutoRecognitionPolicy.chooseBest(first, null, AppLanguage.JAPANESE))
    }

    @Test
    fun `blank attempt scores below any recognized text`() {
        val blank = attempt(AppLanguage.KOREAN, " ", detection = ambiguous())
        assertEquals(-1f, AutoRecognitionPolicy.score(blank, AppLanguage.JAPANESE), 0.001f)
        val tiny = attempt(AppLanguage.KOREAN, "a", detection = ambiguous())
        assertTrue(AutoRecognitionPolicy.score(tiny, AppLanguage.JAPANESE) > -1f)
    }
}
