package com.kkabi.translator.speech

import com.kkabi.translator.domain.model.AppLanguage

/** 음성 인식 한 번의 결과와 그 글의 언어 감지 결과. */
data class RecognitionAttempt(
    /** SpeechRecognizer에 지정한 인식 언어. */
    val requestedLanguage: AppLanguage,
    val text: String,
    /** 인식기가 준 신뢰도(0~1). 기기가 주지 않으면 0. */
    val recognitionConfidence: Float,
    val detection: LanguageDetection,
)

/**
 * 자동 모드에서 "반대 언어로 한 번 더 인식"할지 정하는 규칙([Muse] 의견 반영).
 *
 * Android SpeechRecognizer는 인식 언어를 하나만 정할 수 있어, 상대가 먼저 말하면
 * 엉뚱한 언어(예: 한국어)로 인식될 수 있다. 그래서 첫 결과가 짧거나, 신뢰도가 낮거나,
 * 감지가 애매하거나, 감지된 언어가 지정 언어와 다르면 반대 언어로 한 번 더 인식해
 * 두 결과 중 더 잘 맞는 쪽을 고른다.
 */
object AutoRecognitionPolicy {

    /** 이 글자 수 이하의 짧은 발화는 반대 언어로 한 번 더 확인한다. */
    const val SHORT_UTTERANCE_MAX_CHARS = 8

    /** 인식 신뢰도가 이 값보다 낮으면(0보다 크고) 한 번 더 확인한다. */
    const val LOW_RECOGNITION_CONFIDENCE = 0.6f

    /**
     * 자동 모드에서 첫 인식이 [firstRequested]로 시도됐을 때 반대 언어로 다시 들을 대상.
     * 이 언어의 [AppLanguage.bcp47] 태그가 그대로 인식기 `EXTRA_LANGUAGE`로 들어간다.
     */
    fun secondAttemptLanguage(firstRequested: AppLanguage, partnerLanguage: AppLanguage): AppLanguage =
        if (firstRequested == AppLanguage.KOREAN) partnerLanguage else AppLanguage.KOREAN

    fun needsSecondAttempt(
        first: RecognitionAttempt,
        partnerLanguage: AppLanguage,
        /**
         * false면 확실히 감지된 짧은 발화는 반대 언어로 다시 듣지 않는다.
         * 연속 대화처럼 턴 언어가 정해져 있을 때 짧은 대답("네"·"はい")이 불필요한 반대 언어 인식을 기다리지 않게 한다.
         */
        recheckShortUtterance: Boolean = true,
    ): Boolean {
        if (first.text.isBlank()) return true
        val other = secondAttemptLanguage(first.requestedLanguage, partnerLanguage)
        val isShort = recheckShortUtterance && first.text.trim().length <= SHORT_UTTERANCE_MAX_CHARS
        val lowRecognitionConfidence = first.recognitionConfidence > 0f &&
            first.recognitionConfidence < LOW_RECOGNITION_CONFIDENCE
        val detectionNotMatching = !first.detection.isConfident ||
            first.detection.language == other ||
            first.detection.language != first.requestedLanguage
        return isShort || lowRecognitionConfidence || detectionNotMatching
    }

    /** 두 시도 중 번역 방향을 정하기에 더 믿을 만한 쪽을 고른다. */
    fun chooseBest(
        first: RecognitionAttempt,
        second: RecognitionAttempt?,
        partnerLanguage: AppLanguage,
    ): RecognitionAttempt {
        if (second == null) return first
        return if (score(second, partnerLanguage) > score(first, partnerLanguage)) second else first
    }

    fun score(attempt: RecognitionAttempt, partnerLanguage: AppLanguage): Float {
        if (attempt.text.isBlank()) return -1f
        var score = 0f
        val detection = attempt.detection
        if (detection.isConfident) {
            score += 0.6f + detection.confidence * 0.4f
            if (detection.language == attempt.requestedLanguage) score += 0.3f
            if (detection.language == AppLanguage.KOREAN || detection.language == partnerLanguage) {
                score += 0.1f
            }
        } else {
            score += 0.1f
        }
        if (attempt.recognitionConfidence > 0f) score += attempt.recognitionConfidence * 0.2f
        return score
    }
}
