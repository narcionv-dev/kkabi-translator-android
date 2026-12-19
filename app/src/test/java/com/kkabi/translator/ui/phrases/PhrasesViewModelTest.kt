package com.kkabi.translator.ui.phrases

import com.kkabi.translator.MainDispatcherRule
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.AppSettings
import com.kkabi.translator.domain.model.TtsSpeed
import com.kkabi.translator.fakes.FakeHistoryRepository
import com.kkabi.translator.fakes.FakePhraseRepository
import com.kkabi.translator.fakes.FakeTranslationEngine
import com.kkabi.translator.fakes.FakeTtsEngine
import com.kkabi.translator.fakes.InMemorySettingsStore
import com.kkabi.translator.translation.ModelState
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PhrasesViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun settings(partner: AppLanguage = AppLanguage.JAPANESE) = AppSettings(
        partnerLanguage = partner,
        initialModelPromptDone = true,
    )

    private class Fixture(
        partner: AppLanguage = AppLanguage.JAPANESE,
        val repo: FakePhraseRepository = FakePhraseRepository(),
        val engine: FakeTranslationEngine = FakeTranslationEngine(),
        val tts: FakeTtsEngine = FakeTtsEngine(),
        val history: FakeHistoryRepository = FakeHistoryRepository(),
        val settingsStore: InMemorySettingsStore = InMemorySettingsStore(AppSettings(partnerLanguage = partner, initialModelPromptDone = true)),
    ) {
        val viewModel = PhrasesViewModel(repo, engine, settingsStore, tts, history)
    }

    @Test
    fun `default fifteen phrases are seeded on start`() = runTest {
        val f = Fixture()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { f.viewModel.phrases.collect {} }

        assertTrue(f.repo.seeded)
        assertEquals(15, f.viewModel.phrases.value.size)
        assertEquals(15, f.viewModel.phrases.value.count { it.isBuiltIn })
        job.cancel()
    }

    @Test
    fun `built-in phrase uses reviewed fixed translation without engine and speaks it`() = runTest {
        val f = Fixture(AppLanguage.JAPANESE)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { f.viewModel.phrases.collect {} }
        val hello = f.viewModel.phrases.value.first { it.fixedKey == "hello" }

        f.viewModel.speakPhrase(hello)

        val result = f.viewModel.speechResult.value
        assertNotNull(result)
        assertEquals("こんにちは", result!!.translation)
        assertEquals("안녕하세요", result.korean)
        assertEquals(AppLanguage.JAPANESE, result.partnerLanguage)
        assertTrue(result.fromFixedCatalog)
        assertTrue("고정 번역은 번역 엔진을 거치지 않는다", f.engine.translateCalls.isEmpty())
        assertEquals(1, f.tts.spoken.size)
        assertEquals("こんにちは", f.tts.spoken[0].first)
        assertEquals(AppLanguage.JAPANESE, f.tts.spoken[0].second)
        assertEquals(1, f.history.items.size)
        assertEquals("안녕하세요", f.history.items[0].sourceText)
        assertEquals("こんにちは", f.history.items[0].translatedText)
        assertNull(f.viewModel.busyPhraseId.value)
        job.cancel()
    }

    @Test
    fun `built-in fixed translation follows selected partner language`() = runTest {
        val f = Fixture(AppLanguage.SPANISH)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { f.viewModel.phrases.collect {} }
        val howMuch = f.viewModel.phrases.value.first { it.fixedKey == "how_much" }

        f.viewModel.speakPhrase(howMuch)

        assertEquals("¿Cuánto cuesta?", f.viewModel.speechResult.value!!.translation)
        assertEquals(Triple("¿Cuánto cuesta?", AppLanguage.SPANISH, TtsSpeed.NORMAL), f.tts.spoken.first())
        job.cancel()
    }

    @Test
    fun `user added phrase is translated by engine and can be favorited and deleted`() = runTest {
        val f = Fixture(AppLanguage.ITALIAN)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { f.viewModel.phrases.collect {} }

        f.viewModel.addPhrase("이거 조금 깎아 주세요")
        assertEquals(16, f.repo.phrases.size)
        assertEquals("자주 쓰는 말에 추가했습니다.", f.viewModel.message.value)
        val userPhrase = f.viewModel.phrases.value.first { it.korean == "이거 조금 깎아 주세요" }
        assertFalse(userPhrase.isBuiltIn)
        assertNull(userPhrase.fixedKey)

        f.viewModel.speakPhrase(userPhrase)

        val result = f.viewModel.speechResult.value!!
        assertEquals("[it] 이거 조금 깎아 주세요", result.translation)
        assertFalse(result.fromFixedCatalog)
        assertEquals(1, f.engine.translateCalls.size)
        assertEquals(Triple("이거 조금 깎아 주세요", AppLanguage.KOREAN, AppLanguage.ITALIAN), f.engine.translateCalls.first())
        assertEquals(AppLanguage.ITALIAN, f.tts.spoken.first().second)

        f.viewModel.toggleFavorite(userPhrase)
        assertTrue(f.repo.phrases.first { it.id == userPhrase.id }.isFavorite)

        f.viewModel.deletePhrase(userPhrase)
        assertTrue(f.repo.phrases.none { it.id == userPhrase.id })
        assertNull(f.viewModel.speechResult.value)
        job.cancel()
    }

    @Test
    fun `built-in phrases cannot be deleted`() = runTest {
        val f = Fixture()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { f.viewModel.phrases.collect {} }
        val builtIn = f.viewModel.phrases.value.first()

        f.viewModel.deletePhrase(builtIn)

        assertEquals(15, f.repo.phrases.size)
        job.cancel()
    }

    @Test
    fun `duplicate or blank phrase is rejected with message`() = runTest {
        val f = Fixture()
        f.viewModel.addPhrase("   ")
        assertEquals("문장을 입력해 주세요.", f.viewModel.message.value)

        f.viewModel.addPhrase("안녕하세요")
        assertEquals("이미 있는 문장이거나 추가하지 못했습니다.", f.viewModel.message.value)
        assertEquals(15, f.repo.phrases.size)
    }

    @Test
    fun `missing model for user phrase shows model guidance and missing languages`() = runTest {
        val engine = FakeTranslationEngine(
            initialStates = AppLanguage.entries.associateWith { ModelState.Installed } +
                (AppLanguage.JAPANESE to ModelState.NotInstalled),
        )
        val f = Fixture(AppLanguage.JAPANESE, engine = engine)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { f.viewModel.phrases.collect {} }
        f.viewModel.addPhrase("사진 찍어 주세요")
        val userPhrase = f.viewModel.phrases.value.first { it.korean == "사진 찍어 주세요" }

        f.viewModel.speakPhrase(userPhrase)

        val message = f.viewModel.message.value!!
        assertTrue(message.contains("이 언어의 오프라인 번역 모델이 필요합니다."))
        assertEquals(listOf(AppLanguage.JAPANESE), f.viewModel.missingModels.value)
        assertNull(f.viewModel.speechResult.value)
        assertTrue(f.tts.spoken.isEmpty())
        job.cancel()
    }

    @Test
    fun `built-in phrase still works when model is missing`() = runTest {
        val engine = FakeTranslationEngine(
            initialStates = AppLanguage.entries.associateWith { ModelState.NotInstalled },
        )
        val f = Fixture(AppLanguage.JAPANESE, engine = engine)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { f.viewModel.phrases.collect {} }
        val thanks = f.viewModel.phrases.value.first { it.fixedKey == "thank_you" }

        f.viewModel.speakPhrase(thanks)

        assertEquals("ありがとうございます", f.viewModel.speechResult.value!!.translation)
        assertTrue(f.engine.translateCalls.isEmpty())
        job.cancel()
    }

    @Test
    fun `replay last speaks the last translation again`() = runTest {
        val f = Fixture(AppLanguage.JAPANESE)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { f.viewModel.phrases.collect {} }
        val hello = f.viewModel.phrases.value.first { it.fixedKey == "hello" }
        f.viewModel.speakPhrase(hello)
        f.tts.spoken.clear()

        f.viewModel.replayLast()

        assertEquals(Triple("こんにちは", AppLanguage.JAPANESE, TtsSpeed.NORMAL), f.tts.spoken.single())
        job.cancel()
    }

    @Test
    fun `tts unsupported shows guidance message`() = runTest {
        val tts = FakeTtsEngine().apply {
            resultProvider = { _, _ -> com.kkabi.translator.speech.TtsResult.Unsupported(AppLanguage.CHINESE) }
        }
        val f = Fixture(AppLanguage.CHINESE, tts = tts)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { f.viewModel.phrases.collect {} }
        val hello = f.viewModel.phrases.value.first { it.fixedKey == "hello" }

        f.viewModel.speakPhrase(hello)

        assertEquals("你好", f.viewModel.speechResult.value!!.translation)
        assertTrue(f.viewModel.message.value!!.contains("이 언어의 음성 출력을 사용할 수 없습니다."))
        job.cancel()
    }

    @Test
    fun `partner language flow follows settings changes`() = runTest {
        val store = InMemorySettingsStore(settings(AppLanguage.JAPANESE))
        val f = Fixture(settingsStore = store)
        assertEquals(AppLanguage.JAPANESE, f.viewModel.partnerLanguage.value)

        store.setPartnerLanguage(AppLanguage.RUSSIAN)
        assertEquals(AppLanguage.RUSSIAN, f.viewModel.partnerLanguage.value)
    }
}
