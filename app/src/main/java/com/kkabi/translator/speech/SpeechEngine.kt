package com.kkabi.translator.speech

import com.kkabi.translator.domain.model.AppLanguage

/** 음성 인식 한 번의 결과. */
data class SpeechRecognitionResult(
    val text: String,
    /** 0~1. 기기가 신뢰도를 주지 않으면 0. */
    val confidence: Float,
    val alternatives: List<String> = emptyList(),
)

/** 음성 인식 실패. [userMessage]는 화면에 그대로 보여 주는 한국어 안내다. */
sealed class SpeechRecognitionError(val userMessage: String, cause: Throwable? = null) : Exception(userMessage, cause) {
    data object Unavailable : SpeechRecognitionError("이 기기에서는 음성 인식을 사용할 수 없습니다. 텍스트로 입력해 주세요.")
    data object NoMatch : SpeechRecognitionError("음성을 인식하지 못했습니다. 다시 말씀해 주세요.")
    data object NoSpeech : SpeechRecognitionError("음성이 입력되지 않았습니다. 마이크 버튼을 누르고 말씀해 주세요.")
    data object InsufficientPermission : SpeechRecognitionError("마이크를 사용할 수 없습니다. 권한을 허용하거나 텍스트로 입력해 주세요.")
    data object Network : SpeechRecognitionError("네트워크 문제로 음성을 인식하지 못했습니다. 잠시 후 다시 시도해 주세요.")
    data object Busy : SpeechRecognitionError("음성 인식기가 사용 중입니다. 잠시 후 다시 시도해 주세요.")
    data object LanguageUnavailable : SpeechRecognitionError("이 기기에서 선택한 언어의 음성 인식을 지원하지 않습니다. 텍스트로 입력해 주세요.")
    data class Unknown(val detail: String? = null) : SpeechRecognitionError("음성을 인식하지 못했습니다. 다시 시도해 주세요.")
}

/**
 * 음성 입력 엔진 계약.
 *
 * 기본 구현은 Android [android.speech.SpeechRecognizer]를 감싼 [AndroidSpeechRecognizer]이며,
 * 나중에 온디바이스 전용 인식기(OnDeviceSpeechRecognizer 등)를 같은 자리에 끼울 수 있다.
 */
interface SpeechEngine {
    fun isAvailable(): Boolean

    /** [language]로 말한 내용을 듣는다. 실패하면 [SpeechRecognitionError]. */
    suspend fun recognize(language: AppLanguage): SpeechRecognitionResult

    /** 진행 중인 인식을 멈춘다. */
    fun cancel()

    /** 엔진이 쥔 자원을 정리한다(ViewModel 정리 시). */
    fun destroy()
}
