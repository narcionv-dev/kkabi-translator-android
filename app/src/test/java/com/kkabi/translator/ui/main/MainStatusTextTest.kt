package com.kkabi.translator.ui.main

import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.InputMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MainStatusTextTest {

    private val partner = AppLanguage.JAPANESE

    @Test
    fun `describes each translation state with icon and text`() {
        val idle = MainStatusText.describe(TranslationUiState.Idle, partner)
        assertEquals("🎤", idle.icon)
        assertFalse(idle.isError)

        val listening = MainStatusText.describe(TranslationUiState.Listening(AppLanguage.KOREAN), partner)
        assertEquals("🎤", listening.icon)
        assertTrue(listening.text.contains("듣는 중"))

        val second = MainStatusText.describe(TranslationUiState.Listening(partner, secondAttempt = true), partner)
        assertTrue(second.text.contains("다른 언어로 한 번 더"))

        val recognizing = MainStatusText.describe(TranslationUiState.Recognizing(AppLanguage.KOREAN), partner)
        assertEquals("✏️", recognizing.icon)

        val translating = MainStatusText.describe(TranslationUiState.Translating(AppLanguage.KOREAN, partner), partner)
        assertTrue(translating.text.contains("번역 중"))

        val speaking = MainStatusText.describe(TranslationUiState.Speaking(partner), partner)
        assertTrue(speaking.text.contains("재생 중"))

        val success = MainStatusText.describe(
            TranslationUiState.Success(AppLanguage.KOREAN, partner, "안녕", "こんにちは"),
            partner,
        )
        assertEquals("✅", success.icon)
        assertEquals("번역 완료", success.text)
    }

    @Test
    fun `success notice replaces the default success text`() {
        val described = MainStatusText.describe(
            TranslationUiState.Success(AppLanguage.KOREAN, partner, "안녕", "こんにちは", notice = "이 언어의 음성 출력을 사용할 수 없습니다."),
            partner,
        )
        assertEquals("이 언어의 음성 출력을 사용할 수 없습니다.", described.text)
    }

    @Test
    fun `error state is marked as error`() {
        val error = MainStatusText.describe(
            TranslationUiState.Error(TranslationErrorKind.NO_SPEECH, "음성을 인식하지 못했습니다."),
            partner,
        )
        assertEquals("⚠️", error.icon)
        assertTrue(error.isError)
        assertEquals("음성을 인식하지 못했습니다.", error.text)
    }

    @Test
    fun `detection label is shown only in auto mode`() {
        assertNull(MainStatusText.detectionLabel(DetectionUiState.KOREAN_DETECTED, partner, InputMode.MANUAL, TranslationUiState.Idle))
        assertEquals(
            "자동 감지 중",
            MainStatusText.detectionLabel(DetectionUiState.NONE, partner, InputMode.AUTO, TranslationUiState.Idle),
        )
        assertNull(MainStatusText.detectionLabel(DetectionUiState.NONE, partner, InputMode.AUTO, TranslationUiState.Translating(partner, AppLanguage.KOREAN)))
        assertEquals(
            "한국어 감지",
            MainStatusText.detectionLabel(DetectionUiState.KOREAN_DETECTED, partner, InputMode.AUTO, TranslationUiState.Idle),
        )
        assertEquals(
            "일본어 감지",
            MainStatusText.detectionLabel(DetectionUiState.PARTNER_DETECTED, partner, InputMode.AUTO, TranslationUiState.Idle),
        )
        assertEquals(
            "다른 언어 감지",
            MainStatusText.detectionLabel(DetectionUiState.OTHER_DETECTED, partner, InputMode.AUTO, TranslationUiState.Idle),
        )
        assertEquals(
            "언어 감지 실패",
            MainStatusText.detectionLabel(DetectionUiState.FAILED, partner, InputMode.AUTO, TranslationUiState.Idle),
        )
        assertEquals(
            "자동 감지 중",
            MainStatusText.detectionLabel(DetectionUiState.AUTO_WAITING, partner, InputMode.AUTO, TranslationUiState.Idle),
        )
    }
}
