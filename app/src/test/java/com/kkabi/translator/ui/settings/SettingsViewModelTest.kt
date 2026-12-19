package com.kkabi.translator.ui.settings

import com.kkabi.translator.MainDispatcherRule
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.AppSettings
import com.kkabi.translator.domain.model.ConversationItem
import com.kkabi.translator.domain.model.FontScaleOption
import com.kkabi.translator.domain.model.InputMode
import com.kkabi.translator.domain.model.TtsSpeed
import com.kkabi.translator.fakes.FakeHistoryRepository
import com.kkabi.translator.fakes.FakeTranslationEngine
import com.kkabi.translator.fakes.FakeTtsEngine
import com.kkabi.translator.fakes.InMemorySettingsStore
import com.kkabi.translator.speech.TtsResult
import com.kkabi.translator.translation.ModelState
import com.kkabi.translator.translation.TranslationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun create(
        settingsStore: InMemorySettingsStore = InMemorySettingsStore(AppSettings(initialModelPromptDone = true)),
        history: FakeHistoryRepository = FakeHistoryRepository(),
        engine: FakeTranslationEngine = FakeTranslationEngine(),
        tts: FakeTtsEngine = FakeTtsEngine(),
    ) = SettingsViewModel(settingsStore, history, engine, tts)

    @Test
    fun `settings changes are persisted through the store`() = runTest {
        val store = InMemorySettingsStore(AppSettings(initialModelPromptDone = true))
        val viewModel = create(store)

        viewModel.setMode(InputMode.MANUAL)
        viewModel.setTtsSpeed(TtsSpeed.FAST)
        viewModel.setFontScale(FontScaleOption.EXTRA_LARGE)

        val saved = store.current()
        assertEquals(InputMode.MANUAL, saved.mode)
        assertEquals(TtsSpeed.FAST, saved.ttsSpeed)
        assertEquals(FontScaleOption.EXTRA_LARGE, saved.fontScale)
        assertEquals(InputMode.MANUAL, viewModel.settings.value.mode)
    }

    @Test
    fun `refresh model states is requested on start`() = runTest {
        val engine = FakeTranslationEngine()
        create(engine = engine)
        assertTrue(engine.refreshCount >= 1)
    }

    @Test
    fun `download and delete model update model states and show messages`() = runTest {
        val engine = FakeTranslationEngine(
            initialStates = AppLanguage.entries.associateWith { ModelState.NotInstalled },
        )
        val viewModel = create(engine = engine)

        viewModel.downloadModel(AppLanguage.CHINESE)
        assertEquals(listOf(AppLanguage.CHINESE), engine.downloaded)
        assertEquals(ModelState.Installed, viewModel.modelStates.value[AppLanguage.CHINESE])
        assertNull(viewModel.busyModel.value)

        viewModel.deleteModel(AppLanguage.CHINESE)
        assertEquals(listOf(AppLanguage.CHINESE), engine.deleted)
        assertEquals(ModelState.NotInstalled, viewModel.modelStates.value[AppLanguage.CHINESE])
        assertEquals("중국어 모델을 삭제했습니다.", viewModel.message.value)

        viewModel.dismissMessage()
        assertNull(viewModel.message.value)
    }

    @Test
    fun `download recommended fetches Japanese and Korean skipping installed`() = runTest {
        val engine = FakeTranslationEngine(
            initialStates = AppLanguage.entries.associateWith { ModelState.Installed } +
                (AppLanguage.JAPANESE to ModelState.NotInstalled) +
                (AppLanguage.KOREAN to ModelState.NotInstalled),
        )
        val viewModel = create(engine = engine)

        viewModel.downloadRecommended()

        assertEquals(listOf(AppLanguage.JAPANESE, AppLanguage.KOREAN), engine.downloaded)
        assertNull(viewModel.busyModel.value)
    }

    @Test
    fun `download failure shows message and clears busy state`() = runTest {
        val engine = FakeTranslationEngine(
            initialStates = AppLanguage.entries.associateWith { ModelState.NotInstalled },
        ).apply {
            downloadFailure = TranslationException.ModelDownloadFailed(AppLanguage.SPANISH, "no network")
        }
        val viewModel = create(engine = engine)

        viewModel.downloadModel(AppLanguage.SPANISH)

        assertTrue(viewModel.message.value!!.contains("모델을 다운로드하지 못했습니다."))
        assertNull(viewModel.busyModel.value)
        assertEquals(ModelState.NotInstalled, viewModel.modelStates.value[AppLanguage.SPANISH])
    }

    @Test
    fun `history count is observed and clear history empties it`() = runTest {
        val history = FakeHistoryRepository()
        history.add(ConversationItem(timestamp = 1L, sourceLanguage = AppLanguage.KOREAN, sourceText = "안녕", targetLanguage = AppLanguage.JAPANESE, translatedText = "こんにちは"))
        history.add(ConversationItem(timestamp = 2L, sourceLanguage = AppLanguage.KOREAN, sourceText = "감사", targetLanguage = AppLanguage.JAPANESE, translatedText = "ありがとう"))
        val viewModel = create(history = history)

        assertEquals(2, viewModel.historyCount.value)

        viewModel.clearHistory()

        assertEquals(0, viewModel.historyCount.value)
        assertTrue(history.items.isEmpty())
        assertEquals("대화 기록을 모두 삭제했습니다.", viewModel.message.value)
    }

    @Test
    fun `preview tts uses configured speed and Korean sample`() = runTest {
        val tts = FakeTtsEngine()
        val store = InMemorySettingsStore(AppSettings(ttsSpeed = TtsSpeed.SLOW, initialModelPromptDone = true))
        val viewModel = create(settingsStore = store, tts = tts)

        viewModel.previewTts()

        assertEquals(1, tts.spoken.size)
        assertEquals(AppLanguage.KOREAN, tts.spoken[0].second)
        assertEquals(TtsSpeed.SLOW, tts.spoken[0].third)
        assertTrue(tts.spoken[0].first.contains("까비 통역기"))
    }

    @Test
    fun `preview tts unsupported shows installation guidance`() = runTest {
        val tts = FakeTtsEngine().apply {
            resultProvider = { _, _ -> TtsResult.Unsupported(AppLanguage.KOREAN) }
        }
        val viewModel = create(tts = tts)

        viewModel.previewTts()

        assertTrue(viewModel.message.value!!.contains("설정 > TTS 음성 데이터 설치"))
    }
}
