package com.kkabi.translator.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kkabi.translator.data.local.HistoryRepository
import com.kkabi.translator.data.local.SettingsStore
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.AppSettings
import com.kkabi.translator.domain.model.ConversationItem
import com.kkabi.translator.domain.model.FontScaleOption
import com.kkabi.translator.domain.model.InputMode
import com.kkabi.translator.domain.model.TranslationDirection
import com.kkabi.translator.domain.model.TranslationResult
import com.kkabi.translator.domain.model.TtsSpeed
import com.kkabi.translator.speech.AutoDecision
import com.kkabi.translator.speech.AutoLanguagePolicy
import com.kkabi.translator.speech.AutoRecognitionPolicy
import com.kkabi.translator.speech.DetectionReason
import com.kkabi.translator.speech.LanguageDetection
import com.kkabi.translator.speech.LanguageDetector
import com.kkabi.translator.speech.RecognitionAttempt
import com.kkabi.translator.speech.SpeechEngine
import com.kkabi.translator.speech.SpeechRecognitionError
import com.kkabi.translator.speech.TtsEngine
import com.kkabi.translator.speech.TtsResult
import com.kkabi.translator.translation.ModelState
import com.kkabi.translator.translation.TranslationEngine
import com.kkabi.translator.translation.TranslationException
import com.kkabi.translator.util.ConnectivityObserver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 메인 통역 화면의 상태·동작을 맡는다(MVVM).
 *
 * 흐름: 음성 인식 → 언어 감지(자동) → 번역 → 화면 표시 → 기록 저장 → TTS.
 * 화면 회전·설정 변경에도 상태가 유지되도록 모든 상태는 여기서 들고 있다.
 */
