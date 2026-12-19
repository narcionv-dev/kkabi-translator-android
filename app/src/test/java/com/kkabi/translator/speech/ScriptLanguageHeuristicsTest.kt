package com.kkabi.translator.speech

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptLanguageHeuristicsTest {

    @Test
    fun `detects Korean from hangul`() {
        val profile = ScriptLanguageHeuristics.profile("안녕하세요")
        assertEquals(5, profile.hangul)
        assertEquals(ScriptGuess.KOREAN, ScriptLanguageHeuristics.guess("안녕하세요"))
    }

    @Test
    fun `detects Japanese from kana even when kanji dominates`() {
        assertEquals(ScriptGuess.JAPANESE, ScriptLanguageHeuristics.guess("こんにちは"))
        assertEquals(ScriptGuess.JAPANESE, ScriptLanguageHeuristics.guess("東京に行きます"))
        assertEquals(ScriptGuess.JAPANESE, ScriptLanguageHeuristics.guess("ラーメン"))
    }

    @Test
    fun `han only text is ambiguous between Chinese and Japanese`() {
        val text = "你好，多少钱？"
        assertEquals(ScriptGuess.CHINESE_OR_JAPANESE, ScriptLanguageHeuristics.guess(text))
        val profile = ScriptLanguageHeuristics.profile(text)
        assertTrue(profile.han >= 4)
        assertEquals(0, profile.kana)
    }

    @Test
    fun `detects Russian from cyrillic`() {
        val profile = ScriptLanguageHeuristics.profile("Сколько это стоит?")
        assertTrue(profile.cyrillic > 10)
        assertEquals(ScriptGuess.RUSSIAN, ScriptLanguageHeuristics.guess("Сколько это стоит?"))
        assertEquals(ScriptGuess.RUSSIAN, ScriptLanguageHeuristics.guess("Привет"))
    }

    @Test
    fun `latin text is Spanish or Italian for ML Kit to decide`() {
        assertEquals(ScriptGuess.LATIN_ES_IT, ScriptLanguageHeuristics.guess("Gracias"))
        assertEquals(ScriptGuess.LATIN_ES_IT, ScriptLanguageHeuristics.guess("Quanto costa?"))
        assertEquals(ScriptGuess.LATIN_ES_IT, ScriptLanguageHeuristics.guess("¿Dónde está el baño?"))
    }

    @Test
    fun `spanish markers are ñ and inverted punctuation`() {
        assertTrue(ScriptLanguageHeuristics.hasSpanishMarker("¿Cuánto cuesta?"))
        assertTrue(ScriptLanguageHeuristics.hasSpanishMarker("niño"))
        assertFalse(ScriptLanguageHeuristics.hasSpanishMarker("Quanto costa?"))
        assertFalse(ScriptLanguageHeuristics.hasSpanishMarker("Gracias"))
    }

    @Test
    fun `digits and punctuation only give unknown`() {
        assertEquals(ScriptGuess.UNKNOWN, ScriptLanguageHeuristics.guess("12345 !!"))
        assertEquals(ScriptGuess.UNKNOWN, ScriptLanguageHeuristics.guess(""))
        assertEquals(ScriptGuess.UNKNOWN, ScriptLanguageHeuristics.guess("   "))
    }

    @Test
    fun `mixed hangul and latin stays Korean`() {
        assertEquals(ScriptGuess.KOREAN, ScriptLanguageHeuristics.guess("Wi-Fi 안녕하세요"))
    }
}
