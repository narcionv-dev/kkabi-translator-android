package com.kkabi.translator.di

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kkabi.translator.data.local.HistoryRepository
import com.kkabi.translator.data.local.PhraseRepository
import com.kkabi.translator.data.local.RoomHistoryRepository
import com.kkabi.translator.data.local.RoomPhraseRepository
import com.kkabi.translator.data.local.SettingsStore
import com.kkabi.translator.data.local.TranslatorDatabase
import com.kkabi.translator.data.local.createAppPreferences
import com.kkabi.translator.ocr.MlKitOcrEngine
import com.kkabi.translator.ocr.OcrEngine
import com.kkabi.translator.speech.AndroidSpeechRecognizer
import com.kkabi.translator.speech.AndroidTtsEngine
import com.kkabi.translator.speech.LanguageDetector
import com.kkabi.translator.speech.MlKitLanguageDetector
import com.kkabi.translator.speech.SpeechEngine
import com.kkabi.translator.speech.TtsEngine
import com.kkabi.translator.translation.MlKitTranslationEngine
import com.kkabi.translator.translation.TranslationEngine
import com.kkabi.translator.ui.camera.CameraViewModel
import com.kkabi.translator.ui.history.HistoryViewModel
import com.kkabi.translator.ui.main.MainViewModel
import com.kkabi.translator.ui.phrases.PhrasesViewModel
import com.kkabi.translator.ui.settings.SettingsViewModel
import com.kkabi.translator.util.AndroidConnectivityObserver
import com.kkabi.translator.util.ConnectivityObserver

/**
 * 앱 전역 의존성 컨테이너(수동 DI).
 *
 * 모든 엔진은 인터페이스로 꽂혀 있어 구현을 바꿔 끼울 수 있다.
 * 기본 구현: ML Kit 온디바이스 번역·언어 감지·OCR, Android SpeechRecognizer·TextToSpeech, Room, DataStore.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    private val database: TranslatorDatabase by lazy { TranslatorDatabase.create(appContext) }

    val historyRepository: HistoryRepository by lazy {
        RoomHistoryRepository(database.translationHistoryDao())
    }

    val phraseRepository: PhraseRepository by lazy {
        RoomPhraseRepository(database.phraseDao())
    }

    val settingsStore: SettingsStore by lazy { createAppPreferences(appContext) }

    val translationEngine: TranslationEngine by lazy { MlKitTranslationEngine(appContext) }

    val speechEngine: SpeechEngine by lazy { AndroidSpeechRecognizer(appContext) }

    val ttsEngine: TtsEngine by lazy { AndroidTtsEngine(appContext) }

    val languageDetector: LanguageDetector by lazy { MlKitLanguageDetector() }

    val ocrEngine: OcrEngine by lazy { MlKitOcrEngine() }

    val connectivityObserver: ConnectivityObserver by lazy { AndroidConnectivityObserver(appContext) }

    val mainViewModelFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            MainViewModel(
                settingsStore = settingsStore,
                historyRepository = historyRepository,
                translationEngine = translationEngine,
                speechEngine = speechEngine,
                languageDetector = languageDetector,
                ttsEngine = ttsEngine,
                connectivityObserver = connectivityObserver,
            )
        }
    }

    val cameraViewModelFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            CameraViewModel(
                ocrEngine = ocrEngine,
                translationEngine = translationEngine,
                historyRepository = historyRepository,
                ttsEngine = ttsEngine,
                settingsStore = settingsStore,
            )
        }
    }

    val historyViewModelFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            HistoryViewModel(
                historyRepository = historyRepository,
                ttsEngine = ttsEngine,
                settingsStore = settingsStore,
            )
        }
    }

    val phrasesViewModelFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            PhrasesViewModel(
                phraseRepository = phraseRepository,
                translationEngine = translationEngine,
                settingsStore = settingsStore,
                ttsEngine = ttsEngine,
                historyRepository = historyRepository,
            )
        }
    }

    val settingsViewModelFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            SettingsViewModel(
                settingsStore = settingsStore,
                historyRepository = historyRepository,
                translationEngine = translationEngine,
                ttsEngine = ttsEngine,
            )
        }
    }

    /** Activity가 실제로 끝날 때 TTS·음성 인식 자원을 정리한다(화면 회전 때는 유지). */
    fun release() {
        try {
            speechEngine.destroy()
        } catch (_: Exception) {
        }
        try {
            ttsEngine.release()
        } catch (_: Exception) {
        }
    }
}