class MainViewModel(
    private val settingsStore: SettingsStore,
    private val historyRepository: HistoryRepository,
    private val translationEngine: TranslationEngine,
    private val speechEngine: SpeechEngine,
    private val languageDetector: LanguageDetector,
    private val ttsEngine: TtsEngine,
    private val connectivityObserver: ConnectivityObserver,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val autoLanguagePolicy = AutoLanguagePolicy()
    private var lastSpokenLanguage: AppLanguage = AppLanguage.KOREAN
    private var speechJob: Job? = null
    private var speechRunId = 0L
    private var speakingJob: Job? = null
    private var textInputJob: Job? = null

    init {
        // 화면에 들어올 때 이전에 해제된 TTS 엔진도 다시 초기화해 둔다(최근 앱 재진입 대비).
        ttsEngine.ensureInitialized()
        viewModelScope.launch {
            settingsStore.settings.collect { applySettings(it) }
        }
        viewModelScope.launch {
            translationEngine.modelStates.collect { states ->
                _uiState.update { it.copy(modelStates = states) }
            }
        }
        viewModelScope.launch {
            connectivityObserver.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
            }
        }
        viewModelScope.launch {
            ttsEngine.availability.collect { support ->
                if (support.isNotEmpty()) {
                    _uiState.update { it.copy(ttsSupport = support) }
                    persistTtsSupportIfChanged(support)
                }
            }
        }
        viewModelScope.launch {
            try {
                translationEngine.refreshModelStates()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
            maybeShowInitialModelPrompt()
        }
    }

    // ------------------------------------------------------------------ 설정 반영

    private fun applySettings(settings: AppSettings) {
        _uiState.update { state ->
            state.copy(
                partnerLanguage = settings.partnerLanguage,
                mode = settings.mode,
                manualDirection = settings.manualDirection,
                ttsSpeed = settings.ttsSpeed,
                fontScale = settings.fontScale,
                topLanguage = if (state.topText.isBlank()) settings.partnerLanguage else state.topLanguage,
                showInitialModelPrompt = if (settings.initialModelPromptDone) false else state.showInitialModelPrompt,
            )
        }
    }

    private suspend fun persistTtsSupportIfChanged(support: Map<AppLanguage, Boolean>) {
        val saved = settingsStore.current().ttsSupport
        if (saved != support) {
            try {
                settingsStore.setTtsSupport(support)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun maybeShowInitialModelPrompt() {
        val settings = settingsStore.current()
        val states = translationEngine.modelStates.value
        val ready = states[AppLanguage.JAPANESE] == ModelState.Installed &&
            states[AppLanguage.KOREAN] == ModelState.Installed
        if (!settings.initialModelPromptDone && !ready) {
            _uiState.update { it.copy(showInitialModelPrompt = true) }
        }
    }

    fun dismissInitialModelPrompt(downloadJapanese: Boolean) {
        _uiState.update { it.copy(showInitialModelPrompt = false) }
        viewModelScope.launch {
            try {
                settingsStore.setInitialModelPromptDone(true)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
            if (downloadJapanese) {
                downloadModels(listOf(AppLanguage.JAPANESE, AppLanguage.KOREAN))
            }
        }
    }

    // ------------------------------------------------------------------ 모델 관리

    fun downloadModel(language: AppLanguage) {
        viewModelScope.launch { downloadModels(listOf(language)) }
    }

    /** 지금 대화에 필요한 모델(상대 언어 + 한국어)을 내려받는다. */
    fun downloadPairModels() {
        val partner = _uiState.value.partnerLanguage
        viewModelScope.launch { downloadModels(listOf(partner, AppLanguage.KOREAN)) }
    }

    private suspend fun downloadModels(languages: List<AppLanguage>) {
        _uiState.update { it.copy(modelDownloadError = null) }
        for (language in languages.distinct()) {
            if (translationEngine.modelStates.value[language] == ModelState.Installed) continue
            try {
                translationEngine.downloadModel(language)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(modelDownloadError = e.message ?: "모델을 다운로드하지 못했습니다.")
                }
                return
            }
        }
    }

    fun dismissModelDownloadError() {
        _uiState.update { it.copy(modelDownloadError = null) }
    }

    // ------------------------------------------------------------------ 설정 조작

    fun setMode(mode: InputMode) {
        _uiState.update { it.copy(mode = mode) }
        if (mode == InputMode.AUTO) autoLanguagePolicy.reset()
        viewModelScope.launch {
            try {
                settingsStore.setMode(mode)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    fun setManualDirection(direction: TranslationDirection) {
        _uiState.update { it.copy(manualDirection = direction) }
        viewModelScope.launch {
            try {
                settingsStore.setManualDirection(direction)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    fun selectPartnerLanguage(language: AppLanguage) {
        if (language == AppLanguage.KOREAN) return
        autoLanguagePolicy.reset()
        _uiState.update { state ->
            state.copy(
                partnerLanguage = language,
                topLanguage = if (state.topText.isBlank()) language else state.topLanguage,
                showInitialModelPrompt = false,
            )
        }
        viewModelScope.launch {
            try {
                settingsStore.setPartnerLanguage(language)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    // ------------------------------------------------------------------ 권한

    fun onMicPermissionGranted() {
        _uiState.update { it.copy(micPermissionDenied = false) }
    }

    fun onMicPermissionDenied() {
        _uiState.update { it.copy(micPermissionDenied = true) }
    }

    // ------------------------------------------------------------------ 음성 통역

    fun startListening() {
        if (speechJob?.isActive == true) {
            stopListening()
            return
        }
        launchSpeechPipeline(directLanguage = null)
    }

    /** 상단 상대방 창의 180° `🎤 [상대언어] 말하기` 버튼: 상대 언어를 직접 지정해 듣는다. */
    fun startListeningAsPartner() = startListeningAs(_uiState.value.partnerLanguage)

    /**
     * [language]를 인식기 `EXTRA_LANGUAGE`로 직접 지정해 바로 듣는다(자동 재인식·언어 감지 없이 방향 확정).
     * 같은 언어로 듣는 중이면 중지하고, 다른 언어로 듣는 중이면 끊고 다시 시작한다.
     */
    fun startListeningAs(language: AppLanguage) {
        val current = _uiState.value.translationState
        val listeningSame = speechJob?.isActive == true &&
            current is TranslationUiState.Listening &&
            current.language == language
        if (listeningSame) {
            stopListening()
            return
        }
        launchSpeechPipeline(directLanguage = language)
    }

    private fun launchSpeechPipeline(directLanguage: AppLanguage?) {
        val runId = ++speechRunId
        speechJob?.cancel()
        speechEngine.cancel()
        speakingJob?.cancel()
        ttsEngine.stop()
        _uiState.update { it.copy(micPermissionDenied = false) }
        speechJob = viewModelScope.launch {
            try {
                runSpeechPipeline(directLanguage)
            } catch (e: CancellationException) {
                // 뒤이어 시작한 새 인식이 있으면 이전 작업의 정리로 새 상태를 지우지 않는다.
                if (runId == speechRunId) {
                    _uiState.update {
                        it.copy(
                            translationState = TranslationUiState.Idle,
                            isListening = false,
                            isTranslating = false,
                            isSpeaking = false,
                        )
                    }
                }
                throw e
            } catch (e: SpeechRecognitionError) {
                if (runId == speechRunId) {
                    _uiState.update { state ->
                        state.copy(
                            translationState = TranslationUiState.Error(kindFor(e), e.userMessage),
                            detection = if (e == SpeechRecognitionError.InsufficientPermission) DetectionUiState.FAILED else state.detection,
                            micPermissionDenied = state.micPermissionDenied || e == SpeechRecognitionError.InsufficientPermission,
                            isListening = false,
                            isTranslating = false,
                            isSpeaking = false,
                        )
                    }
                }
            } catch (e: Exception) {
                if (runId == speechRunId) {
                    _uiState.update {
                        it.copy(
                            translationState = TranslationUiState.Error(
                                TranslationErrorKind.UNKNOWN,
                                "문제가 발생했습니다. 다시 시도해 주세요.",
                            ),
                            isListening = false,
                            isTranslating = false,
                            isSpeaking = false,
                        )
                    }
                }
            }
        }
    }

    fun stopListening() {
        speechRunId++
        speechJob?.cancel()
        speechEngine.cancel()
        _uiState.update {
            it.copy(
                translationState = TranslationUiState.Idle,
                isListening = false,
                isTranslating = false,
                detection = DetectionUiState.NONE,
            )
        }
    }

    private suspend fun runSpeechPipeline(directLanguage: AppLanguage? = null) {
        val settings = settingsStore.current()
        val partner = _uiState.value.partnerLanguage

        if (directLanguage != null) {
            // 양방향 직접 말하기: 고른 언어를 인식기에 바로 지정하고 자동 감지 없이 번역한다.
            _uiState.update { it.copy(detection = DetectionUiState.NONE) }
            val attempt = recognize(directLanguage, secondAttempt = false)
            if (attempt.text.isBlank()) throw SpeechRecognitionError.NoMatch
            lastSpokenLanguage = directLanguage
            _uiState.update {
                it.copy(
                    detection = if (directLanguage == AppLanguage.KOREAN) {
                        DetectionUiState.KOREAN_DETECTED
                    } else {
                        DetectionUiState.PARTNER_DETECTED
                    },
                )
            }
            val target = if (directLanguage == AppLanguage.KOREAN) partner else AppLanguage.KOREAN
            translateAndPresent(attempt.text, directLanguage, target)
            return
        }

        val manual = settings.mode == InputMode.MANUAL
        val manualSource: AppLanguage?
        val firstLanguage: AppLanguage
        var firstRecognitionError: SpeechRecognitionError? = null

        if (manual) {
            manualSource = if (settings.manualDirection == TranslationDirection.KOREAN_TO_PARTNER) {
                AppLanguage.KOREAN
            } else {
                partner
            }
            firstLanguage = manualSource
            _uiState.update { it.copy(detection = DetectionUiState.NONE) }
        } else {
            manualSource = null
            firstLanguage = lastSpokenLanguage.takeIf { it == AppLanguage.KOREAN || it == partner } ?: AppLanguage.KOREAN
        }

        val first: RecognitionAttempt
        if (manual) {
            first = recognize(firstLanguage, secondAttempt = false)
        } else {
            // 자동 모드: 인식 언어가 상대와 달라 첫 인식이 실패(NoMatch 등)할 수 있다.
            // 그러면 반대 언어로 한 번 더 시도해 본다(아래 재인식 규칙과 같은 흐름).
            first = try {
                recognize(firstLanguage, secondAttempt = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: SpeechRecognitionError) {
                if (e == SpeechRecognitionError.InsufficientPermission) throw e
                firstRecognitionError = e
                RecognitionAttempt(
                    requestedLanguage = firstLanguage,
                    text = "",
                    recognitionConfidence = 0f,
                    detection = LanguageDetection(null, 0f, DetectionReason.NO_TEXT),
                )
            }
        }
        var best = first

        if (!manual && AutoRecognitionPolicy.needsSecondAttempt(first, partner)) {
            // [Muse] 의견: 짧거나 신뢰도가 낮은 첫 결과는 반대 언어로 한 번 더 인식해 비교한다.
            val otherLanguage = AutoRecognitionPolicy.secondAttemptLanguage(firstLanguage, partner)
            _uiState.update {
                it.copy(
                    translationState = TranslationUiState.Listening(otherLanguage, secondAttempt = true),
                    isListening = true,
                    detection = DetectionUiState.AUTO_WAITING,
                )
            }
            val second: RecognitionAttempt? = try {
                val result = speechEngine.recognize(otherLanguage)
                _uiState.update { it.copy(translationState = TranslationUiState.Recognizing(otherLanguage)) }
                val detection = languageDetector.detect(result.text)
                RecognitionAttempt(otherLanguage, result.text, result.confidence, detection)
            } catch (e: CancellationException) {
                throw e
            } catch (e: SpeechRecognitionError) {
                if (firstRecognitionError == null) firstRecognitionError = e
                null
            } catch (e: Exception) {
                null
            }
            best = AutoRecognitionPolicy.chooseBest(first, second, partner)
        }

        if (best.text.isBlank()) throw firstRecognitionError ?: SpeechRecognitionError.NoMatch

        if (manual && manualSource != null) {
            val source = manualSource
            val target = if (source == AppLanguage.KOREAN) partner else AppLanguage.KOREAN
            lastSpokenLanguage = source
            translateAndPresent(best.text, source, target)
            return
        }

        // 자동 모드: 감지 결과로 방향을 정한다.
        when (val decision = autoLanguagePolicy.evaluate(best.detection, partner)) {
            is AutoDecision.UseKorean -> {
                lastSpokenLanguage = AppLanguage.KOREAN
                _uiState.update { it.copy(detection = DetectionUiState.KOREAN_DETECTED) }
                translateAndPresent(best.text, AppLanguage.KOREAN, partner)
            }

            is AutoDecision.UsePartner -> {
                lastSpokenLanguage = partner
                _uiState.update { it.copy(detection = DetectionUiState.PARTNER_DETECTED) }
                translateAndPresent(best.text, partner, AppLanguage.KOREAN)
            }

            is AutoDecision.SwitchPartner -> {
                lastSpokenLanguage = decision.to
                _uiState.update { state ->
                    state.copy(
                        partnerLanguage = decision.to,
                        topLanguage = if (state.topText.isBlank()) decision.to else state.topLanguage,
                        detection = DetectionUiState.OTHER_DETECTED,
                    )
                }
                try {
                    settingsStore.setPartnerLanguage(decision.to)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
                translateAndPresent(
                    text = best.text,
                    source = decision.to,
                    target = AppLanguage.KOREAN,
                    extraNotice = "${decision.to.koreanName}로 자동 전환했습니다.",
                )
            }

            is AutoDecision.KeepCurrent -> {
                val partnerNow = _uiState.value.partnerLanguage
                _uiState.update { state ->
                    state.copy(
                        detection = DetectionUiState.FAILED,
                        isListening = false,
                        isTranslating = false,
                        isSpeaking = false,
                        translationState = TranslationUiState.Error(
                            kind = TranslationErrorKind.LANGUAGE_DETECT_FAILED,
                            message = "언어를 확실하게 감지하지 못했습니다. 현재 언어(한국어 ↔ ${partnerNow.koreanName})를 유지합니다. 직접 방향을 선택해 주세요.",
                            pendingText = best.text,
                        ),
                    )
                }
            }
        }
    }

    private suspend fun recognize(language: AppLanguage, secondAttempt: Boolean): RecognitionAttempt {
        _uiState.update {
            it.copy(
                translationState = TranslationUiState.Listening(language, secondAttempt),
                isListening = true,
                isTranslating = false,
                isSpeaking = false,
            )
        }
        val result = speechEngine.recognize(language)
        _uiState.update {
            it.copy(
                translationState = TranslationUiState.Recognizing(language),
                isListening = false,
            )
        }
        val detection = languageDetector.detect(result.text)
        return RecognitionAttempt(language, result.text, result.confidence, detection)
    }

    // ------------------------------------------------------------------ 번역·표시·기록·TTS

    private suspend fun translateAndPresent(
        text: String,
        source: AppLanguage,
        target: AppLanguage,
        extraNotice: String? = null,
    ) {
        _uiState.update {
            it.copy(
                translationState = TranslationUiState.Translating(source, target),
                isListening = false,
                isTranslating = true,
                isSpeaking = false,
            )
        }
        val result = try {
            translationEngine.translate(text, source, target)
        } catch (e: CancellationException) {
            throw e
        } catch (e: TranslationException) {
            _uiState.update {
                it.copy(
                    translationState = e.toErrorState(pendingText = text),
                    isListening = false,
                    isTranslating = false,
                    isSpeaking = false,
                )
            }
            return
        }

        val historyNotice = presentResult(result)
        val notice = listOfNotNull(extraNotice, historyNotice).joinToString(" ").takeIf { it.isNotEmpty() }
        val success = TranslationUiState.Success(
            sourceLanguage = result.sourceLanguage,
            targetLanguage = result.targetLanguage,
            sourceText = result.sourceText,
            translatedText = result.translatedText,
            notice = notice,
        )
        _uiState.update {
            it.copy(
                translationState = success,
                lastSuccess = success,
                isListening = false,
                isTranslating = false,
            )
        }
        speakTranslation(result.translatedText, result.targetLanguage, success)
    }

    /** 상단(상대 언어)·하단(한국어) 표시를 갱신하고 기록을 저장한다. 기록 저장 실패 시 안내 문구를 돌려준다. */
    private suspend fun presentResult(result: TranslationResult): String? {
        val topText: String
        val topLanguage: AppLanguage
        val bottomText: String
        if (result.targetLanguage == AppLanguage.KOREAN) {
            topText = result.sourceText
            topLanguage = result.sourceLanguage
            bottomText = result.translatedText
        } else {
            topText = result.translatedText
            topLanguage = result.targetLanguage
            bottomText = result.sourceText
        }
        _uiState.update {
            it.copy(
                topText = topText,
                topLanguage = topLanguage,
                bottomText = bottomText,
                bottomLanguage = AppLanguage.KOREAN,
            )
        }
        return try {
            historyRepository.add(
                ConversationItem(
                    timestamp = result.timestamp,
                    sourceLanguage = result.sourceLanguage,
                    sourceText = result.sourceText,
                    targetLanguage = result.targetLanguage,
                    translatedText = result.translatedText,
                ),
            )
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "대화 기록을 저장하지 못했습니다."
        }
    }

    private fun speakTranslation(
        text: String,
        language: AppLanguage,
        successState: TranslationUiState.Success,
    ) {
        speakingJob?.cancel()
        speakingJob = viewModelScope.launch {
            val ready = ttsEngine.awaitReady()
            _uiState.update {
                it.copy(
                    translationState = TranslationUiState.Speaking(language),
                    isSpeaking = true,
                )
            }
            val result: TtsResult = if (!ready) {
                TtsResult.Failed("음성 출력 엔진을 사용할 수 없습니다.")
            } else {
                try {
                    ttsEngine.speak(text, language, settingsStore.current().ttsSpeed)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    TtsResult.Failed("음성 출력 중 문제가 발생했습니다.")
                }
            }
            val ttsNotice = ttsNoticeFor(result)
            val mergedNotice = mergeNotice(successState.notice, ttsNotice)
            val updated = successState.copy(notice = mergedNotice)
            _uiState.update {
                it.copy(
                    translationState = updated,
                    lastSuccess = updated,
                    isSpeaking = false,
                )
            }
        }
    }

    fun replayTop() {
        replay(_uiState.value.topText, _uiState.value.topLanguage)
    }

    fun replayBottom() {
        replay(_uiState.value.bottomText, AppLanguage.KOREAN)
    }

    private fun replay(text: String, language: AppLanguage) {
        if (text.isBlank()) return
        val restoreState = _uiState.value.lastSuccess
        speakingJob?.cancel()
        speakingJob = viewModelScope.launch {
            val ready = ttsEngine.awaitReady()
            _uiState.update {
                it.copy(
                    translationState = TranslationUiState.Speaking(language),
                    isSpeaking = true,
                )
            }
            val result: TtsResult = if (!ready) {
                TtsResult.Failed("음성 출력 엔진을 사용할 수 없습니다.")
            } else {
                try {
                    ttsEngine.speak(text, language, settingsStore.current().ttsSpeed)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    TtsResult.Failed("음성 출력 중 문제가 발생했습니다.")
                }
            }
            val ttsNotice = ttsNoticeFor(result)
            val restored: TranslationUiState = when (restoreState) {
                null -> TranslationUiState.Idle
                else -> restoreState.copy(notice = mergeNotice(restoreState.notice, ttsNotice))
            }
            _uiState.update {
                it.copy(
                    translationState = restored,
                    lastSuccess = if (restored is TranslationUiState.Success) restored else it.lastSuccess,
                    isSpeaking = false,
                )
            }
        }
    }

    private fun ttsNoticeFor(result: TtsResult): String? = when (result) {
        TtsResult.Completed, TtsResult.Stopped -> null
        is TtsResult.Unsupported ->
            "이 언어의 음성 출력을 사용할 수 없습니다. 설정 > TTS 음성 데이터 설치에서 음성 데이터를 설치해 주세요."

        is TtsResult.Failed ->
            "${result.message} 설정 > TTS 음성 데이터 설치에서 음성 데이터를 확인해 주세요."
    }

    private fun mergeNotice(existing: String?, added: String?): String? {
        if (added == null) return existing
        if (existing.isNullOrBlank()) return added
        if (existing.contains(added)) return existing
        return "$existing $added"
    }

    /** 자동 감지 실패 뒤 사용자가 방향을 골라 다시 번역할 때. */
    fun retryPendingAs(sourceLanguage: AppLanguage) {
        val pending = (_uiState.value.translationState as? TranslationUiState.Error)?.pendingText ?: return
        val partner = _uiState.value.partnerLanguage
        val source = if (sourceLanguage == AppLanguage.KOREAN) AppLanguage.KOREAN else partner
        val target = if (source == AppLanguage.KOREAN) partner else AppLanguage.KOREAN
        lastSpokenLanguage = source
        speechJob?.cancel()
        speechJob = viewModelScope.launch {
            try {
                _uiState.update {
                    it.copy(
                        detection = if (source == AppLanguage.KOREAN) {
                            DetectionUiState.KOREAN_DETECTED
                        } else {
                            DetectionUiState.PARTNER_DETECTED
                        },
                    )
                }
                translateAndPresent(pending, source, target)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        translationState = TranslationUiState.Error(
                            TranslationErrorKind.UNKNOWN,
                            "문제가 발생했습니다. 다시 시도해 주세요.",
                        ),
                        isListening = false,
                        isTranslating = false,
                    )
                }
            }
        }
    }

    // ------------------------------------------------------------------ 텍스트 대체 입력

    fun openTextInput() {
        _uiState.update {
            it.copy(
                showTextInputDialog = true,
                textInputResult = null,
                textInputError = null,
            )
        }
    }

    fun closeTextInput() {
        textInputJob?.cancel()
        _uiState.update { it.copy(showTextInputDialog = false) }
    }

    fun updateTextInput(text: String) {
        _uiState.update { it.copy(textInputDraft = text, textInputError = null) }
    }

    fun setTextInputDirection(direction: TranslationDirection) {
        _uiState.update { it.copy(manualDirection = direction) }
        viewModelScope.launch {
            try {
                settingsStore.setManualDirection(direction)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    fun submitTextInput() {
        val state = _uiState.value
        val draft = state.textInputDraft.trim()
        if (draft.isEmpty()) {
            _uiState.update { it.copy(textInputError = "번역할 내용을 입력해 주세요.") }
            return
        }
        val partner = state.partnerLanguage
        val direction = state.manualDirection
        val source = if (direction == TranslationDirection.KOREAN_TO_PARTNER) AppLanguage.KOREAN else partner
        val target = if (source == AppLanguage.KOREAN) partner else AppLanguage.KOREAN

        speakingJob?.cancel()
        ttsEngine.stop()
        textInputJob?.cancel()
        textInputJob = viewModelScope.launch {
            try {
                val result = translationEngine.translate(draft, source, target)
                val historyNotice = presentResult(result)
                val success = TranslationUiState.Success(
                    sourceLanguage = result.sourceLanguage,
                    targetLanguage = result.targetLanguage,
                    sourceText = result.sourceText,
                    translatedText = result.translatedText,
                    notice = historyNotice,
                )
                _uiState.update {
                    it.copy(
                        textInputResult = result,
                        textInputError = null,
                        translationState = success,
                        lastSuccess = success,
                        isListening = false,
                        isTranslating = false,
                    )
                }
                speakTranslation(result.translatedText, result.targetLanguage, success)
            } catch (e: CancellationException) {
                throw e
            } catch (e: TranslationException) {
                val errorState = e.toErrorState(pendingText = draft)
                _uiState.update {
                    it.copy(
                        textInputError = errorState.message,
                        translationState = errorState,
                        isListening = false,
                        isTranslating = false,
                    )
                }
            }
        }
    }

    // ------------------------------------------------------------------ 정리

    override fun onCleared() {
        speechRunId++
        speechJob?.cancel()
        speakingJob?.cancel()
        textInputJob?.cancel()
        speechEngine.destroy()
        ttsEngine.stop()
        super.onCleared()
    }

    private fun kindFor(error: SpeechRecognitionError): TranslationErrorKind = when (error) {
        SpeechRecognitionError.InsufficientPermission -> TranslationErrorKind.PERMISSION_DENIED
        SpeechRecognitionError.NoMatch,
        SpeechRecognitionError.NoSpeech,
        SpeechRecognitionError.LanguageUnavailable,
        SpeechRecognitionError.Unavailable,
        -> TranslationErrorKind.NO_SPEECH

        else -> TranslationErrorKind.SPEECH_FAILED
    }

    private fun TranslationException.toErrorState(pendingText: String? = null): TranslationUiState.Error =
        when (this) {
            is TranslationException.MissingModel -> TranslationUiState.Error(
                kind = TranslationErrorKind.MISSING_MODEL,
                message = message ?: "이 언어의 오프라인 번역 모델이 필요합니다.",
                pendingText = pendingText,
                missingLanguages = languages,
            )

            is TranslationException.ModelDownloadFailed -> TranslationUiState.Error(
                kind = TranslationErrorKind.TRANSLATION_FAILED,
                message = message ?: "모델을 다운로드하지 못했습니다.",
                pendingText = pendingText,
            )

            is TranslationException.ModelDeleteFailed -> TranslationUiState.Error(
                kind = TranslationErrorKind.UNKNOWN,
                message = message ?: "모델을 삭제하지 못했습니다.",
                pendingText = pendingText,
            )

            TranslationException.EmptyInput -> TranslationUiState.Error(
                kind = TranslationErrorKind.TRANSLATION_FAILED,
                message = message ?: "번역할 내용을 입력해 주세요.",
                pendingText = pendingText,
            )

            is TranslationException.EngineError -> TranslationUiState.Error(
                kind = TranslationErrorKind.TRANSLATION_FAILED,
                message = message ?: "번역하지 못했습니다. 다시 시도해 주세요.",
                pendingText = pendingText,
            )
        }
}
