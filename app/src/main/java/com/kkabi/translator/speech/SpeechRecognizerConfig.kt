package com.kkabi.translator.speech

import android.speech.RecognizerIntent
import com.kkabi.translator.domain.model.AppLanguage

/**
 * Android [android.speech.SpeechRecognizer]에 넘기는 인식 요청 설정.
 *
 * 실사용 피드백(2026-12-20): 상대방 언어의 외국어 발화가 한국어로만 인식되거나 말 중간에 끊기는 문제를 보완한다.
 * · `EXTRA_LANGUAGE`·`EXTRA_LANGUAGE_PREFERENCE`에 [AppLanguage.bcp47] 태그(`ja-JP` 등)를 그대로 넣는다.
 * · 문장 사이 잠깐의 침묵에서 인식이 일찍 끝나지 않도록 침묵 완료/최소 길이 힌트를 넉넉히 준다.
 * · 부분 결과와 여러 후보를 함께 받아 결과가 비었을 때도 방금 들은 부분 발화를 살릴 수 있게 한다.
 *
 * Android 프레임워크 타입 없이 extras 맵을 만들 수 있어 JVM 단위 테스트로 값을 검증한다.
 */
object SpeechRecognizerConfig {

    /** 후보 결과 최대 개수. */
    const val MAX_RESULTS = 5

    /** 말하는 중간 결과를 받을지 여부. */
    const val PARTIAL_RESULTS = true

    /** 말이 멈춘 뒤 "입력이 끝났다"고 판단할 침묵 시간(ms). */
    const val COMPLETE_SILENCE_LENGTH_MILLIS = 2000L

    /** 말이 멈춘 뒤 "거의 끝났다"고 판단할 침묵 시간(ms). */
    const val POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS = 1400L

    /** 인식을 끝내기 전에 최소한 녹음할 길이(ms). 짧은 발화가 잘리지 않게 한다. */
    const val MINIMUM_LENGTH_MILLIS = 1500L

    /** 앱이 다루는 [language]의 인식 설정 extras. */
    fun extras(language: AppLanguage): Map<String, Any> = extrasForTag(language.bcp47)

    /** BCP-47 [localeTag]를 그대로 `EXTRA_LANGUAGE`·`EXTRA_LANGUAGE_PREFERENCE`에 넣은 인식 설정 extras. */
    fun extrasForTag(localeTag: String): Map<String, Any> {
        val tag = localeTag.trim()
        return linkedMapOf(
            RecognizerIntent.EXTRA_LANGUAGE_MODEL to RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            RecognizerIntent.EXTRA_LANGUAGE to tag,
            RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE to tag,
            RecognizerIntent.EXTRA_MAX_RESULTS to MAX_RESULTS,
            RecognizerIntent.EXTRA_PARTIAL_RESULTS to PARTIAL_RESULTS,
            RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS to COMPLETE_SILENCE_LENGTH_MILLIS,
            RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS to POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
            RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS to MINIMUM_LENGTH_MILLIS,
        )
    }
}
