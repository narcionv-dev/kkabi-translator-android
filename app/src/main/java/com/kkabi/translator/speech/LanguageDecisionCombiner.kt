package com.kkabi.translator.speech

import com.kkabi.translator.domain.model.AppLanguage

/**
 * 문자셋 보조 판별 + ML Kit Language ID 결과를 하나의 [LanguageDetection]으로 합친다.
 *
 * 규칙
 * · 가나 → 일본어, 키릴 → 러시아어, 한글 → 한국어(문자셋으로 확실).
 * · 한자만 → ML Kit 결과로 중국어/일본어 선택, 애매하면 감지 실패.
 * · 라틴 → 스페인어/이탈리아어 중 ML Kit 결과가 충분히 높은 쪽, ñ·¿·¡가 있으면 스페인어 우대.
 * · 그 밖의 라틴 언어(영어 등)가 더 높게 나오면 지원하지 않는 언어로 본다.
 */
object LanguageDecisionCombiner {

    /** 번역 방향을 정하기 위한 최소 신뢰도. */
    const val CONFIDENCE_THRESHOLD = 0.65f

    /** "매우 확실" 기준(자동 언어 전환에 사용). */
    const val HIGH_CONFIDENCE = 0.85f

    fun combine(
        text: String,
        mlKitResults: List<Pair<String, Float>>,
        mlKitAvailable: Boolean,
    ): LanguageDetection {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return LanguageDetection(null, 0f, DetectionReason.NO_TEXT)
        }
        val profile = ScriptLanguageHeuristics.profile(trimmed)
        if (profile.totalLetters == 0) {
            return LanguageDetection(null, 0f, DetectionReason.UNCERTAIN)
        }

        val scores = mutableMapOf<AppLanguage, Float>()
        var topOtherConfidence = 0f
        for ((tag, confidence) in mlKitResults) {
            val language = AppLanguage.fromTag(tag)
            if (language == null) {
                if (confidence > topOtherConfidence) topOtherConfidence = confidence
            } else {
                val previous = scores[language] ?: 0f
                if (confidence > previous && confidence > 0f) scores[language] = confidence
            }
        }

        fun confident(language: AppLanguage, confidence: Float, reason: DetectionReason): LanguageDetection =
            LanguageDetection(language, confidence.coerceIn(0f, 1f), reason)

        fun ambiguous(reason: DetectionReason = DetectionReason.UNCERTAIN): LanguageDetection {
            val best = scores.values.maxOrNull() ?: 0f
            return LanguageDetection(null, best.coerceIn(0f, 1f), reason)
        }

        return when (ScriptLanguageHeuristics.guess(trimmed, profile)) {
            ScriptGuess.KOREAN -> {
                val ml = scores[AppLanguage.KOREAN] ?: 0f
                if (mlKitAvailable && ml >= 0.5f) {
                    confident(AppLanguage.KOREAN, maxOf(HIGH_CONFIDENCE, ml), DetectionReason.SCRIPT_AND_MLKIT)
                } else {
                    confident(AppLanguage.KOREAN, 0.9f, DetectionReason.SCRIPT_STRONG)
                }
            }

            ScriptGuess.JAPANESE -> {
                val ml = scores[AppLanguage.JAPANESE] ?: 0f
                if (mlKitAvailable && ml >= 0.5f) {
                    confident(AppLanguage.JAPANESE, 0.95f, DetectionReason.SCRIPT_AND_MLKIT)
                } else {
                    confident(AppLanguage.JAPANESE, 0.95f, DetectionReason.SCRIPT_STRONG)
                }
            }

            ScriptGuess.RUSSIAN -> {
                val ml = scores[AppLanguage.RUSSIAN] ?: 0f
                if (mlKitAvailable && ml >= 0.5f) {
                    confident(AppLanguage.RUSSIAN, 0.95f, DetectionReason.SCRIPT_AND_MLKIT)
                } else {
                    confident(AppLanguage.RUSSIAN, 0.95f, DetectionReason.SCRIPT_STRONG)
                }
            }

            ScriptGuess.CHINESE_OR_JAPANESE -> {
                val zh = scores[AppLanguage.CHINESE] ?: 0f
                val ja = scores[AppLanguage.JAPANESE] ?: 0f
                val language = if (zh >= ja) AppLanguage.CHINESE else AppLanguage.JAPANESE
                val confidence = maxOf(zh, ja)
                if (confidence >= CONFIDENCE_THRESHOLD) {
                    confident(language, confidence, DetectionReason.MLKIT_STRONG)
                } else {
                    ambiguous(DetectionReason.UNCERTAIN)
                }
            }

            ScriptGuess.LATIN_ES_IT -> {
                val spanishMarker = ScriptLanguageHeuristics.hasSpanishMarker(trimmed)
                val esRaw = scores[AppLanguage.SPANISH] ?: 0f
                val itRaw = scores[AppLanguage.ITALIAN] ?: 0f
                val es = if (spanishMarker) maxOf(esRaw, HIGH_CONFIDENCE) else esRaw
                val language = if (es >= itRaw) AppLanguage.SPANISH else AppLanguage.ITALIAN
                val confidence = maxOf(es, itRaw)
                val otherLanguageStronger = topOtherConfidence >= 0.8f && topOtherConfidence > confidence

                when {
                    !mlKitAvailable && spanishMarker ->
                        confident(AppLanguage.SPANISH, HIGH_CONFIDENCE, DetectionReason.SCRIPT_STRONG)

                    confidence >= CONFIDENCE_THRESHOLD && !otherLanguageStronger ->
                        confident(
                            language,
                            confidence,
                            if (spanishMarker) DetectionReason.SCRIPT_AND_MLKIT else DetectionReason.MLKIT_STRONG,
                        )

                    else -> ambiguous(
                        if (topOtherConfidence >= 0.6f) DetectionReason.UNSUPPORTED_LANGUAGE
                        else DetectionReason.UNCERTAIN,
                    )
                }
            }

            ScriptGuess.UNKNOWN -> {
                val best = scores.maxByOrNull { it.value }
                if (best != null && best.value >= CONFIDENCE_THRESHOLD) {
                    confident(best.key, best.value, DetectionReason.MLKIT_STRONG)
                } else {
                    ambiguous(
                        if (topOtherConfidence >= 0.6f) DetectionReason.UNSUPPORTED_LANGUAGE
                        else DetectionReason.UNCERTAIN,
                    )
                }
            }
        }
    }
}
