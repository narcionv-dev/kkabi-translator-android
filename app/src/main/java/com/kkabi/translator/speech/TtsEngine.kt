package com.kkabi.translator.speech

import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.TtsSpeed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** TTS 한 번의 결과. */
sealed interface TtsResult {
    data object Completed : TtsResult
    data object Stopped : TtsResult
    data class Unsupported(val language: AppLanguage) : TtsResult
    data class Failed(val message: String) : TtsResult
}

/**
 * 음성 출력(TTS) 엔진 계약.
 *
 * · 언어별 locale을 정확히 매핑한다(AppLanguage.locale).
 * · 기기에 해당 언어 음성 데이터가 없으면 [TtsResult.Unsupported]를 돌려주고,
 *   화면은 "이 언어의 음성 출력을 사용할 수 없습니다. 설정 > TTS 음성 데이터 설치" 안내를 보여 준다.
 */
interface TtsEngine {

    /** TTS 엔진 초기화가 끝났는지. */
    val isReady: StateFlow<Boolean>

    /** 언어별 음성 출력 사용 가능 여부(아직 확인 전이면 비어 있음). */
    val availability: StateFlow<Map<AppLanguage, Boolean>>

    /**
     * 엔진이 아직 만들어지지 않았거나 이전에 해제된 상태면 다시 초기화를 시작한다.
     * 화면 진입 시처럼 발화 전에 미리 준비해 둘 때 부른다(기본 구현은 아무 것도 하지 않음).
     */
    fun ensureInitialized() {}

    /** TTS 초기화를 잠깐 기다린다. */
    suspend fun awaitReady(timeoutMillis: Long = 2_500L): Boolean =
        withTimeoutOrNull(timeoutMillis) { isReady.filter { it }.first() } ?: isReady.value

    /** [text]를 [language]로 [speed] 속도에 맞춰 읽는다. 끝나거나 실패하면 결과를 돌려준다. */
    suspend fun speak(text: String, language: AppLanguage, speed: TtsSpeed): TtsResult

    /** 읽는 중인 음성을 멈춘다. */
    fun stop()

    /** TTS 엔진을 종료한다. */
    fun release()
}
