package com.kkabi.translator.domain.model

/** 자동/수동 모드. */
enum class InputMode {
    /** 말한 언어를 감지해 번역 방향을 스스로 정한다. */
    AUTO,

    /** 사용자가 고른 방향으로만 번역한다. */
    MANUAL,
}

/** 수동 모드에서의 번역 방향. */
enum class TranslationDirection {
    KOREAN_TO_PARTNER,
    PARTNER_TO_KOREAN,
}

/** TTS 읽기 속도 3단계. */
enum class TtsSpeed(val label: String, val rate: Float) {
    SLOW("느리게", 0.75f),
    NORMAL("보통", 1.0f),
    FAST("빠르게", 1.3f),
}

/** 번역 결과 글자 크기 옵션. */
enum class FontScaleOption(val label: String, val scale: Float) {
    LARGE("큰 글씨", 1.0f),
    EXTRA_LARGE("더 큰 글씨", 1.25f),
}

/** 기기에 저장되는 사용자 설정 전체. */
data class AppSettings(
    val mode: InputMode = InputMode.AUTO,
    val manualDirection: TranslationDirection = TranslationDirection.KOREAN_TO_PARTNER,
    val partnerLanguage: AppLanguage = AppLanguage.JAPANESE,
    val ttsSpeed: TtsSpeed = TtsSpeed.NORMAL,
    val fontScale: FontScaleOption = FontScaleOption.LARGE,
    /** 첫 실행 안내(일본어 모델 우선 다운로드)를 이미 보여 줬는지. */
    val initialModelPromptDone: Boolean = false,
    /** 첫 실행 시 확인한 언어별 TTS 사용 가능 여부. */
    val ttsSupport: Map<AppLanguage, Boolean> = emptyMap(),
)
