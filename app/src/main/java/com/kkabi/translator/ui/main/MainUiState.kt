package com.kkabi.translator.ui.main

import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.FontScaleOption
import com.kkabi.translator.domain.model.InputMode
import com.kkabi.translator.domain.model.TranslationDirection
import com.kkabi.translator.domain.model.TranslationResult
import com.kkabi.translator.domain.model.TtsSpeed
import com.kkabi.translator.translation.ModelState

/** 메인 화면의 번역 진행 상태([민균] 프롬프트 24번). */
sealed interface TranslationUiState {
    data object Idle : TranslationUiState

    data class Listening(
        val language: AppLanguage,
        /** [Muse] 의견: 자동 모드에서 반대 언어로 한 번 더 듣는 중인지. */
        val secondAttempt: Boolean = false,
    ) : TranslationUiState

    data class Recognizing(val language: AppLanguage) : TranslationUiState

    data class Translating(val source: AppLanguage, val target: AppLanguage) : TranslationUiState

    data class Speaking(val language: AppLanguage) : TranslationUiState

    data class Success(
        val sourceLanguage: AppLanguage,
        val targetLanguage: AppLanguage,
        val sourceText: String,
        val translatedText: String,
        /** 번역은 성공했지만 함께 알릴 안내(TTS 미지원·기록 저장 실패·자동 언어 전환 등). */
        val notice: String? = null,
    ) : TranslationUiState

    data class Error(
        val kind: TranslationErrorKind,
        val message: String,
        /** 언어 감지 실패 등에서 사용자가 직접 방향을 골라 다시 번역할 수 있게 남겨 둔 글. */
        val pendingText: String? = null,
        val missingLanguages: List<AppLanguage> = emptyList(),
    ) : TranslationUiState {
        val showDownloadAction: Boolean get() = missingLanguages.isNotEmpty()
    }
}

enum class TranslationErrorKind {
    PERMISSION_DENIED,
    SPEECH_FAILED,
    NO_SPEECH,
    LANGUAGE_DETECT_FAILED,
    MISSING_MODEL,
    TRANSLATION_FAILED,
    UNKNOWN,
}

/** 자동 감지 상태 표시(프롬프트 7번: 자동 감지 중 / 한국어 감지 / 일본어 감지 / 언어 감지 실패). */
enum class DetectionUiState {
    NONE,
    AUTO_WAITING,
    KOREAN_DETECTED,
    PARTNER_DETECTED,
    OTHER_DETECTED,
    FAILED,
}

/** 메인 화면 전체 상태. 화면 회전·설정 변경에도 ViewModel이 이 값을 들고 있다. */
data class MainUiState(
    val partnerLanguage: AppLanguage = AppLanguage.JAPANESE,
    val mode: InputMode = InputMode.AUTO,
    val manualDirection: TranslationDirection = TranslationDirection.KOREAN_TO_PARTNER,
    val ttsSpeed: TtsSpeed = TtsSpeed.NORMAL,
    val fontScale: FontScaleOption = FontScaleOption.LARGE,
    val translationState: TranslationUiState = TranslationUiState.Idle,
    val lastSuccess: TranslationUiState.Success? = null,
    /** 상단 영역: 항상 상대 언어 글(상대가 180도 돌려 읽는다). */
    val topText: String = "",
    val topLanguage: AppLanguage = AppLanguage.JAPANESE,
    /** 하단 영역: 항상 한국어 글. */
    val bottomText: String = "",
    val bottomLanguage: AppLanguage = AppLanguage.KOREAN,
    val detection: DetectionUiState = DetectionUiState.NONE,
    val isListening: Boolean = false,
    val isTranslating: Boolean = false,
    val isSpeaking: Boolean = false,
    val micPermissionDenied: Boolean = false,
    /** 가운데 `🎤 말하기` 버튼(자동 모드)으로 시작한 연속 대화(자동 턴 교대)가 진행 중인지. */
    val isContinuousConversation: Boolean = false,
    val showTextInputDialog: Boolean = false,
    val textInputDraft: String = "",
    val textInputResult: TranslationResult? = null,
    val textInputError: String? = null,
    val modelStates: Map<AppLanguage, ModelState> = emptyMap(),
    val modelDownloadError: String? = null,
    val isOnline: Boolean = true,
    val ttsSupport: Map<AppLanguage, Boolean> = emptyMap(),
    val showInitialModelPrompt: Boolean = false,
) {
    val isBusy: Boolean get() = isListening || isTranslating || isSpeaking

    /** 지금 대화에 필요한데 아직 설치되지 않은 모델(한국어 + 상대 언어). */
    val missingModelsForPair: List<AppLanguage>
        get() = listOf(AppLanguage.KOREAN, partnerLanguage)
            .distinct()
            .filter { modelStates[it] != ModelState.Installed }

    val isDownloadingPairModel: Boolean
        get() = listOf(AppLanguage.KOREAN, partnerLanguage).any { modelStates[it] == ModelState.Downloading }

    /** 선택한 상대 언어의 TTS 사용 가능 여부. 아직 확인 전이면 null. */
    val partnerTtsSupported: Boolean? get() = ttsSupport[partnerLanguage]

    /** 지금 [language]로 듣고 있는 중인지(상단 상대방 말하기 버튼 표시용). */
    fun isListeningIn(language: AppLanguage): Boolean {
        val current = translationState
        return isListening && current is TranslationUiState.Listening && current.language == language
    }
}
