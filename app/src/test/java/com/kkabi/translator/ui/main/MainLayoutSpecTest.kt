package com.kkabi.translator.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 메인 화면 레이아웃 개편(2026-12-20 사용자 피드백)의 고정 규격 검증. */
class MainLayoutSpecTest {

    @Test
    fun `mic button is compact but keeps a 48dp touch target`() {
        assertTrue("말하기 버튼 높이 ${MainLayoutSpec.MIC_BUTTON_HEIGHT_DP}dp", MainLayoutSpec.MIC_BUTTON_HEIGHT_DP in 52..56)
        assertTrue(MainLayoutSpec.MIC_BUTTON_MIN_TOUCH_DP >= 48)
        assertTrue(MainLayoutSpec.MIC_BUTTON_HEIGHT_DP >= MainLayoutSpec.MIC_BUTTON_MIN_TOUCH_DP)
    }

    @Test
    fun `mode toggle is a single row of two short labels without subtitles`() {
        assertEquals(listOf("자동", "수동"), MainLayoutSpec.MODE_LABELS)
        assertTrue(MainLayoutSpec.MODE_TOGGLE_HEIGHT_DP <= MainLayoutSpec.MIC_BUTTON_HEIGHT_DP)
    }

    @Test
    fun `bottom action bar has camera, history, and text input but no phrases button`() {
        assertEquals(listOf("카메라", "기록", "텍스트 입력"), MainLayoutSpec.ACTION_BAR_LABELS)
        assertEquals(3, MainLayoutSpec.ACTION_BAR_LABELS.size)
        assertTrue(MainLayoutSpec.ACTION_BAR_LABELS.contains("텍스트 입력"))
        assertFalse(MainLayoutSpec.ACTION_BAR_LABELS.contains(MainLayoutSpec.REMOVED_MAIN_ACTION))
        assertTrue(MainLayoutSpec.ACTION_BAR_BUTTON_HEIGHT_DP >= 48)
    }

    @Test
    fun `compact scroll panels keep usable height and compact threshold is reasonable`() {
        assertTrue(MainLayoutSpec.COMPACT_PANEL_HEIGHT_DP >= 120)
        assertTrue(MainLayoutSpec.COMPACT_HEIGHT_THRESHOLD_DP > 0)
    }
}
