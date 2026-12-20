package com.kkabi.translator.speech

import com.kkabi.translator.domain.model.AppLanguage

/**
 * 가운데 `🎤 말하기` 버튼(자동 모드)으로 시작하는 **연속 대화(자동 턴 교대)** 규칙.
 *
 * · 첫 턴은 한국어로 듣고, 번역·TTS 가 끝나면 방금 번역된 대상 언어(한국어 ↔ 상대 언어)로
 *   다음 턴을 자동으로 시작한다.
 * · TTS 재생이 끝난 뒤에는 에코 방지 쿨다운([ECHO_COOLDOWN_MS])을 두고 다음 턴 마이크를 켠다.
 * · 일시적 무음([isTransientSilence])은 같은 턴으로 다시 듣고, 연속
 *   [MAX_CONSECUTIVE_SILENCES]회에 닿으면 배터리·무한 루프 방지를 위해 안내와 함께 마친다.
 */
object ContinuousConversationPolicy {

    /** TTS 재생이 끝난 뒤 다음 턴 마이크를 켜기 전 에코 방지 쿨다운(ms). */
    const val ECHO_COOLDOWN_MS = 300L

    /** 같은 턴에서 다시 들어 준 횟수를 포함해, 연속 무음이 이 횟수에 닿으면 연속 대화를 마친다. */
    const val MAX_CONSECUTIVE_SILENCES = 3

    /** 연속 무음으로 연속 대화를 마쳤을 때 화면에 보여 주는 안내. */
    const val SILENCE_LIMIT_MESSAGE = "음성이 입력되지 않아 연속 대화를 마쳤습니다."

    /** TTS 재생 완료를 기다리는 기본 시간과 발화 글자 수 비례 추가 시간(ms). */
    const val TTS_WAIT_BASE_MS = 8_000L
    const val TTS_WAIT_PER_CHAR_MS = 250L

    /** 일시적 무음(`NO_MATCH`·`SPEECH_TIMEOUT`)으로 보고 같은 턴으로 다시 들을 오류인지. */
    fun isTransientSilence(error: SpeechRecognitionError): Boolean =
        error is SpeechRecognitionError.NoMatch || error is SpeechRecognitionError.NoSpeech

    /**
     * 번역이 끝난 뒤 다음에 들을 차례 언어: 방금 번역된 대상 언어(한국어 ↔ 상대 언어 교대).
     * 상대 언어가 아닌 언어가 대상이었던 비정상 값이면 한국어로 돌아간다.
     */
    fun nextTurnLanguage(lastTarget: AppLanguage, partnerLanguage: AppLanguage): AppLanguage =
        when (lastTarget) {
            AppLanguage.KOREAN -> AppLanguage.KOREAN
            partnerLanguage -> partnerLanguage
            else -> AppLanguage.KOREAN
        }

    /**
     * TTS 완료를 기다리는 최대 시간(ms). 발화가 길수록 넉넉해지고,
     * TTS 콜백이 오지 않아도 연속 대화가 영원히 멈추지 않게 한다.
     */
    fun ttsWaitTimeoutMillis(text: String): Long =
        TTS_WAIT_BASE_MS + text.length.coerceAtLeast(0) * TTS_WAIT_PER_CHAR_MS
}
