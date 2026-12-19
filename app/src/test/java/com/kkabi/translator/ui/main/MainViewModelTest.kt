package com.kkabi.translator.ui.main

import com.kkabi.translator.MainDispatcherRule
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.AppSettings
import com.kkabi.translator.domain.model.FontScaleOption
import com.kkabi.translator.domain.model.InputMode
import com.kkabi.translator.domain.model.TranslationDirection
import com.kkabi.translator.domain.model.TtsSpeed
import com.kkabi.translator.fakes.FakeConnectivityObserver
import com.kkabi.translator.fakes.FakeHistoryRepository
import com.kkabi.translator.fakes.FakeLanguageDetector
import com.kkabi.translator.fakes.FakeSpeechEngine
import com.kkabi.translator.fakes.FakeTranslationEngine
import com.kkabi.translator.fakes.FakeTtsEngine
import com.kkabi.translator.fakes.InMemorySettingsStore
import com.kkabi.translator.speech.DetectionReason
import com.kkabi.translator.speech.LanguageDetection
import com.kkabi.translator.speech.SpeechRecognitionError
import com.kkabi.translator.speech.TtsResult
import com.kkabi.translator.translation.ModelState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MainViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun manualSettings(
        direction: TranslationDirection = TranslationDirection.KOREAN_TO_PARTNER,
        partner: AppLanguage = AppLanguage.JAPANESE,
    ) = AppSettings(
        mode = InputMode.MANUAL,
        manualDirection = direction,
        partnerLanguage = partner,
        initialModelPromptDone = true,
    )

    private fun autoSettings(partner: AppLanguage = AppLanguage.JAPANESE) = AppSettings(
        mode = InputMode.AUTO,
        partnerLanguage = partner,
        initialModelPromptDone = true,
    )

    private class Fixture(
        settings: AppSettings,
        val settingsStore: InMemorySettingsStore = InMemorySettingsStore(settings),
        val history: FakeHistoryRepository = FakeHistoryRepository(),
        val engine: FakeTranslationEngine = FakeTranslationEngine(),
        val speech: FakeSpeechEngine = FakeSpeechEngine(),
        val detector: FakeLanguageDetector = FakeLanguageDetector(),
        val tts: FakeTtsEngine = FakeTtsEngine(),
        val connectivity: FakeConnectivityObserver = FakeConnectivityObserver(),
    ) {
        val viewModel = MainViewModel(
            settingsStore = settingsStore,
            historyRepository = history,
            translationEngine = engine,
            speechEngine = speech,
            languageDetector = detector,
            ttsEngine = tts,
            connectivityObserver = connectivity,
        )
    }

    // ------------------------------------------------------------------ 수동 모드 · 6개 언어 방향

    @Test
    fun `manual Korean to Japanese translates and shows both areas`() = runTest {
        val f = Fixture(manualSettings(TranslationDirection.KOREAN_TO_PARTNER, AppLanguage.JAPANESE))
        f.speech.enqueue(AppLanguage.KOREAN, "안녕하세요")

        f.viewModel.startListening()

        val state = f.viewModel.uiState.value
        assertTrue(state.translationState is TranslationUiState.Success)
        assertEquals("[ja] 안녕하세요", state.topText)
        assertEquals(AppLanguage.JAPANESE, state.topLanguage)
        assertEquals("안녕하세요", state.bottomText)
        assertEquals(AppLanguage.KOREAN, state.bottomLanguage)
        assertEquals(listOf(AppLanguage.KOREAN), f.speech.requestedLanguages)
        assertFalse(state.isListening)
        assertFalse(state.isTranslating)
        assertFalse(state.isSpeaking)

        assertEquals(1, f.history.items.size)
        val saved = f.history.items.first()
        assertEquals(AppLanguage.KOREAN, saved.sourceLanguage)
        assertEquals("안녕하세요", saved.sourceText)
        assertEquals(AppLanguage.JAPANESE, saved.targetLanguage)
        assertEquals("[ja] 안녕하세요", saved.translatedText)

        assertEquals(1, f.tts.spoken.size)
        assertEquals("[ja] 안녕하세요", f.tts.spoken[0].first)
        assertEquals(AppLanguage.JAPANESE, f.tts.spoken[0].second)
        assertEquals(TtsSpeed.NORMAL, f.tts.spoken[0].third)
    }

    @Test
    fun `manual Japanese to Korean shows recognized partner text on top and Korean below`() = runTest {
        val f = Fixture(manualSettings(TranslationDirection.PARTNER_TO_KOREAN, AppLanguage.JAPANESE))
        f.speech.enqueue(AppLanguage.JAPANESE, "ありがとう")

        f.viewModel.startListening()

        val state = f.viewModel.uiState.value
        assertTrue(state.translationState is TranslationUiState.Success)
        assertEquals("ありがとう", state.topText)
        assertEquals(AppLanguage.JAPANESE, state.topLanguage)
        assertEquals("[ko] ありがとう", state.bottomText)
        assertEquals(listOf(AppLanguage.JAPANESE), f.speech.requestedLanguages)
        val saved = f.history.items.first()
        assertEquals(AppLanguage.JAPANESE, saved.sourceLanguage)
        assertEquals("[ko] ありがとう", saved.translatedText)
        assertEquals(AppLanguage.KOREAN, f.tts.spoken.first().second)
    }

    @Test
    fun `both directions work for all five partner languages`() = runTest {
        AppLanguage.PARTNER_LANGUAGES.forEach { partner ->
            // 한국어 → 상대 언어
            val forward = Fixture(manualSettings(TranslationDirection.KOREAN_TO_PARTNER, partner))
            forward.speech.enqueue(AppLanguage.KOREAN, "감사합니다")
            forward.viewModel.startListening()
            val forwardState = forward.viewModel.uiState.value
            assertTrue("$partner 한국어→상대", forwardState.translationState is TranslationUiState.Success)
            assertEquals("[${partner.mlKitTag}] 감사합니다", forwardState.topText)
            assertEquals(partner, forwardState.topLanguage)
            assertEquals("감사합니다", forwardState.bottomText)
            assertEquals(listOf(Triple("감사합니다", AppLanguage.KOREAN, partner)), forward.engine.translateCalls.map { Triple(it.first, it.second, it.third) })
            assertEquals(partner, forward.tts.spoken.first().second)

            // 상대 언어 → 한국어
            val backward = Fixture(manualSettings(TranslationDirection.PARTNER_TO_KOREAN, partner))
            val sample = "sample-${partner.mlKitTag}"
            backward.speech.enqueue(partner, sample)
            backward.viewModel.startListening()
            val backwardState = backward.viewModel.uiState.value
            assertTrue("$partner 상대→한국어", backwardState.translationState is TranslationUiState.Success)
            assertEquals(sample, backwardState.topText)
            assertEquals(partner, backwardState.topLanguage)
            assertEquals("[ko] $sample", backwardState.bottomText)
            assertEquals(AppLanguage.KOREAN, backward.tts.spoken.first().second)
            assertEquals(partner, backward.history.items.first().sourceLanguage)
            assertEquals(AppLanguage.KOREAN, backward.history.items.first().targetLanguage)
        }
    }

    // ------------------------------------------------------------------ 자동 모드

    @Test
    fun `auto mode detects long clear Korean without second attempt and translates to partner`() = runTest {
        val f = Fixture(autoSettings(AppLanguage.JAPANESE))
        f.speech.enqueue(AppLanguage.KOREAN, "오늘 날씨가 정말 좋네요 정말 감사합니다", confidence = 0.95f)

        f.viewModel.startListening()

        val state = f.viewModel.uiState.value
        assertTrue(state.translationState is TranslationUiState.Success)
        assertEquals(listOf(AppLanguage.KOREAN), f.speech.requestedLanguages)
        assertEquals(DetectionUiState.KOREAN_DETECTED, state.detection)
        assertEquals("[ja] 오늘 날씨가 정말 좋네요 정말 감사합니다", state.topText)
        assertEquals(AppLanguage.JAPANESE, state.topLanguage)
    }

    @Test
    fun `auto mode short Korean utterance re-recognizes once in partner language`() = runTest {
        val f = Fixture(autoSettings(AppLanguage.JAPANESE))
        f.speech.enqueue(AppLanguage.KOREAN, "네", confidence = 0.9f)

        f.viewModel.startListening()

        val state = f.viewModel.uiState.value
        assertTrue(state.translationState is TranslationUiState.Success)
        assertEquals(listOf(AppLanguage.KOREAN, AppLanguage.JAPANESE), f.speech.requestedLanguages)
        assertEquals("네", state.bottomText)
        assertEquals("[ja] 네", state.topText)
    }

    @Test
    fun `auto mode when first Korean attempt fails tries partner language and translates to Korean`() = runTest {
        val f = Fixture(autoSettings(AppLanguage.JAPANESE))
        f.speech.enqueueError(AppLanguage.KOREAN, SpeechRecognitionError.NoMatch)
        f.speech.enqueue(AppLanguage.JAPANESE, "こんにちは", confidence = 0.9f)

        f.viewModel.startListening()

        val state = f.viewModel.uiState.value
        assertTrue(state.translationState is TranslationUiState.Success)
        assertEquals(listOf(AppLanguage.KOREAN, AppLanguage.JAPANESE), f.speech.requestedLanguages)
        assertEquals(DetectionUiState.PARTNER_DETECTED, state.detection)
        assertEquals("こんにちは", state.topText)
        assertEquals(AppLanguage.JAPANESE, state.topLanguage)
        assertEquals("[ko] こんにちは", state.bottomText)
        assertEquals(AppLanguage.KOREAN, f.tts.spoken.first().second)
        val saved = f.history.items.first()
        assertEquals(AppLanguage.JAPANESE, saved.sourceLanguage)
        assertEquals(AppLanguage.KOREAN, saved.targetLanguage)
    }

    @Test
    fun `auto mode ambiguous detection keeps current language and offers manual buttons`() = runTest {
        val f = Fixture(autoSettings(AppLanguage.JAPANESE))
        f.detector.detector = { LanguageDetection(null, 0.3f, DetectionReason.UNCERTAIN) }
        f.speech.enqueue(AppLanguage.KOREAN, "hello world this is ambiguous", confidence = 0.9f)

        f.viewModel.startListening()

        val state = f.viewModel.uiState.value
        val error = state.translationState as TranslationUiState.Error
        assertEquals(TranslationErrorKind.LANGUAGE_DETECT_FAILED, error.kind)
        assertTrue(error.message.contains("언어를 확실하게 감지하지 못했습니다."))
        assertTrue(error.message.contains("일본어"))
        assertEquals("hello world this is ambiguous", error.pendingText)
        assertEquals(DetectionUiState.FAILED, state.detection)
        assertEquals(AppLanguage.JAPANESE, state.partnerLanguage)
        assertTrue(f.engine.translateCalls.isEmpty())
        assertTrue(f.history.items.isEmpty())
        assertEquals(listOf(AppLanguage.KOREAN, AppLanguage.JAPANESE), f.speech.requestedLanguages)

        // 사용자가 "한국어로 말했어요"를 눌러 직접 방향을 고른다.
        f.viewModel.retryPendingAs(AppLanguage.KOREAN)

        val fixed = f.viewModel.uiState.value
        assertTrue(fixed.translationState is TranslationUiState.Success)
        assertEquals("[ja] hello world this is ambiguous", fixed.topText)
        assertEquals("hello world this is ambiguous", fixed.bottomText)
        assertEquals(1, f.history.items.size)
    }

    @Test
    fun `auto mode manual retry as partner translates partner to Korean`() = runTest {
        val f = Fixture(autoSettings(AppLanguage.SPANISH))
        f.detector.detector = { LanguageDetection(null, 0.2f, DetectionReason.UNCERTAIN) }
        f.speech.enqueue(AppLanguage.KOREAN, "ambiguous utterance long enough", confidence = 0.9f)

        f.viewModel.startListening()
        f.viewModel.retryPendingAs(AppLanguage.SPANISH)

        val state = f.viewModel.uiState.value
        assertTrue(state.translationState is TranslationUiState.Success)
        assertEquals("ambiguous utterance long enough", state.topText)
        assertEquals(AppLanguage.SPANISH, state.topLanguage)
        assertEquals("[ko] ambiguous utterance long enough", state.bottomText)
    }

    @Test
    fun `auto mode switches partner language when another foreign language is very clear`() = runTest {
        val f = Fixture(autoSettings(AppLanguage.JAPANESE))
        f.detector.detector = { text ->
            if (text.any { it in '\u0400'..'\u04FF' }) {
                LanguageDetection(AppLanguage.RUSSIAN, 0.95f, DetectionReason.SCRIPT_STRONG)
            } else {
                LanguageDetection(null, 0.2f, DetectionReason.UNCERTAIN)
            }
        }
        f.speech.enqueueError(AppLanguage.KOREAN, SpeechRecognitionError.NoMatch)
        f.speech.enqueue(AppLanguage.JAPANESE, "Привет", confidence = 0.9f)

        f.viewModel.startListening()

        val state = f.viewModel.uiState.value
        val success = state.translationState as TranslationUiState.Success
        assertEquals(AppLanguage.RUSSIAN, state.partnerLanguage)
        assertEquals(AppLanguage.RUSSIAN, f.settingsStore.current().partnerLanguage)
        assertEquals(DetectionUiState.OTHER_DETECTED, state.detection)
        assertEquals("Привет", state.topText)
        assertEquals(AppLanguage.RUSSIAN, state.topLanguage)
        assertEquals("[ko] Привет", state.bottomText)
        assertTrue(success.notice?.contains("러시아어로 자동 전환했습니다.") == true)
        assertEquals(AppLanguage.RUSSIAN, f.history.items.first().sourceLanguage)
    }

    @Test
    fun `auto mode both attempts failing shows speech error from first attempt`() = runTest {
        val f = Fixture(autoSettings(AppLanguage.JAPANESE))
        f.speech.enqueueError(AppLanguage.KOREAN, SpeechRecognitionError.NoSpeech)
        f.speech.enqueueError(AppLanguage.JAPANESE, SpeechRecognitionError.NoMatch)

        f.viewModel.startListening()

        val error = f.viewModel.uiState.value.translationState as TranslationUiState.Error
        assertEquals(TranslationErrorKind.NO_SPEECH, error.kind)
        assertEquals(SpeechRecognitionError.NoSpeech.userMessage, error.message)
        assertTrue(f.history.items.isEmpty())
    }

    // ------------------------------------------------------------------ 오류·모델·권한·TTS

    @Test
    fun `missing translation model shows download guidance and allows download`() = runTest {
        val engine = FakeTranslationEngine(
            initialStates = AppLanguage.entries.associateWith { ModelState.Installed } +
                (AppLanguage.JAPANESE to ModelState.NotInstalled),
        )
        val f = Fixture(manualSettings(), engine = engine)
        f.speech.enqueue(AppLanguage.KOREAN, "안녕하세요")

        f.viewModel.startListening()

        val state = f.viewModel.uiState.value
        val error = state.translationState as TranslationUiState.Error
        assertEquals(TranslationErrorKind.MISSING_MODEL, error.kind)
        assertTrue(error.message.contains("이 언어의 오프라인 번역 모델이 필요합니다."))
        assertEquals(listOf(AppLanguage.JAPANESE), error.missingLanguages)
        assertTrue(error.showDownloadAction)
        assertEquals("안녕하세요", error.pendingText)
        assertTrue(f.history.items.isEmpty())
        assertTrue(state.missingModelsForPair.contains(AppLanguage.JAPANESE))

        f.viewModel.downloadPairModels()

        assertEquals(listOf(AppLanguage.JAPANESE), engine.downloaded)
        val after = f.viewModel.uiState.value
        assertTrue(after.missingModelsForPair.isEmpty())
        assertEquals(ModelState.Installed, after.modelStates[AppLanguage.JAPANESE])
    }

    @Test
    fun `tts unsupported still shows translated text with guidance notice`() = runTest {
        val tts = FakeTtsEngine().apply {
            resultProvider = { _, _ -> TtsResult.Unsupported(AppLanguage.JAPANESE) }
        }
        val f = Fixture(manualSettings(), tts = tts)
        f.speech.enqueue(AppLanguage.KOREAN, "안녕하세요")

        f.viewModel.startListening()

        val state = f.viewModel.uiState.value
        val success = state.translationState as TranslationUiState.Success
        assertTrue(success.notice?.contains("이 언어의 음성 출력을 사용할 수 없습니다.") == true)
        assertTrue(success.notice?.contains("설정 > TTS 음성 데이터 설치") == true)
        assertEquals("[ja] 안녕하세요", state.topText)
        assertEquals("안녕하세요", state.bottomText)
    }

    @Test
    fun `history save failure does not lose the translation`() = runTest {
        val history = FakeHistoryRepository().apply { addFailure = RuntimeException("disk full") }
        val f = Fixture(manualSettings(), history = history)
        f.speech.enqueue(AppLanguage.KOREAN, "안녕하세요")

        f.viewModel.startListening()

        val state = f.viewModel.uiState.value
        val success = state.translationState as TranslationUiState.Success
        assertTrue(success.notice?.contains("대화 기록을 저장하지 못했습니다.") == true)
        assertEquals("[ja] 안녕하세요", state.topText)
        assertEquals("안녕하세요", state.bottomText)
    }

    @Test
    fun `mic permission denied is recorded for fallback UI`() = runTest {
        val f = Fixture(manualSettings())

        f.viewModel.onMicPermissionDenied()
        assertTrue(f.viewModel.uiState.value.micPermissionDenied)

        f.viewModel.onMicPermissionGranted()
        assertFalse(f.viewModel.uiState.value.micPermissionDenied)
    }

    @Test
    fun `speech insufficient permission error sets error and permission flag`() = runTest {
        val f = Fixture(manualSettings())
        f.speech.enqueueError(AppLanguage.KOREAN, SpeechRecognitionError.InsufficientPermission)

        f.viewModel.startListening()

        val state = f.viewModel.uiState.value
        val error = state.translationState as TranslationUiState.Error
        assertEquals(TranslationErrorKind.PERMISSION_DENIED, error.kind)
        assertTrue(error.message.contains("마이크를 사용할 수 없습니다."))
        assertTrue(state.micPermissionDenied)
    }

    @Test
    fun `speech engine unavailable shows understandable error and no crash`() = runTest {
        val f = Fixture(manualSettings())
        f.speech.available = false

        f.viewModel.startListening()

        val error = f.viewModel.uiState.value.translationState as TranslationUiState.Error
        assertEquals(TranslationErrorKind.NO_SPEECH, error.kind)
        assertTrue(error.message.contains("음성 인식"))
        assertFalse(f.viewModel.uiState.value.isListening)
    }

    @Test
    fun `stop listening cancels recognition and returns to idle`() = runTest {
        val f = Fixture(manualSettings())
        f.viewModel.stopListening()
        assertEquals(TranslationUiState.Idle, f.viewModel.uiState.value.translationState)
        assertFalse(f.viewModel.uiState.value.isListening)
        assertTrue(f.speech.cancelCount >= 1)
    }

    // ------------------------------------------------------------------ 텍스트 대체 입력

    @Test
    fun `text input translates with same engine in selected direction`() = runTest {
        val f = Fixture(manualSettings(TranslationDirection.KOREAN_TO_PARTNER, AppLanguage.JAPANESE))

        f.viewModel.openTextInput()
        assertTrue(f.viewModel.uiState.value.showTextInputDialog)
        f.viewModel.updateTextInput("안녕하세요")
        f.viewModel.submitTextInput()

        val state = f.viewModel.uiState.value
        val result = state.textInputResult
        assertNotNull(result)
        assertEquals(AppLanguage.KOREAN, result!!.sourceLanguage)
        assertEquals(AppLanguage.JAPANESE, result.targetLanguage)
        assertEquals("안녕하세요", result.sourceText)
        assertEquals("[ja] 안녕하세요", result.translatedText)
        assertNull(state.textInputError)
        assertEquals("[ja] 안녕하세요", state.topText)
        assertEquals("안녕하세요", state.bottomText)
        assertEquals(1, f.history.items.size)
        assertEquals(AppLanguage.JAPANESE, f.tts.spoken.first().second)

        // 방향을 바꾸면 같은 글도 상대 언어 → 한국어로 번역한다.
        f.viewModel.setTextInputDirection(TranslationDirection.PARTNER_TO_KOREAN)
        f.viewModel.updateTextInput("こんにちは")
        f.viewModel.submitTextInput()

        val second = f.viewModel.uiState.value
        assertEquals(AppLanguage.JAPANESE, second.textInputResult!!.sourceLanguage)
        assertEquals(AppLanguage.KOREAN, second.textInputResult!!.targetLanguage)
        assertEquals("こんにちは", second.topText)
        assertEquals("[ko] こんにちは", second.bottomText)

        f.viewModel.closeTextInput()
        assertFalse(f.viewModel.uiState.value.showTextInputDialog)
    }

    @Test
    fun `empty text input shows validation message without calling engine`() = runTest {
        val f = Fixture(manualSettings())
        f.viewModel.openTextInput()
        f.viewModel.updateTextInput("   ")
        f.viewModel.submitTextInput()

        assertEquals("번역할 내용을 입력해 주세요.", f.viewModel.uiState.value.textInputError)
        assertTrue(f.engine.translateCalls.isEmpty())
    }

    @Test
    fun `text input missing model shows error and download button flag`() = runTest {
        val engine = FakeTranslationEngine(
            initialStates = AppLanguage.entries.associateWith { ModelState.Installed } +
                (AppLanguage.JAPANESE to ModelState.NotInstalled),
        )
        val f = Fixture(manualSettings(), engine = engine)
        f.viewModel.openTextInput()
        f.viewModel.updateTextInput("안녕하세요")
        f.viewModel.submitTextInput()

        val state = f.viewModel.uiState.value
        assertTrue(state.textInputError?.contains("이 언어의 오프라인 번역 모델이 필요합니다.") == true)
        val error = state.translationState as TranslationUiState.Error
        assertTrue(error.showDownloadAction)
    }

    // ------------------------------------------------------------------ 다시 듣기 · 설정 유지 · 첫 실행

    @Test
    fun `replay top and bottom speak with matching language and speed`() = runTest {
        val settings = InMemorySettingsStore(manualSettings().copy(ttsSpeed = TtsSpeed.FAST))
        val f = Fixture(manualSettings(), settingsStore = settings)
        f.speech.enqueue(AppLanguage.KOREAN, "안녕하세요")
        f.viewModel.startListening()
        f.tts.spoken.clear()

        f.viewModel.replayBottom()
        assertEquals(Triple("안녕하세요", AppLanguage.KOREAN, TtsSpeed.FAST), f.tts.spoken.last())
        assertTrue(f.viewModel.uiState.value.translationState is TranslationUiState.Success)

        f.viewModel.replayTop()
        assertEquals(Triple("[ja] 안녕하세요", AppLanguage.JAPANESE, TtsSpeed.FAST), f.tts.spoken.last())
    }

    @Test
    fun `settings persist across view model recreation and external changes are reflected`() = runTest {
        val store = InMemorySettingsStore(manualSettings())
        val f1 = Fixture(manualSettings(), settingsStore = store)

        f1.viewModel.setMode(InputMode.MANUAL)
        f1.viewModel.setManualDirection(TranslationDirection.PARTNER_TO_KOREAN)
        f1.viewModel.selectPartnerLanguage(AppLanguage.SPANISH)
        store.setTtsSpeed(TtsSpeed.SLOW)
        store.setFontScale(FontScaleOption.EXTRA_LARGE)

        assertEquals(AppLanguage.SPANISH, store.current().partnerLanguage)
        val state = f1.viewModel.uiState.value
        assertEquals(InputMode.MANUAL, state.mode)
        assertEquals(TranslationDirection.PARTNER_TO_KOREAN, state.manualDirection)
        assertEquals(AppLanguage.SPANISH, state.partnerLanguage)
        assertEquals(TtsSpeed.SLOW, state.ttsSpeed)
        assertEquals(FontScaleOption.EXTRA_LARGE, state.fontScale)

        // 앱을 다시 열어 ViewModel을 새로 만들어도 같은 설정이 유지된다.
        val f2 = Fixture(manualSettings(), settingsStore = store)
        val restored = f2.viewModel.uiState.value
        assertEquals(InputMode.MANUAL, restored.mode)
        assertEquals(TranslationDirection.PARTNER_TO_KOREAN, restored.manualDirection)
        assertEquals(AppLanguage.SPANISH, restored.partnerLanguage)
        assertEquals(TtsSpeed.SLOW, restored.ttsSpeed)
        assertEquals(FontScaleOption.EXTRA_LARGE, restored.fontScale)
    }

    @Test
    fun `changing partner language clears old top text language only when empty`() = runTest {
        val f = Fixture(manualSettings(partner = AppLanguage.JAPANESE))
        assertEquals(AppLanguage.JAPANESE, f.viewModel.uiState.value.topLanguage)

        f.viewModel.selectPartnerLanguage(AppLanguage.CHINESE)
        assertEquals(AppLanguage.CHINESE, f.viewModel.uiState.value.topLanguage)
        assertEquals(AppLanguage.CHINESE, f.viewModel.uiState.value.partnerLanguage)
        assertEquals(AppLanguage.CHINESE, f.settingsStore.current().partnerLanguage)

        f.speech.enqueue(AppLanguage.KOREAN, "안녕하세요")
        f.viewModel.startListening()
        assertEquals("中文", f.viewModel.uiState.value.topLanguage.nativeName)
        assertEquals("[zh] 안녕하세요", f.viewModel.uiState.value.topText)

        f.viewModel.selectPartnerLanguage(AppLanguage.ITALIAN)
        // 이미 표시 중인 글은 그 글이 쓰인 언어(중국어)를 그대로 유지한다.
        assertEquals(AppLanguage.CHINESE, f.viewModel.uiState.value.topLanguage)
        assertEquals(AppLanguage.ITALIAN, f.viewModel.uiState.value.partnerLanguage)
    }

    @Test
    fun `first launch prompt appears when Japanese model is missing and downloads Japanese first`() = runTest {
        val engine = FakeTranslationEngine(
            initialStates = AppLanguage.entries.associateWith { ModelState.Installed } +
                (AppLanguage.JAPANESE to ModelState.NotInstalled) +
                (AppLanguage.KOREAN to ModelState.NotInstalled),
        )
        val store = InMemorySettingsStore(AppSettings(initialModelPromptDone = false))
        val f = Fixture(AppSettings(initialModelPromptDone = false), settingsStore = store, engine = engine)

        assertTrue(f.viewModel.uiState.value.showInitialModelPrompt)

        f.viewModel.dismissInitialModelPrompt(downloadJapanese = true)

        assertFalse(f.viewModel.uiState.value.showInitialModelPrompt)
        assertTrue(store.current().initialModelPromptDone)
        assertEquals(listOf(AppLanguage.JAPANESE, AppLanguage.KOREAN), engine.downloaded)
        assertEquals(ModelState.Installed, f.viewModel.uiState.value.modelStates[AppLanguage.JAPANESE])
        assertEquals(ModelState.Installed, f.viewModel.uiState.value.modelStates[AppLanguage.KOREAN])
    }

    @Test
    fun `first launch prompt can be postponed`() = runTest {
        val engine = FakeTranslationEngine(
            initialStates = AppLanguage.entries.associateWith { ModelState.NotInstalled },
        )
        val store = InMemorySettingsStore(AppSettings(initialModelPromptDone = false))
        val f = Fixture(AppSettings(initialModelPromptDone = false), settingsStore = store, engine = engine)
        assertTrue(f.viewModel.uiState.value.showInitialModelPrompt)

        f.viewModel.dismissInitialModelPrompt(downloadJapanese = false)

        assertFalse(f.viewModel.uiState.value.showInitialModelPrompt)
        assertTrue(store.current().initialModelPromptDone)
        assertTrue(engine.downloaded.isEmpty())
    }

    @Test
    fun `first launch prompt does not appear when Japanese and Korean models are installed`() = runTest {
        val store = InMemorySettingsStore(AppSettings(initialModelPromptDone = false))
        val f = Fixture(AppSettings(initialModelPromptDone = false), settingsStore = store)
        assertFalse(f.viewModel.uiState.value.showInitialModelPrompt)
    }

    @Test
    fun `tts availability from engine is saved into settings`() = runTest {
        val store = InMemorySettingsStore(manualSettings())
        val tts = FakeTtsEngine()
        Fixture(manualSettings(), settingsStore = store, tts = tts)

        assertEquals(AppLanguage.entries.associateWith { true }, store.current().ttsSupport)
    }

    @Test
    fun `screen entry ensures tts engine is initialized again`() = runTest {
        val tts = FakeTtsEngine()
        Fixture(manualSettings(), tts = tts)

        assertEquals(1, tts.ensureInitializedCount)
    }

    @Test
    fun `online state and font scale are exposed to the screen`() = runTest {
        val connectivity = FakeConnectivityObserver(initial = true)
        val store = InMemorySettingsStore(manualSettings())
        val f = Fixture(manualSettings(), settingsStore = store, connectivity = connectivity)
        assertTrue(f.viewModel.uiState.value.isOnline)

        connectivity.setOnline(false)
        assertFalse(f.viewModel.uiState.value.isOnline)
    }

    // ------------------------------------------------------------------ 양방향 직접 말하기 · 상대 언어 인식 강화

    @Test
    fun `partner speak button recognizes each partner language directly and translates to Korean with Korean TTS`() = runTest {
        AppLanguage.PARTNER_LANGUAGES.forEach { partner ->
            val f = Fixture(autoSettings(partner))
            // 자동 감지가 흔들리는 상황이어도 직접 지정한 말하기는 감지 없이 방향을 확정한다.
            f.detector.detector = { LanguageDetection(null, 0.1f, DetectionReason.UNCERTAIN) }
            val sample = "partner-${partner.mlKitTag}"
            f.speech.enqueue(partner, sample, confidence = 0.9f)

            f.viewModel.startListeningAsPartner()

            val state = f.viewModel.uiState.value
            val success = state.translationState as TranslationUiState.Success
            assertEquals("$partner requested", listOf(partner), f.speech.requestedLanguages)
            assertEquals(sample, state.topText)
            assertEquals(partner, state.topLanguage)
            assertEquals("[ko] $sample", state.bottomText)
            assertEquals(AppLanguage.KOREAN, state.bottomLanguage)
            assertEquals(DetectionUiState.PARTNER_DETECTED, state.detection)
            assertEquals(1, f.tts.spoken.size)
            assertEquals("[ko] $sample", f.tts.spoken.first().first)
            assertEquals(AppLanguage.KOREAN, f.tts.spoken.first().second)
            val saved = f.history.items.first()
            assertEquals(partner, saved.sourceLanguage)
            assertEquals(AppLanguage.KOREAN, saved.targetLanguage)
            assertEquals("[ko] $sample", success.translatedText)
        }
    }

    @Test
    fun `partner speak button overrides manual direction without changing the saved direction`() = runTest {
        val f = Fixture(manualSettings(TranslationDirection.KOREAN_TO_PARTNER, AppLanguage.SPANISH))
        f.speech.enqueue(AppLanguage.SPANISH, "Hola amigo", confidence = 0.9f)

        f.viewModel.startListeningAsPartner()

        val state = f.viewModel.uiState.value
        assertTrue(state.translationState is TranslationUiState.Success)
        assertEquals(listOf(AppLanguage.SPANISH), f.speech.requestedLanguages)
        assertEquals("Hola amigo", state.topText)
        assertEquals("[ko] Hola amigo", state.bottomText)
        assertEquals(AppLanguage.KOREAN, f.tts.spoken.first().second)
        assertEquals(TranslationDirection.KOREAN_TO_PARTNER, f.settingsStore.current().manualDirection)
    }

    @Test
    fun `explicit Korean listening translates to partner and speaks partner language`() = runTest {
        val f = Fixture(autoSettings(AppLanguage.ITALIAN))
        f.speech.enqueue(AppLanguage.KOREAN, "안녕하세요", confidence = 0.9f)

        f.viewModel.startListeningAs(AppLanguage.KOREAN)

        val state = f.viewModel.uiState.value
        assertTrue(state.translationState is TranslationUiState.Success)
        assertEquals(listOf(AppLanguage.KOREAN), f.speech.requestedLanguages)
        assertEquals("[it] 안녕하세요", state.topText)
        assertEquals("안녕하세요", state.bottomText)
        assertEquals(DetectionUiState.KOREAN_DETECTED, state.detection)
        assertEquals(AppLanguage.ITALIAN, f.tts.spoken.first().second)
    }

    @Test
    fun `pressing partner speak again while listening in partner language stops recognition`() = runTest {
        val f = Fixture(autoSettings(AppLanguage.JAPANESE))
        f.speech.holdRecognition = true

        f.viewModel.startListeningAsPartner()
        val listening = f.viewModel.uiState.value
        assertTrue(listening.isListening)
        assertTrue(listening.isListeningIn(AppLanguage.JAPANESE))
        assertFalse(listening.isListeningIn(AppLanguage.KOREAN))
        assertEquals(AppLanguage.JAPANESE, (listening.translationState as TranslationUiState.Listening).language)

        f.viewModel.startListeningAsPartner()

        val stopped = f.viewModel.uiState.value
        assertEquals(TranslationUiState.Idle, stopped.translationState)
        assertFalse(stopped.isListening)
        assertEquals(listOf(AppLanguage.JAPANESE), f.speech.requestedLanguages)
    }

    @Test
    fun `switching from listening Korean to partner language cancels old recognition and keeps the new one`() = runTest {
        val f = Fixture(autoSettings(AppLanguage.JAPANESE))
        f.speech.holdRecognition = true

        f.viewModel.startListeningAs(AppLanguage.KOREAN)
        assertTrue(f.viewModel.uiState.value.isListeningIn(AppLanguage.KOREAN))

        f.viewModel.startListeningAsPartner()

        val state = f.viewModel.uiState.value
        assertTrue(state.isListeningIn(AppLanguage.JAPANESE))
        assertFalse(state.isListeningIn(AppLanguage.KOREAN))
        assertEquals(listOf(AppLanguage.KOREAN, AppLanguage.JAPANESE), f.speech.requestedLanguages)
        assertTrue(f.speech.cancelCount >= 1)
        f.viewModel.stopListening()
    }

    @Test
    fun `auto mode foreign utterance retries with the partner language and translates to Korean for every partner`() = runTest {
        AppLanguage.PARTNER_LANGUAGES.forEach { partner ->
            val f = Fixture(autoSettings(partner))
            f.detector.detector = { LanguageDetection(partner, 0.95f, DetectionReason.MLKIT_STRONG) }
            f.speech.enqueueError(AppLanguage.KOREAN, SpeechRecognitionError.NoMatch)
            val sample = "foreign-${partner.mlKitTag}"
            f.speech.enqueue(partner, sample, confidence = 0.9f)

            f.viewModel.startListening()

            val state = f.viewModel.uiState.value
            assertTrue("$partner success", state.translationState is TranslationUiState.Success)
            assertEquals("$partner retry", listOf(AppLanguage.KOREAN, partner), f.speech.requestedLanguages)
            assertEquals(sample, state.topText)
            assertEquals(partner, state.topLanguage)
            assertEquals("[ko] $sample", state.bottomText)
            assertEquals(DetectionUiState.PARTNER_DETECTED, state.detection)
            assertEquals(AppLanguage.KOREAN, f.tts.spoken.first().second)
        }
    }

    @Test
    fun `auto mode low confidence Korean attempt is re-recognized in partner language and the better partner result is used`() = runTest {
        val f = Fixture(autoSettings(AppLanguage.JAPANESE))
        f.detector.detector = { text ->
            if (text == "こんにちは") {
                LanguageDetection(AppLanguage.JAPANESE, 0.9f, DetectionReason.SCRIPT_STRONG)
            } else {
                LanguageDetection(AppLanguage.KOREAN, 0.6f, DetectionReason.MLKIT_STRONG)
            }
        }
        f.speech.enqueue(AppLanguage.KOREAN, "곤니치와", confidence = 0.3f)
        f.speech.enqueue(AppLanguage.JAPANESE, "こんにちは", confidence = 0.9f)

        f.viewModel.startListening()

        val state = f.viewModel.uiState.value
        assertTrue(state.translationState is TranslationUiState.Success)
        assertEquals(listOf(AppLanguage.KOREAN, AppLanguage.JAPANESE), f.speech.requestedLanguages)
        assertEquals("こんにちは", state.topText)
        assertEquals(AppLanguage.JAPANESE, state.topLanguage)
        assertEquals("[ko] こんにちは", state.bottomText)
        assertEquals(DetectionUiState.PARTNER_DETECTED, state.detection)
        assertEquals(AppLanguage.KOREAN, f.tts.spoken.first().second)
    }
}
