package com.kkabi.translator.ui.main

import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.InputMode
import com.kkabi.translator.domain.model.TranslationDirection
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

    @Test
    fun `partner speak button keeps a compact 44 to 48dp height with a 48dp touch target`() {
        assertTrue(MainLayoutSpec.PARTNER_MIC_BUTTON_HEIGHT_DP in 44..48)
        assertTrue(MainLayoutSpec.PARTNER_MIC_BUTTON_MIN_TOUCH_DP >= 48)
        assertTrue(MainLayoutSpec.PARTNER_MIC_BUTTON_HEIGHT_DP >= MainLayoutSpec.PARTNER_MIC_BUTTON_MIN_TOUCH_DP)
        assertTrue(MainLayoutSpec.PANEL_BUTTON_RESERVED_DP >= MainLayoutSpec.PARTNER_MIC_BUTTON_HEIGHT_DP)
    }

    @Test
    fun `partner speak button names the partner language and turns into stop while listening`() {
        AppLanguage.PARTNER_LANGUAGES.forEach { partner ->
            val label = MainLayoutSpec.partnerMicLabel(partner, listening = false)
            assertTrue(label.contains(partner.nativeName))
            assertTrue(label.contains("말하기"))
            assertTrue(label.startsWith("🎤"))
            assertEquals("■ 중지", MainLayoutSpec.partnerMicLabel(partner, listening = true))
        }
    }

    @Test
    fun `center mic label shows the speaking language in manual mode and a generic label in auto mode`() {
        val partner = AppLanguage.JAPANESE
        assertEquals(
            "🎤 말하기",
            MainLayoutSpec.centerMicLabel(InputMode.AUTO, TranslationDirection.KOREAN_TO_PARTNER, partner, listening = false),
        )
        assertEquals(
            "🎤 한국어",
            MainLayoutSpec.centerMicLabel(InputMode.MANUAL, TranslationDirection.KOREAN_TO_PARTNER, partner, listening = false),
        )
        assertEquals(
            "🎤 日本語",
            MainLayoutSpec.centerMicLabel(InputMode.MANUAL, TranslationDirection.PARTNER_TO_KOREAN, partner, listening = false),
        )
        assertEquals(
            "■ 중지",
            MainLayoutSpec.centerMicLabel(InputMode.MANUAL, TranslationDirection.KOREAN_TO_PARTNER, partner, listening = true),
        )
    }
}
