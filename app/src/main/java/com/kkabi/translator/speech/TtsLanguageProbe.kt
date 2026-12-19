package com.kkabi.translator.speech

import com.kkabi.translator.domain.model.AppLanguage
import java.util.Locale

/**
 * TTS 초기화 직후 지원 언어(6개)의 음성 데이터 보유 여부를 확인하는 순수 로직.
 *
 * [android.speech.tts.TextToSpeech.setLanguage]는 호출할 때마다 엔진의 기본 언어를 바꾼다.
 * 6개 언어를 차례로 검사한 뒤에는 마지막으로 검사한 언어가 기본으로 남으므로,
 * 검사 전 기본 언어(없으면 한국어)로 반드시 되돌려 놓는다.
 */
internal object TtsLanguageProbe {

    fun probe(
        languages: List<AppLanguage>,
        currentLanguage: () -> Locale?,
        setLanguage: (Locale) -> Int,
        supportedResults: Set<Int>,
        fallbackLanguage: Locale,
    ): Map<AppLanguage, Boolean> {
        val previousLanguage = try {
            currentLanguage()
        } catch (_: Exception) {
            null
        }

        val availability = languages.associateWith { language ->
            val result = try {
                setLanguage(language.locale)
            } catch (_: Exception) {
                null
            }
            result != null && result in supportedResults
        }

        // 검사 전 기본 언어(엔진이 아직 언어를 정하지 않았으면 한국어)로 복원한다.
        val restoreLanguage = previousLanguage ?: fallbackLanguage
        try {
            setLanguage(restoreLanguage)
        } catch (_: Exception) {
        }

        return availability
    }
}
