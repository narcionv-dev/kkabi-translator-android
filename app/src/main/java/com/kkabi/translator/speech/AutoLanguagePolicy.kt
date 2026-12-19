package com.kkabi.translator.speech

import com.kkabi.translator.domain.model.AppLanguage

/** 자동 모드에서 감지 결과에 따라 무엇을 할지 정한 결과. */
sealed interface AutoDecision {
    /** 한국어로 말했다 → 한국어에서 상대 언어로 번역. */
    data class UseKorean(val confidence: Float) : AutoDecision

    /** 현재 상대 언어로 말했다 → 상대 언어에서 한국어로 번역. */
    data class UsePartner(val language: AppLanguage, val confidence: Float) : AutoDecision

    /** 다른 지원 언어를 확실히 감지했다 → 상대 언어를 바꾸고 그 언어에서 한국어로 번역. */
    data class SwitchPartner(val from: AppLanguage, val to: AppLanguage) : AutoDecision

    /** 확실하지 않다 → 현재 언어·방향을 유지하고 사용자에게 수동 전환 버튼을 보여 준다. */
    data class KeepCurrent(val reason: String) : AutoDecision
}

/**
 * 자동 모드의 언어 전환 정책([민균] 프롬프트 6번 "자동 감지 안정성" 반영).
 *
 * · 매우 확실한 감지(가나·키릴 등, 신뢰도 0.85 이상): 바로 반영하되,
 *   다른 외국어로의 전환은 "매우 높음(0.95 이상)"이거나 같은 결과가 연속 2번 쌓였을 때만 한다.
 * · 애매한 감지: 아무것도 바꾸지 않는다. 현재 선택 언어를 유지한다.
 */
class AutoLanguagePolicy(
    private val requiredConsecutiveForSwitch: Int = 2,
) {
    private val recentOtherLanguages = ArrayDeque<AppLanguage>()

    fun evaluate(detected: LanguageDetection, currentPartner: AppLanguage): AutoDecision {
        if (!detected.isConfident || detected.language == null) {
            recentOtherLanguages.clear()
            return AutoDecision.KeepCurrent("언어를 확실하게 감지하지 못했습니다.")
        }
        val language = detected.language
        when (language) {
            AppLanguage.KOREAN -> {
                recentOtherLanguages.clear()
                return AutoDecision.UseKorean(detected.confidence)
            }
            currentPartner -> {
                recentOtherLanguages.clear()
                return AutoDecision.UsePartner(language, detected.confidence)
            }
            else -> {
                // 지원하는 다른 외국어를 확실히 감지함.
                if (detected.confidence >= VERY_HIGH_CONFIDENCE) {
                    recentOtherLanguages.clear()
                    return AutoDecision.SwitchPartner(currentPartner, language)
                }
                recentOtherLanguages.addLast(language)
                while (recentOtherLanguages.size > requiredConsecutiveForSwitch) {
                    recentOtherLanguages.removeFirst()
                }
                val stable = recentOtherLanguages.size >= requiredConsecutiveForSwitch &&
                    recentOtherLanguages.all { it == language }
                if (stable) {
                    recentOtherLanguages.clear()
                    return AutoDecision.SwitchPartner(currentPartner, language)
                }
                return AutoDecision.KeepCurrent(
                    "다른 언어(${language.koreanName})로 보입니다. 한 번 더 확인되면 자동으로 바꿉니다.",
                )
            }
        }
    }

    fun reset() = recentOtherLanguages.clear()

    companion object {
        /** 연속 확인 없이도 바로 바꿔도 될 만큼 높은 신뢰도(문자셋으로 확정된 경우). */
        const val VERY_HIGH_CONFIDENCE = 0.95f
    }
}
