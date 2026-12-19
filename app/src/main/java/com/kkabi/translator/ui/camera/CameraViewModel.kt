package com.kkabi.translator.ui.camera

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kkabi.translator.data.local.HistoryRepository
import com.kkabi.translator.data.local.SettingsStore
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.ConversationItem
import com.kkabi.translator.ocr.OcrEngine
import com.kkabi.translator.ocr.OcrFailureReason
import com.kkabi.translator.ocr.OcrLanguageSupport
import com.kkabi.translator.ocr.OcrLine
import com.kkabi.translator.ocr.OcrLineMatcher
import com.kkabi.translator.ocr.OcrResult
import com.kkabi.translator.ocr.OcrTranslatedLine
import com.kkabi.translator.ocr.OcrTranslationOutcome
import com.kkabi.translator.speech.TtsEngine
import com.kkabi.translator.speech.TtsResult
import com.kkabi.translator.translation.ModelState
import com.kkabi.translator.translation.TranslationEngine
import com.kkabi.translator.util.decodeSampledBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class CameraPhase {
    /** 촬영 대기(미리보기). */
    IDLE,

    /** "텍스트를 분석하는 중..." */
    ANALYZING,

    /** "번역하는 중..." */
    TRANSLATING,

    /** 원문↔번역 1:1 결과 표시. */
    DONE,

    /** OCR·번역 실패. */
    ERROR,

    /** 러시아어처럼 사진 인식을 지원하지 않는 언어 안내. */
    UNSUPPORTED,
}

data class CameraUiState(
    /** 사진 속 글의 언어. */
    val photoLanguage: AppLanguage = AppLanguage.JAPANESE,
    /** 번역 목표 언어(사진 속 언어가 한국어면 상대 언어, 아니면 한국어). */
    val targetLanguage: AppLanguage = AppLanguage.KOREAN,
    val partnerLanguage: AppLanguage = AppLanguage.JAPANESE,
    val phase: CameraPhase = CameraPhase.IDLE,
    val message: String? = null,
    val lines: List<OcrTranslatedLine> = emptyList(),
    val missingModels: List<AppLanguage> = emptyList(),
    val modelStates: Map<AppLanguage, ModelState> = emptyMap(),
    val speakingLineIndex: Int? = null,
)

/**
 * 카메라 메뉴판·간판 번역 화면의 상태·동작.
 *
 * 흐름: 사진 촬영 → 텍스트 분석(ML Kit OCR) → 비트맵 즉시 해제 → 줄 정렬 → 줄별 번역(1:1) → 기록 저장.
 * 원본 사진 파일은 읽자마자 지우고 저장하지 않는다.
 */
