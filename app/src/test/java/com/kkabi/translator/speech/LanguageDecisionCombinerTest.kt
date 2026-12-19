package com.kkabi.translator.speech

import com.kkabi.translator.domain.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageDecisionCombinerTest {

    private fun combine(text: String, vararg results: Pair<String, Float>, mlKitAvailable: Boolean = true) =
        LanguageDecisionCombiner.combine(text, results.toList(), mlKitAvailable)

    @Test
    fun `blank text is no text`() {
        val result = LanguageDecisionCombiner.combine("   ", emptyList(), mlKitAvailable = false)
        assertNull(result.language)
        assertEquals(DetectionReason.NO_TEXT, result.reason)
        assertFalse(result.isConfident)
    }

    @Test
    fun `digits only is uncertain`() {
        val result = combine("12345")
        assertNull(result.language)
        assertEquals(DetectionReason.UNCERTAIN, result.reason)
    }

    @Test
    fun `hangul is Korean with or without mlkit`() {
        val without = combine("안녕하세요", mlKitAvailable = false)
        assertEquals(AppLanguage.KOREAN, without.language)
        assertEquals(DetectionReason.SCRIPT_STRONG, without.reason)
        assertTrue(without.isConfident)

        val with = combine("안녕하세요", "ko" to 0.95f)
        assertEquals(AppLanguage.KOREAN, with.language)
        assertEquals(DetectionReason.SCRIPT_AND_MLKIT, with.reason)
        assertTrue(with.isHighConfidence)
    }

    @Test
    fun `kana always means Japanese even if mlkit is missing`() {
        val result = combine("こんにちは", mlKitAvailable = false)
        assertEquals(AppLanguage.JAPANESE, result.language)
        assertEquals(0.95f, result.confidence, 0.001f)
        assertEquals(DetectionReason.SCRIPT_STRONG, result.reason)
        assertTrue(result.isHighConfidence)
    }

    @Test
    fun `cyrillic always means Russian`() {
        val result = combine("Спасибо", "bg" to 0.4f, mlKitAvailable = false)
        assertEquals(AppLanguage.RUSSIAN, result.language)
        assertTrue(result.isHighConfidence)

        val withMlKit = combine("Спасибо", "ru" to 0.9f)
        assertEquals(AppLanguage.RUSSIAN, withMlKit.language)
        assertEquals(DetectionReason.SCRIPT_AND_MLKIT, withMlKit.reason)
    }

    @Test
    fun `han only text picks Chinese or Japanese from mlkit`() {
        val zh = combine("你好，多少钱？", "zh" to 0.9f, "ja" to 0.05f)
        assertEquals(AppLanguage.CHINESE, zh.language)
        assertEquals(DetectionReason.MLKIT_STRONG, zh.reason)
        assertTrue(zh.isConfident)

        val ja = combine("東京駅", "ja" to 0.8f, "zh" to 0.1f)
        assertEquals(AppLanguage.JAPANESE, ja.language)

        val uncertain = combine("東京駅", "zh" to 0.45f, "ja" to 0.35f)
        assertNull(uncertain.language)
        assertEquals(DetectionReason.UNCERTAIN, uncertain.reason)
    }

    @Test
    fun `latin text chooses Spanish or Italian from mlkit`() {
        val spanish = combine("Hola amigo", "es" to 0.9f, "it" to 0.05f, "en" to 0.02f)
        assertEquals(AppLanguage.SPANISH, spanish.language)
        assertTrue(spanish.isConfident)

        val italian = combine("Quanto costa", "it" to 0.88f, "es" to 0.1f)
        assertEquals(AppLanguage.ITALIAN, italian.language)
        assertTrue(italian.isConfident)
    }

    @Test
    fun `spanish marker helps when mlkit is weak or unavailable`() {
        val withoutMlKit = combine("¿Dónde está?", mlKitAvailable = false)
        assertEquals(AppLanguage.SPANISH, withoutMlKit.language)
        assertEquals(DetectionReason.SCRIPT_STRONG, withoutMlKit.reason)

        val withMlKit = combine("¿Cuánto cuesta?", "es" to 0.5f, "it" to 0.1f)
        assertEquals(AppLanguage.SPANISH, withMlKit.language)
        assertEquals(DetectionReason.SCRIPT_AND_MLKIT, withMlKit.reason)
        assertTrue(withMlKit.isConfident)
    }

    @Test
    fun `latin text without mlkit and no spanish marker is uncertain`() {
        val result = combine("Quanto costa", mlKitAvailable = false)
        assertNull(result.language)
        assertEquals(DetectionReason.UNCERTAIN, result.reason)
    }

    @Test
    fun `unsupported latin language such as English is reported as unsupported`() {
        val result = combine("Hello, how are you?", "en" to 0.99f, "es" to 0.04f, "it" to 0.03f)
        assertNull(result.language)
        assertEquals(DetectionReason.UNSUPPORTED_LANGUAGE, result.reason)
        assertFalse(result.isConfident)
    }

    @Test
    fun `isConfident and isHighConfidence thresholds`() {
        val low = LanguageDetection(AppLanguage.SPANISH, 0.64f, DetectionReason.MLKIT_STRONG)
        val medium = LanguageDetection(AppLanguage.SPANISH, 0.70f, DetectionReason.MLKIT_STRONG)
        val high = LanguageDetection(AppLanguage.JAPANESE, 0.95f, DetectionReason.SCRIPT_STRONG)
        assertFalse(low.isConfident)
        assertTrue(medium.isConfident)
        assertFalse(medium.isHighConfidence)
        assertTrue(high.isHighConfidence)
    }
}
