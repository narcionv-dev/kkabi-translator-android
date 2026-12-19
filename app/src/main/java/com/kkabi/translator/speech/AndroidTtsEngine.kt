package com.kkabi.translator.speech

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.TtsSpeed
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

/**
 * Android [TextToSpeech] 기반 음성 출력 엔진.
 *
 * · 초기화가 끝나면 6개 언어의 음성 데이터 보유 여부를 바로 확인해 [availability]에 담는다(첫 실행 확인).
 *   확인이 끝나면 검사 전 기본 언어(없으면 한국어)로 되돌려 놓는다([TtsLanguageProbe]).
 * · [release]로 해제된 뒤에도 다음 [ensureInitialized]/[awaitReady]/[speak] 때 다시 초기화한다.
 *   (Activity가 최근 앱에서 파괴돼도 프로세스와 이 싱글턴은 남아 있으므로 tts가 null인 채 굳지 않게 한다.)
 * · [speak]는 재생이 끝나거나 멈추거나 오류가 나면 결과를 돌려주는 suspend 함수다.
 * · 호출이 겹치면 이전 발화는 취소된다(QUEUE_FLUSH + 이전 continuation 정리).
 */
class AndroidTtsEngine(context: Context) : TtsEngine {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val lifecycle = TtsLifecycle()

    private val _isReady = MutableStateFlow(false)
    override val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _availability = MutableStateFlow<Map<AppLanguage, Boolean>>(emptyMap())
    override val availability: StateFlow<Map<AppLanguage, Boolean>> = _availability.asStateFlow()

    private var tts: TextToSpeech? = null
    private var activeUtteranceId: String? = null
    private var activeContinuation: CancellableContinuation<TtsResult>? = null
    private val utteranceCounter = AtomicInteger(0)
    private val speakLock = Mutex()

    init {
        ensureInitialized()
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    /** 아직 없거나 해제된 상태면 TextToSpeech를 새로 만든다(이미 초기화 중/완료면 아무 것도 안 함). */
    override fun ensureInitialized() {
        runOnMain {
            val generation = lifecycle.onCreateRequested() ?: return@runOnMain
            try {
                tts = TextToSpeech(appContext) { status -> onInit(status, generation) }
            } catch (e: Exception) {
                tts = null
                lifecycle.onInitResult(generation, success = false)
                _isReady.value = false
            }
        }
    }

    private fun onInit(status: Int, generation: Int) {
        val success = status == TextToSpeech.SUCCESS
        // 해제 직전에 만들어진 엔진의 늦은 콜백이면 무시한다(generation 불일치).
        if (!lifecycle.onInitResult(generation, success)) return
        if (!success) {
            try {
                tts?.shutdown()
            } catch (_: Exception) {
            }
            tts = null
            _isReady.value = false
            return
        }
        val engine = tts ?: return
        engine.setOnUtteranceProgressListener(progressListener)
        probeAvailability(engine)
        _isReady.value = true
    }

    /**
     * 6개 언어에 대해 음성 데이터가 있는지 확인한다.
     * 검사가 끝나면 검사 전 기본 언어(없으면 한국어)로 되돌려 기본 언어가 마지막 검사 언어로 남지 않게 한다.
     */
    private fun probeAvailability(engine: TextToSpeech) {
        _availability.value = TtsLanguageProbe.probe(
            languages = AppLanguage.entries,
            currentLanguage = { engine.voice?.locale },
            setLanguage = { locale -> engine.setLanguage(locale) },
            supportedResults = SUPPORTED_LANGUAGE_RESULTS,
            fallbackLanguage = AppLanguage.KOREAN.locale,
        )
    }

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {}

        override fun onDone(utteranceId: String?) {
            completeOnMain(utteranceId, TtsResult.Completed)
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            completeOnMain(utteranceId, TtsResult.Failed("음성 출력 중 오류가 발생했습니다."))
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            completeOnMain(utteranceId, TtsResult.Failed("음성 출력 중 오류가 발생했습니다."))
        }

        override fun onStop(utteranceId: String?, interrupted: Boolean) {
            completeOnMain(utteranceId, TtsResult.Stopped)
        }
    }