class CameraViewModel(
    private val ocrEngine: OcrEngine,
    private val translationEngine: TranslationEngine,
    private val historyRepository: HistoryRepository,
    private val ttsEngine: TtsEngine,
    private val settingsStore: SettingsStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private var userPickedPhotoLanguage = false
    private var captureJob: Job? = null
    private var speakJob: Job? = null

    init {
        viewModelScope.launch {
            translationEngine.modelStates.collect { states ->
                _uiState.update { it.copy(modelStates = states) }
            }
        }
        viewModelScope.launch {
            settingsStore.settings.collect { settings ->
                if (!userPickedPhotoLanguage) {
                    applyPhotoLanguage(settings.partnerLanguage, settings.partnerLanguage, fromUser = false)
                } else {
                    _uiState.update { it.copy(partnerLanguage = settings.partnerLanguage) }
                }
            }
        }
    }

    fun selectPhotoLanguage(language: AppLanguage) {
        captureJob?.cancel()
        applyPhotoLanguage(language, _uiState.value.partnerLanguage, fromUser = true)
    }

    private fun applyPhotoLanguage(language: AppLanguage, partner: AppLanguage, fromUser: Boolean) {
        if (fromUser) userPickedPhotoLanguage = true
        val target = if (language == AppLanguage.KOREAN) partner else AppLanguage.KOREAN
        val supported = OcrLanguageSupport.isSupported(language)
        _uiState.update { state ->
            state.copy(
                photoLanguage = language,
                targetLanguage = target,
                partnerLanguage = partner,
                phase = when {
                    !supported -> CameraPhase.UNSUPPORTED
                    state.phase == CameraPhase.UNSUPPORTED -> CameraPhase.IDLE
                    else -> state.phase
                },
                message = when {
                    !supported -> OcrLanguageSupport.RUSSIAN_UNSUPPORTED_MESSAGE
                    state.phase == CameraPhase.UNSUPPORTED -> null
                    else -> state.message
                },
                lines = if (state.phase == CameraPhase.UNSUPPORTED || state.phase == CameraPhase.DONE) emptyList() else state.lines,
                missingModels = if (state.phase == CameraPhase.UNSUPPORTED) emptyList() else state.missingModels,
            )
        }
    }

    fun onCaptureFailed(detail: String?) {
        _uiState.update {
            it.copy(
                phase = CameraPhase.ERROR,
                message = "사진을 촬영하지 못했습니다. 다시 시도해 주세요.",
                lines = emptyList(),
                missingModels = emptyList(),
            )
        }
    }

    fun reset() {
        captureJob?.cancel()
        speakJob?.cancel()
        ttsEngine.stop()
        _uiState.update { state ->
            val supported = OcrLanguageSupport.isSupported(state.photoLanguage)
            state.copy(
                phase = if (supported) CameraPhase.IDLE else CameraPhase.UNSUPPORTED,
                message = if (supported) null else OcrLanguageSupport.RUSSIAN_UNSUPPORTED_MESSAGE,
                lines = emptyList(),
                missingModels = emptyList(),
                speakingLineIndex = null,
            )
        }
    }

    /** 촬영된 사진 파일을 읽어 OCR → 번역까지 진행한다. 파일은 읽는 즉시 지운다. */
    fun processCapturedFile(file: File) {
        if (captureJob?.isActive == true) return
        val state = _uiState.value
        val photoLanguage = state.photoLanguage
        val partner = state.partnerLanguage
        val targetLanguage = if (photoLanguage == AppLanguage.KOREAN) partner else AppLanguage.KOREAN

        if (!OcrLanguageSupport.isSupported(photoLanguage)) {
            file.delete()
            _uiState.update {
                it.copy(
                    phase = CameraPhase.UNSUPPORTED,
                    message = OcrLanguageSupport.RUSSIAN_UNSUPPORTED_MESSAGE,
                    lines = emptyList(),
                )
            }
            return
        }

        captureJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    phase = CameraPhase.ANALYZING,
                    message = "텍스트를 분석하는 중...",
                    lines = emptyList(),
                    missingModels = emptyList(),
                )
            }
            val bitmap: Bitmap? = withContext(Dispatchers.IO) {
                try {
                    decodeSampledBitmap(file, MAX_IMAGE_DIMENSION)
                } catch (e: Exception) {
                    null
                } finally {
                    file.delete()
                }
            }
            if (bitmap == null) {
                _uiState.update {
                    it.copy(phase = CameraPhase.ERROR, message = "사진을 불러오지 못했습니다. 다시 촬영해 주세요.")
                }
                return@launch
            }

            val ocrResult: OcrResult = try {
                ocrEngine.recognize(bitmap, photoLanguage)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                OcrResult.Failure(OcrFailureReason.ENGINE_ERROR, OcrLanguageSupport.NO_TEXT_MESSAGE)
            } finally {
                // [까비] 보완 1: OCR 직후 비트맵을 바로 해제해 메모리를 오래 잡지 않는다.
                if (!bitmap.isRecycled) bitmap.recycle()
            }

            when (ocrResult) {
                is OcrResult.Failure -> handleOcrFailure(ocrResult, photoLanguage)
                is OcrResult.Success -> {
                    val sorted = OcrLineMatcher.sortLines(ocrResult.lines).filter { it.text.isNotBlank() }
                    if (sorted.isEmpty()) {
                        _uiState.update {
                            it.copy(phase = CameraPhase.ERROR, message = OcrLanguageSupport.NO_TEXT_MESSAGE)
                        }
                    } else {
                        handleOcrLines(sorted, photoLanguage, targetLanguage)
                    }
                }
            }
        }
    }

    private fun handleOcrFailure(failure: OcrResult.Failure, photoLanguage: AppLanguage) {
        when (failure.reason) {
            OcrFailureReason.UNSUPPORTED_LANGUAGE -> _uiState.update {
                it.copy(
                    phase = CameraPhase.UNSUPPORTED,
                    message = OcrLanguageSupport.RUSSIAN_UNSUPPORTED_MESSAGE,
                )
            }

            else -> _uiState.update {
                it.copy(phase = CameraPhase.ERROR, message = failure.message)
            }
        }
    }

    /** 정렬된 OCR 줄을 1:1로 번역하고 기록에 저장한다(테스트에서 직접 호출할 수 있게 internal). */
    internal suspend fun handleOcrLines(
        lines: List<OcrLine>,
        photoLanguage: AppLanguage,
        targetLanguage: AppLanguage,
    ) {
        _uiState.update {
            it.copy(phase = CameraPhase.TRANSLATING, message = "번역하는 중...")
        }
        val sortedLines = OcrLineMatcher.sortLines(lines).filter { it.text.isNotBlank() }
        when (val outcome = OcrLineMatcher.translateLines(sortedLines, photoLanguage, targetLanguage, translationEngine)) {
            is OcrTranslationOutcome.Completed -> {
                val originalJoined = outcome.lines.joinToString("\n") { it.original }
                val translatedJoined = outcome.lines.joinToString("\n") { it.translated ?: it.original }
                val historyNotice = try {
                    historyRepository.add(
                        ConversationItem(
                            timestamp = System.currentTimeMillis(),
                            sourceLanguage = photoLanguage,
                            sourceText = originalJoined,
                            targetLanguage = targetLanguage,
                            translatedText = translatedJoined,
                        ),
                    )
                    null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    "대화 기록을 저장하지 못했습니다."
                }
                _uiState.update {
                    it.copy(
                        phase = CameraPhase.DONE,
                        message = historyNotice,
                        lines = outcome.lines,
                        missingModels = emptyList(),
                    )
                }
            }

            is OcrTranslationOutcome.MissingModel -> _uiState.update {
                it.copy(
                    phase = CameraPhase.ERROR,
                    message = "이 언어의 오프라인 번역 모델이 필요합니다. (${outcome.languages.joinToString(", ") { lang -> lang.koreanName }})",
                    lines = emptyList(),
                    missingModels = outcome.languages,
                )
            }

            is OcrTranslationOutcome.Failed -> _uiState.update {
                it.copy(phase = CameraPhase.ERROR, message = outcome.message, lines = emptyList())
            }
        }
    }

    fun downloadMissingModels() {
        val missing = _uiState.value.missingModels
        if (missing.isEmpty() || captureJob?.isActive == true) return
        captureJob = viewModelScope.launch {
            for (language in missing) {
                if (translationEngine.modelStates.value[language] == ModelState.Installed) continue
                try {
                    translationEngine.downloadModel(language)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(
                            phase = CameraPhase.ERROR,
                            message = e.message ?: "모델을 다운로드하지 못했습니다.",
                            missingModels = missing,
                        )
                    }
                    return@launch
                }
            }
            _uiState.update {
                it.copy(
                    phase = if (OcrLanguageSupport.isSupported(it.photoLanguage)) CameraPhase.IDLE else CameraPhase.UNSUPPORTED,
                    message = if (OcrLanguageSupport.isSupported(it.photoLanguage)) "모델을 내려받았습니다. 다시 촬영해 주세요." else it.message,
                    missingModels = emptyList(),
                )
            }
        }
    }

    fun speakLine(index: Int) {
        val state = _uiState.value
        val line = state.lines.getOrNull(index) ?: return
        val translation = line.translated
        val text = translation ?: line.original
        val language = if (translation != null) state.targetLanguage else state.photoLanguage
        speakJob?.cancel()
        ttsEngine.stop()
        speakJob = viewModelScope.launch {
            val ready = ttsEngine.awaitReady()
            if (!ready) {
                _uiState.update { it.copy(message = "음성 출력 엔진을 사용할 수 없습니다.") }
                return@launch
            }
            _uiState.update { it.copy(speakingLineIndex = index) }
            val result = try {
                ttsEngine.speak(text, language, settingsStore.current().ttsSpeed)
            } catch (e: CancellationException) {
                _uiState.update { it.copy(speakingLineIndex = null) }
                throw e
            } catch (e: Exception) {
                TtsResult.Failed("음성 출력 중 문제가 발생했습니다.")
            }
            _uiState.update { it.copy(speakingLineIndex = null) }
            when (result) {
                is TtsResult.Unsupported -> _uiState.update {
                    it.copy(message = "이 언어의 음성 출력을 사용할 수 없습니다. 설정 > TTS 음성 데이터 설치에서 음성 데이터를 설치해 주세요.")
                }

                is TtsResult.Failed -> _uiState.update {
                    it.copy(message = "${result.message} 설정 > TTS 음성 데이터 설치에서 음성 데이터를 확인해 주세요.")
                }

                else -> {}
            }
        }
    }

    override fun onCleared() {
        captureJob?.cancel()
        speakJob?.cancel()
        ttsEngine.stop()
        super.onCleared()
    }

    companion object {
        /** OCR에 넘기기 전 사진의 긴 변 최대 크기(메모리 상한). */
        const val MAX_IMAGE_DIMENSION = 2048
    }
}
