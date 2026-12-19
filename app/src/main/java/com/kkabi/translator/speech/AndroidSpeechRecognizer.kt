package com.kkabi.translator.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.kkabi.translator.domain.model.AppLanguage
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Android [SpeechRecognizer] 기반 음성 인식 엔진.
 *
 * · 인식 언어는 한 번에 하나만 지정할 수 있다(RecognizerIntent.EXTRA_LANGUAGE).
 * · 실제 인식은 기기·설치된 음성 서비스에 따라 기기 안에서 처리되거나 원격 서버를 쓸 수 있다.
 *   (앱 안내·README에 명시. 별도 설정으로 OFF/ON을 강제하지 않고 기기 기본값을 따른다.)
 * · 호출마다 SpeechRecognizer를 만들고 결과·오류·취소 시 즉시 destroy() 해 자원을 정리한다.
 */
class AndroidSpeechRecognizer(context: Context) : SpeechEngine {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var activeRecognizer: SpeechRecognizer? = null
    private var activeContinuation: CancellableContinuation<SpeechRecognitionResult>? = null

    override fun isAvailable(): Boolean =
        try {
            SpeechRecognizer.isRecognitionAvailable(appContext)
        } catch (e: Exception) {
            false
        }

    override suspend fun recognize(language: AppLanguage): SpeechRecognitionResult {
        if (!isAvailable()) throw SpeechRecognitionError.Unavailable
        return withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine { continuation ->
                val recognizer = try {
                    SpeechRecognizer.createSpeechRecognizer(appContext)
                } catch (e: Exception) {
                    continuation.resumeWithException(SpeechRecognitionError.Unknown(e.message))
                    return@suspendCancellableCoroutine
                }
                activeRecognizer = recognizer
                activeContinuation = continuation
                var finished = false

                fun finish(result: Result<SpeechRecognitionResult>) {
                    if (finished) return
                    finished = true
                    if (activeRecognizer === recognizer) activeRecognizer = null
                    if (activeContinuation === continuation) activeContinuation = null
                    try {
                        recognizer.destroy()
                    } catch (_: Exception) {
                    }
                    if (!continuation.isActive) return
                    result.fold(
                        onSuccess = { continuation.resume(it) },
                        onFailure = { continuation.resumeWithException(it) },
                    )
                }

                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}

                    override fun onResults(results: Bundle?) {
                        val texts = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                        val scores = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
                        val text = texts.firstOrNull()?.trim().orEmpty()
                        if (text.isEmpty()) {
                            finish(Result.failure(SpeechRecognitionError.NoMatch))
                        } else {
                            val confidence = scores?.firstOrNull()?.coerceIn(0f, 1f) ?: 0f
                            finish(Result.success(SpeechRecognitionResult(text, confidence, texts.drop(1))))
                        }
                    }

                    override fun onError(error: Int) {
                        finish(Result.failure(mapError(error)))
                    }
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.bcp47)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.bcp47)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
                }

                continuation.invokeOnCancellation {
                    mainHandler.post {
                        if (activeRecognizer === recognizer) activeRecognizer = null
                        if (activeContinuation === continuation) activeContinuation = null
                        try {
                            recognizer.cancel()
                        } catch (_: Exception) {
                        }
                        try {
                            recognizer.destroy()
                        } catch (_: Exception) {
                        }
                    }
                }

                try {
                    recognizer.startListening(intent)
                } catch (e: Exception) {
                    finish(Result.failure(SpeechRecognitionError.Unknown(e.message)))
                }
            }
        }
    }

    override fun cancel() {
        mainHandler.post {
            val recognizer = activeRecognizer
            val continuation = activeContinuation
            activeRecognizer = null
            activeContinuation = null
            if (recognizer != null) {
                try {
                    recognizer.cancel()
                } catch (_: Exception) {
                }
                try {
                    recognizer.destroy()
                } catch (_: Exception) {
                }
            }
            if (continuation != null && continuation.isActive) continuation.cancel()
        }
    }

    override fun destroy() = cancel()

    private fun mapError(error: Int): SpeechRecognitionError = when (error) {
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> SpeechRecognitionError.InsufficientPermission
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
        -> SpeechRecognitionError.Network

        SpeechRecognizer.ERROR_NO_MATCH -> SpeechRecognitionError.NoMatch
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> SpeechRecognitionError.NoSpeech
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> SpeechRecognitionError.Busy
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
        -> SpeechRecognitionError.LanguageUnavailable

        else -> SpeechRecognitionError.Unknown(detail = "code=$error")
    }
}