    private fun completeOnMain(utteranceId: String?, result: TtsResult) {
        mainHandler.post {
            if (utteranceId != null && utteranceId == activeUtteranceId) {
                activeUtteranceId = null
                val continuation = activeContinuation
                activeContinuation = null
                if (continuation != null && continuation.isActive) continuation.resume(result)
            }
        }
    }

    /** 해제된 뒤여도 다시 초기화를 시작하고, 초기화가 끝날 때까지 잠깐 기다린다. */
    override suspend fun awaitReady(timeoutMillis: Long): Boolean {
        ensureInitialized()
        val ready = withTimeoutOrNull(timeoutMillis) { isReady.filter { it }.first() }
        return ready ?: isReady.value
    }

    override suspend fun speak(text: String, language: AppLanguage, speed: TtsSpeed): TtsResult =
        speakLock.withLock {
            if (!awaitReady(SPEAK_READY_TIMEOUT_MS)) {
                return@withLock TtsResult.Failed("음성 출력 엔진을 사용할 수 없습니다.")
            }
            withContext(Dispatchers.Main.immediate) {
                val engine = tts
                if (engine == null || !lifecycle.isUsable) {
                    return@withContext TtsResult.Failed("음성 출력 엔진을 사용할 수 없습니다.")
                }
                if (text.isBlank()) return@withContext TtsResult.Completed

                val languageResult = try {
                    engine.setLanguage(language.locale)
                } catch (e: Exception) {
                    TextToSpeech.LANG_NOT_SUPPORTED
                }
                if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
                    languageResult == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    _availability.update { it + (language to false) }
                    return@withContext TtsResult.Unsupported(language)
                }
                _availability.update { it + (language to true) }
                try {
                    engine.setSpeechRate(speed.rate)
                } catch (_: Exception) {
                }

                val utteranceId = "kkabi-utterance-${utteranceCounter.incrementAndGet()}"
                suspendCancellableCoroutine<TtsResult> { continuation ->
                    activeUtteranceId = utteranceId
                    activeContinuation = continuation
                    continuation.invokeOnCancellation {
                        mainHandler.post {
                            if (activeUtteranceId == utteranceId) {
                                activeUtteranceId = null
                                activeContinuation = null
                                try {
                                    engine.stop()
                                } catch (_: Exception) {
                                }
                            }
                        }
                    }
                    val params = Bundle().apply {
                        putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
                    }
                    val result = try {
                        engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
                    } catch (e: Exception) {
                        TextToSpeech.ERROR
                    }
                    if (result == TextToSpeech.ERROR) {
                        activeUtteranceId = null
                        activeContinuation = null
                        if (continuation.isActive) {
                            continuation.resume(TtsResult.Failed("음성 출력을 시작하지 못했습니다."))
                        }
                    }
                }
            }
        }

    override fun stop() {
        mainHandler.post {
            val continuation = activeContinuation
            activeUtteranceId = null
            activeContinuation = null
            try {
                tts?.stop()
            } catch (_: Exception) {
            }
            if (continuation != null && continuation.isActive) continuation.resume(TtsResult.Stopped)
        }
    }

    override fun release() {
        runOnMain {
            val continuation = activeContinuation
            activeUtteranceId = null
            activeContinuation = null
            if (continuation != null && continuation.isActive) continuation.resume(TtsResult.Stopped)
            // 진행 중이던 초기화 콜백을 무효화하고, 다음 사용 때 다시 만들 수 있는 상태로 돌린다.
            lifecycle.onReleased()
            _isReady.value = false
            try {
                tts?.stop()
                tts?.shutdown()
            } catch (_: Exception) {
            }
            tts = null
        }
    }

    private companion object {
        /** TextToSpeech.setLanguage가 돌려주는 "음성 데이터 사용 가능" 결과들. */
        val SUPPORTED_LANGUAGE_RESULTS = setOf(
            TextToSpeech.LANG_AVAILABLE,
            TextToSpeech.LANG_COUNTRY_AVAILABLE,
            TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE,
        )

        /** speak()가 해제된 엔진을 다시 만들고 초기화될 때까지 기다리는 최대 시간. */
        const val SPEAK_READY_TIMEOUT_MS = 2_500L
    }
}
