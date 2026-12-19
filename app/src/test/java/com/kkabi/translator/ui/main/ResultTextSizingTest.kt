package com.kkabi.translator.ui.main

import com.kkabi.translator.domain.model.FontScaleOption
import org.junit.Assert.assertEquals
import org.junit.Test

class ResultTextSizingTest {

    @Test
    fun `short single line uses the largest font`() {
        assertEquals(64f, ResultTextSizing.baseFontSizeSp("안녕하세요"), 0.001f)
        assertEquals(64f, ResultTextSizing.baseFontSizeSp("a".repeat(20)), 0.001f)
    }

    @Test
    fun `normal sentence uses medium font`() {
        assertEquals(46f, ResultTextSizing.baseFontSizeSp("a".repeat(21)), 0.001f)
        assertEquals(46f, ResultTextSizing.baseFontSizeSp("a".repeat(60)), 0.001f)
        // 두 줄이면 짧아도 일반 문장 크기
        assertEquals(46f, ResultTextSizing.baseFontSizeSp("첫째 줄\n둘째 줄"), 0.001f)
    }

    @Test
    fun `long sentence uses the smaller font but never disappears`() {
        assertEquals(34f, ResultTextSizing.baseFontSizeSp("a".repeat(61)), 0.001f)
        assertEquals(34f, ResultTextSizing.baseFontSizeSp("가나다라마바사아자차카타파하 ".repeat(20)), 0.001f)
    }

    @Test
    fun `extra large setting scales font by 25 percent`() {
        val large = ResultTextSizing.fontSizeFor("안녕하세요", FontScaleOption.LARGE)
        val extra = ResultTextSizing.fontSizeFor("안녕하세요", FontScaleOption.EXTRA_LARGE)
        assertEquals(64f, large.value, 0.001f)
        assertEquals(80f, extra.value, 0.001f)
        assertEquals(1.25f, extra.value / large.value, 0.001f)
    }

    @Test
    fun `top panel is rotated exactly 180 degrees`() {
        assertEquals(180f, ResultTextSizing.TOP_PANEL_ROTATION_DEGREES, 0.0f)
    }
}
