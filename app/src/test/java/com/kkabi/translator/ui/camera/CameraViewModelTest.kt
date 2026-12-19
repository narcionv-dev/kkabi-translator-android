package com.kkabi.translator.ui.camera

import com.kkabi.translator.MainDispatcherRule
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.AppSettings
import com.kkabi.translator.domain.model.InputMode
import com.kkabi.translator.fakes.FakeHistoryRepository
import com.kkabi.translator.fakes.FakeOcrEngine
import com.kkabi.translator.fakes.FakeTranslationEngine
import com.kkabi.translator.fakes.FakeTtsEngine
import com.kkabi.translator.fakes.InMemorySettingsStore
import com.kkabi.translator.ocr.OcrBoundingBox
import com.kkabi.translator.ocr.OcrLanguageSupport
import com.kkabi.translator.ocr.OcrLine
import com.kkabi.translator.translation.ModelState
import com.kkabi.translator.translation.TranslationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CameraViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun settings(partner: AppLanguage = AppLanguage.JAPANESE) = AppSettings(
        mode = InputMode.AUTO,
        partnerLanguage = partner,
        initialModelPromptDone = true,
    )

    private fun create(
        settingsStore: InMemorySettingsStore = InMemorySettingsStore(settings()),
        ocrEngine: FakeOcrEngine = FakeOcrEngine(),
        translationEngine: FakeTranslationEngine = FakeTranslationEngine(),
        historyRepository: FakeHistoryRepository = FakeHistoryRepository(),
        ttsEngine: FakeTtsEngine = FakeTtsEngine(),
    ) = CameraViewModel(ocrEngine, translationEngine, historyRepository, ttsEngine, settingsStore)

    private fun line(text: String, top: Int, left: Int = 20) =
        OcrLine(text, OcrBoundingBox(left, top, left + 200, top + 40))

    @Test
    fun `opening camera with Russian partner immediately shows unsupported guidance`() = runTest {
        val viewModel = create(InMemorySettingsStore(settings(AppLanguage.RUSSIAN)))

        val state = viewModel.uiState.value
        assertEquals(CameraPhase.UNSUPPORTED, state.phase)
        assertEquals("사진 인식 미지원 → 텍스트로 입력해 주세요", state.message)
        assertEquals(AppLanguage.RUSSIAN, state.photoLanguage)
    }

    @Test
    fun `selecting Russian as photo language shows unsupported guidance`() = runTest {
        val viewModel = create()
        assertEquals(CameraPhase.IDLE, viewModel.uiState.value.phase)

        viewModel.selectPhotoLanguage(AppLanguage.RUSSIAN)

        val state = viewModel.uiState.value
        assertEquals(CameraPhase.UNSUPPORTED, state.phase)
        assertEquals(OcrLanguageSupport.RUSSIAN_UNSUPPORTED_MESSAGE, state.message)
        assertEquals(AppLanguage.KOREAN, state.targetLanguage)

        // 다른 언어로 돌아오면 다시 촬영 대기 상태
        viewModel.selectPhotoLanguage(AppLanguage.JAPANESE)
        assertEquals(CameraPhase.IDLE, viewModel.uiState.value.phase)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `choosing Korean for photo translates into partner language`() = runTest {
        val viewModel = create(InMemorySettingsStore(settings(AppLanguage.ITALIAN)))

        viewModel.selectPhotoLanguage(AppLanguage.KOREAN)

        val state = viewModel.uiState.value
        assertEquals(AppLanguage.KOREAN, state.photoLanguage)
        assertEquals(AppLanguage.ITALIAN, state.targetLanguage)
    }

    @Test
    fun `ocr lines are sorted and translated one to one then saved to history`() = runTest {
        val history = FakeHistoryRepository()
        val viewModel = create(historyRepository = history)
        val lines = listOf(
            line("水 200円", top = 300),
            line("ラーメン 800円", top = 120),
            line("餃子 500円", top = 210),
        )

        viewModel.handleOcrLines(lines, AppLanguage.JAPANESE, AppLanguage.KOREAN)

        val state = viewModel.uiState.value
        assertEquals(CameraPhase.DONE, state.phase)
        assertNull(state.message)
        assertEquals(3, state.lines.size)
        assertEquals("ラーメン 800円", state.lines[0].original)
        assertEquals("[ko] ラーメン 800円", state.lines[0].translated)
        assertEquals("餃子 500円", state.lines[1].original)
        assertEquals("[ko] 餃子 500円", state.lines[1].translated)
        assertEquals("水 200円", state.lines[2].original)
        assertEquals("[ko] 水 200円", state.lines[2].translated)

        assertEquals(1, history.items.size)
        val saved = history.items.first()
        assertEquals(AppLanguage.JAPANESE, saved.sourceLanguage)
        assertEquals(AppLanguage.KOREAN, saved.targetLanguage)
        assertEquals("ラーメン 800円\n餃子 500円\n水 200円", saved.sourceText)
        assertEquals("[ko] ラーメン 800円\n[ko] 餃子 500円\n[ko] 水 200円", saved.translatedText)
    }

    @Test
    fun `missing model during ocr line translation shows guidance and download recovers`() = runTest {
        val engine = FakeTranslationEngine(
            initialStates = AppLanguage.entries.associateWith { ModelState.Installed } +
                (AppLanguage.KOREAN to ModelState.NotInstalled),
        )
        val viewModel = create(translationEngine = engine)

        viewModel.handleOcrLines(listOf(line("ラーメン", 100)), AppLanguage.JAPANESE, AppLanguage.KOREAN)

        val state = viewModel.uiState.value
        assertEquals(CameraPhase.ERROR, state.phase)
        assertTrue(state.message!!.contains("이 언어의 오프라인 번역 모델이 필요합니다."))
        assertEquals(listOf(AppLanguage.KOREAN), state.missingModels)

        viewModel.downloadMissingModels()

        assertEquals(listOf(AppLanguage.KOREAN), engine.downloaded)
        val after = viewModel.uiState.value
        assertEquals(CameraPhase.IDLE, after.phase)
        assertTrue(after.message!!.contains("모델을 내려받았습니다"))
        assertTrue(after.missingModels.isEmpty())
    }

    @Test
    fun `single line failure keeps the other lines`() = runTest {
        val engine = FakeTranslationEngine()
        engine.translateLambda = { text, _, target ->
            if (text.contains("餃子")) throw TranslationException.EngineError()
            "[${target.mlKitTag}] $text"
        }
        val viewModel = create(translationEngine = engine)

        viewModel.handleOcrLines(
            listOf(line("ラーメン", 100), line("餃子", 200)),
            AppLanguage.JAPANESE,
            AppLanguage.KOREAN,
        )

        val state = viewModel.uiState.value
        assertEquals(CameraPhase.DONE, state.phase)
        assertEquals(2, state.lines.size)
        assertEquals("[ko] ラーメン", state.lines[0].translated)
        assertNull(state.lines[1].translated)
        assertTrue(state.lines[1].errorMessage!!.isNotEmpty())
    }

    @Test
    fun `history failure on camera result keeps the result visible`() = runTest {
        val history = FakeHistoryRepository().apply { addFailure = RuntimeException("db error") }
        val viewModel = create(historyRepository = history)

        viewModel.handleOcrLines(listOf(line("ラーメン", 100)), AppLanguage.JAPANESE, AppLanguage.KOREAN)

        val state = viewModel.uiState.value
        assertEquals(CameraPhase.DONE, state.phase)
        assertEquals("대화 기록을 저장하지 못했습니다.", state.message)
        assertEquals(1, state.lines.size)
    }

    @Test
    fun `speaking a translated line uses target language and configured speed`() = runTest {
        val tts = FakeTtsEngine()
        val settingsStore = InMemorySettingsStore(
            settings().let { it.copy(ttsSpeed = com.kkabi.translator.domain.model.TtsSpeed.FAST) },
        )
        val viewModel = create(settingsStore = settingsStore, ttsEngine = tts)
        viewModel.handleOcrLines(listOf(line("ラーメン", 100)), AppLanguage.JAPANESE, AppLanguage.KOREAN)

        viewModel.speakLine(0)

        assertEquals(1, tts.spoken.size)
        assertEquals("[ko] ラーメン", tts.spoken[0].first)
        assertEquals(AppLanguage.KOREAN, tts.spoken[0].second)
        assertEquals(com.kkabi.translator.domain.model.TtsSpeed.FAST, tts.spoken[0].third)
        assertNull(viewModel.uiState.value.speakingLineIndex)
    }

    @Test
    fun `reset returns to capture state and clears results`() = runTest {
        val viewModel = create()
        viewModel.handleOcrLines(listOf(line("ラーメン", 100)), AppLanguage.JAPANESE, AppLanguage.KOREAN)
        assertEquals(CameraPhase.DONE, viewModel.uiState.value.phase)

        viewModel.reset()

        val state = viewModel.uiState.value
        assertEquals(CameraPhase.IDLE, state.phase)
        assertTrue(state.lines.isEmpty())
        assertNull(state.message)
    }

    @Test
    fun `capture failure shows retry message`() = runTest {
        val viewModel = create()
        viewModel.onCaptureFailed("camera error")
        val state = viewModel.uiState.value
        assertEquals(CameraPhase.ERROR, state.phase)
        assertTrue(state.message!!.contains("다시 시도해 주세요"))
    }
}
