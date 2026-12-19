package com.kkabi.translator.speech

import com.kkabi.translator.domain.model.AppLanguage

/** 언어 감지가 어떻게 결론났는지. */
enum class DetectionReason {
    /** 글자가 없음. */
    NO_TEXT,

    /** 문자셋(한글·가나·키릴 등)만으로 확실히 판별. */
    SCRIPT_STRONG,

    /** 문자셋과 ML Kit Language ID가 같은 결론. */
    SCRIPT_AND_MLKIT,

    /** ML Kit Language ID 결과가 충분히 확실. */
    MLKIT_STRONG,

    /** 애매해서 방향을 바꾸지 않는다. */
    UNCERTAIN,

    /** 지원하지 않는 언어(예: 영어)로 보인다. */
    UNSUPPORTED_LANGUAGE,
}

/** 언어 감지 결과. [language]가 null이면 확신할 수 없다는 뜻이다. */
data class LanguageDetection(
    val language: AppLanguage?,
    val confidence: Float,
    val reason: DetectionReason,
) {
    /** 번역 방향을 정할 만큼 확실한가. */
    val isConfident: Boolean
        get() = language != null && confidence >= LanguageDecisionCombiner.CONFIDENCE_THRESHOLD

    /** 한 번에 방향을 바꿔도 될 만큼 매우 확실한가(예: 가나·키릴 문자). */
    val isHighConfidence: Boolean
        get() = language != null && confidence >= LanguageDecisionCombiner.HIGH_CONFIDENCE
}
