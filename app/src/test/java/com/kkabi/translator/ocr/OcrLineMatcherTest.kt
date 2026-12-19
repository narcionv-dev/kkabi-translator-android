package com.kkabi.translator.ocr

import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.fakes.FakeTranslationEngine
import com.kkabi.translator.translation.ModelState
import com.kkabi.translator.translation.TranslationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrLineMatcherTest {

    private fun line(text: String, left: Int, top: Int, right: Int, bottom: Int) =
        OcrLine(text, OcrBoundingBox(left, top, right, bottom))

    @Test
    fun `sorts lines from top to bottom by y coordinate`() {
        val lines = listOf(
            line("水 200円", 40, 300, 200, 340),
            line("ラーメン 800円", 40, 120, 300, 160),
            line("餃子 500円", 40, 210, 260, 250),
        )
        val sorted = OcrLineMatcher.sortLines(lines)
        assertEquals(listOf("ラーメン 800円", "餃子 500円", "水 200円"), sorted.map { it.text })
    }

    @Test
    fun `same visual row is ordered left to right`() {
        val lines = listOf(
            line("800円", 220, 120, 320, 160),
            line("ラーメン", 40, 124, 200, 162),
            line("水 200円", 40, 220, 200, 260),
        )
        val sorted = OcrLineMatcher.sortLines(lines)
        assertEquals(listOf("ラーメン", "800円", "水 200円"), sorted.map { it.text })
    }

    @Test
    fun `lines without bounding box stay at the end in original order`() {
        val lines = listOf(
            OcrLine("좌표없음1", null),
            line("둘째줄", 10, 200, 100, 240),
            OcrLine("좌표없음2", null),
            line("첫째줄", 10, 100, 100, 140),
        )
        val sorted = OcrLineMatcher.sortLines(lines)
        assertEquals(listOf("첫째줄", "둘째줄", "좌표없음1", "좌표없음2"), sorted.map { it.text })
    }

    @Test
    fun `single and empty lists are returned as is`() {
        val single = listOf(OcrLine("하나"))
        assertEquals(single, OcrLineMatcher.sortLines(single))
        assertEquals(emptyList<OcrLine>(), OcrLineMatcher.sortLines(emptyList()))
    }

    @Test
    fun `translates each sorted line one to one`() = runTest {
        val engine = FakeTranslationEngine(translateLambda = { text, _, target -> "번역(${target.mlKitTag}):$text" })
        val lines = listOf(
            line("水 200円", 40, 300, 200, 340),
            line("ラーメン 800円", 40, 120, 300, 160),
            line("餃子 500円", 40, 210, 260, 250),
        )
        val outcome = OcrLineMatcher.translateLines(OcrLineMatcher.sortLines(lines), AppLanguage.JAPANESE, AppLanguage.KOREAN, engine)
        assertTrue(outcome is OcrTranslationOutcome.Completed)
        val result = (outcome as OcrTranslationOutcome.Completed).lines
        assertEquals(3, result.size)
        assertEquals("ラーメン 800円", result[0].original)
        assertEquals("번역(ko):ラーメン 800円", result[0].translated)
        assertEquals("餃子 500円", result[1].original)
        assertEquals("번역(ko):餃子 500円", result[1].translated)
        assertEquals("水 200円", result[2].original)
        assertEquals("번역(ko):水 200円", result[2].translated)
        assertTrue(result.all { it.errorMessage == null })
        assertEquals(3, engine.translateCalls.size)
    }

    @Test
    fun `missing model stops with MissingModel outcome`() = runTest {
        val engine = FakeTranslationEngine(
            initialStates = AppLanguage.entries.associateWith { ModelState.Installed } + (AppLanguage.KOREAN to ModelState.NotInstalled),
        )
        val lines = listOf(line("ラーメン", 10, 10, 100, 40), line("餃子", 10, 60, 100, 90))
        val outcome = OcrLineMatcher.translateLines(lines, AppLanguage.JAPANESE, AppLanguage.KOREAN, engine)
        assertTrue(outcome is OcrTranslationOutcome.MissingModel)
        assertEquals(listOf(AppLanguage.KOREAN), (outcome as OcrTranslationOutcome.MissingModel).languages)
        assertEquals(1, engine.translateCalls.size)
    }

    @Test
    fun `single line failure keeps other lines and records error message`() = runTest {
        val engine = FakeTranslationEngine()
        engine.translateLambda = { text, _, target ->
            if (text.contains("餃子")) throw TranslationException.EngineError()
            "[${target.mlKitTag}] $text"
        }
        val lines = listOf(line("ラーメン", 10, 10, 100, 40), line("餃子", 10, 60, 100, 90), line("水", 10, 110, 100, 140))
        val outcome = OcrLineMatcher.translateLines(lines, AppLanguage.JAPANESE, AppLanguage.KOREAN, engine)
        val result = (outcome as OcrTranslationOutcome.Completed).lines
        assertEquals(3, result.size)
        assertEquals("[ko] ラーメン", result[0].translated)
        assertNull(result[1].translated)
        assertEquals("이 줄을 번역하지 못했습니다.", result[1].errorMessage)
        assertEquals("[ko] 水", result[2].translated)
    }

    @Test
    fun `blank lines are skipped and empty input fails`() = runTest {
        val engine = FakeTranslationEngine()
        val outcome = OcrLineMatcher.translateLines(
            listOf(OcrLine("   "), OcrLine("라멘", null)),
            AppLanguage.JAPANESE,
            AppLanguage.KOREAN,
            engine,
        )
        val result = (outcome as OcrTranslationOutcome.Completed).lines
        assertEquals(1, result.size)
        assertEquals("라멘", result[0].original)

        val emptyOutcome = OcrLineMatcher.translateLines(listOf(OcrLine(" ")), AppLanguage.JAPANESE, AppLanguage.KOREAN, engine)
        assertTrue(emptyOutcome is OcrTranslationOutcome.Failed)
        assertEquals(OcrLanguageSupport.NO_TEXT_MESSAGE, (emptyOutcome as OcrTranslationOutcome.Failed).message)
    }
}
