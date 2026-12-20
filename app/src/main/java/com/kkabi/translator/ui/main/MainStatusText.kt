package com.kkabi.translator.ui.main

import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.InputMode

/** 상태 표시줄에 그대로 그릴 아이콘·문구. 색만으로 구분하지 않기 위해 아이콘을 항상 함께 둔다. */
data class StatusDisplay(
    val icon: String,
    val text: String,
    val isError: Boolean = false,
)

object MainStatusText {

    fun describe(
        state: TranslationUiState,
        partner: AppLanguage,
        /** 연속 대화(자동 턴 교대) 중이면 듣는 차례 언어와 '연속 대화' 표시를 붙인다. */
        continuous: Boolean = false,
    ): StatusDisplay {
        if (continuous && state is TranslationUiState.Listening && !state.secondAttempt) {
            return StatusDisplay("🎙️", "${state.language.nativeName} 듣는 중 · 연속 대화")
        }
        val base = when (state) {
            TranslationUiState.Idle -> StatusDisplay("🎤", "말하기 버튼을 누르고 말하세요 또는 텍스트로 입력하세요")
            is TranslationUiState.Listening ->
                if (state.secondAttempt) {
                    StatusDisplay("🎤", "다른 언어로 한 번 더 듣는 중... (${state.language.koreanName})")
                } else {
                    StatusDisplay("🎤", "듣는 중... (${state.language.koreanName})")
                }

            is TranslationUiState.Recognizing -> StatusDisplay("✏️", "음성을 글자로 바꾸는 중...")
            is TranslationUiState.Translating ->
                StatusDisplay("🌐", "번역 중... (${state.source.koreanName} → ${state.target.koreanName})")

            is TranslationUiState.Speaking -> StatusDisplay("🔊", "재생 중... (${state.language.koreanName})")
            is TranslationUiState.Success ->
                StatusDisplay("✅", state.notice ?: "번역 완료")

            is TranslationUiState.Error -> StatusDisplay("⚠️", state.message, isError = true)
        }
        if (continuous && state != TranslationUiState.Idle && state !is TranslationUiState.Error) {
            return base.copy(text = "${base.text} · 연속 대화")
        }
        return base
    }

    /** 자동 모드일 때만 표시하는 감지 상태 문구. */
    fun detectionLabel(
        detection: DetectionUiState,
        partner: AppLanguage,
        mode: InputMode,
        translationState: TranslationUiState,
    ): String? {
        if (mode != InputMode.AUTO) return null
        return when (detection) {
            DetectionUiState.NONE ->
                if (translationState is TranslationUiState.Idle) "자동 감지 중" else null

            DetectionUiState.AUTO_WAITING -> "자동 감지 중"
            DetectionUiState.KOREAN_DETECTED -> "한국어 감지"
            DetectionUiState.PARTNER_DETECTED -> "${partner.koreanName} 감지"
            DetectionUiState.OTHER_DETECTED -> "다른 언어 감지"
            DetectionUiState.FAILED -> "언어 감지 실패"
        }
    }
}
