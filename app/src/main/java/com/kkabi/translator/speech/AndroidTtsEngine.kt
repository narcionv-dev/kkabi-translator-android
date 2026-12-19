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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

/**
 * Android [TextToSpeech] 기반 음성 출력 엔진.
 *
 * · 초기화가 끝나면 6개 언어의 음성 데이터 보유 여부를 바로 확인해 [availability]에 담는다(첫 실행 확인).
 * · [speak]는 재생이 끝나거나 멈추거나 오류가 나면 결과를 돌려주는 suspend 함수다.
 * · 호출이 겹치면 이전 발화는 취소된다(QUEUE_FLUSH + 이전 continuation 정리).
 */
class AndroidTtsEngine(context: Context) : TtsEngine {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _isReady = MutableStateFlow(false)
    override val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _availability = MutableStateFlow<Map<AppLanguage, Boolean>>(emptyMap())
    override val availability: StateFlow<Map<AppLanguage, Boolean>> = _availability.asStateFlow()

    private var tts: TextToSpeech? = null
    private var initialized = false
    private var activeUtteranceId: String? = null
    private var activeContinuation: CancellableContinuation<TtsResult>? = null
    private val utteranceCounter = AtomicInteger(0)
    private val speakLock = Mutex()

    init {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            createTts()
        } else {
            mainHandler.post { createTts() }
        }
    }

    private fun createTts() {
        try {
            tts = TextToSpeech(appContext) { status -> onInit(status) }
        } catch (e: Exception) {
            _isReady.value = false
        }
    }

    private fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            _isReady.value = false
            return
        }
        val engine = tts ?: return
        engine.setOnUtteranceProgressListener(progressListener)
        initialized = true
        probeAvailability(engine)
        _isReady.value = true
    }

    /** 6개 언어에 대해 음성 데이터가 있는지 확인한다(기기 TTS 설정을 바꾸지 않고 가능 여부만 읽는다). */
    private fun probeAvailability(engine: TextToSpeech) {
        val support = AppLanguage.entries.associateWith { language ->
            val result = try {
                engine.setLanguage(language.locale)
            } catch (e: Exception) {
                TextToSpeech.LANG_NOT_SUPPORTED
            }
            result == TextToSpeech.LANG_AVAILABLE ||
                result == TextToSpeech.LANG_COUNTRY_AVAILABLE ||
                result == TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE
        }
        _availability.value = support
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

    override suspend fun speak(text: String, language: AppLanguage, speed: TtsSpeed): TtsResult =
        speakLock.withLock {
            withContext(Dispatchers.Main.immediate) {
                val engine = tts
                if (engine == null || !initialized) {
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
        mainHandler.post {
            val continuation = activeContinuation
            activeUtteranceId = null
            activeContinuation = null
            if (continuation != null && continuation.isActive) continuation.resume(TtsResult.Stopped)
            initialized = false
            _isReady.value = false
            try {
                tts?.stop()
                tts?.shutdown()
            } catch (_: Exception) {
            }
            tts = null
        }
    }
}
