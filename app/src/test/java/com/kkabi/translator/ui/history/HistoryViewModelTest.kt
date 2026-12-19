package com.kkabi.translator.ui.history

import com.kkabi.translator.MainDispatcherRule
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.AppSettings
import com.kkabi.translator.domain.model.ConversationItem
import com.kkabi.translator.domain.model.TtsSpeed
import com.kkabi.translator.fakes.FakeHistoryRepository
import com.kkabi.translator.fakes.FakeTtsEngine
import com.kkabi.translator.fakes.InMemorySettingsStore
import com.kkabi.translator.speech.TtsResult
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HistoryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun item(
        id: Long = 0L,
        source: AppLanguage = AppLanguage.JAPANESE,
        sourceText: String = "駅はどこですか？",
        target: AppLanguage = AppLanguage.KOREAN,
        translatedText: String = "역은 어디인가요?",
    ) = ConversationItem(
        id = id,
        timestamp = 1_766_000_000_000L,
        sourceLanguage = source,
        sourceText = sourceText,
        targetLanguage = target,
        translatedText = translatedText,
    )

    @Test
    fun `items flow reflects saved history in the screen`() = runTest {
        val repo = FakeHistoryRepository()
        val viewModel = HistoryViewModel(repo, FakeTtsEngine(), InMemorySettingsStore(AppSettings(ttsSpeed = TtsSpeed.NORMAL)))
        val collected = mutableListOf<List<ConversationItem>>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.items.collect { collected.add(it) }
        }

        repo.add(item())
        repo.add(item(source = AppLanguage.KOREAN, sourceText = "감사합니다", target = AppLanguage.JAPANESE, translatedText = "ありがとうございます"))

        assertEquals(2, viewModel.items.value.size)
        assertEquals("ありがとうございます", viewModel.items.value.first().translatedText)
        assertTrue(collected.isNotEmpty())
        job.cancel()
    }

    @Test
    fun `select and close detail`() = runTest {
        val repo = FakeHistoryRepository()
        val viewModel = HistoryViewModel(repo, FakeTtsEngine(), InMemorySettingsStore(AppSettings()))
        val saved = item()
        viewModel.select(saved)
        assertEquals(saved, viewModel.selected.value)
        viewModel.closeDetail()
        assertNull(viewModel.selected.value)
    }

    @Test
    fun `delete removes one item and clears detail`() = runTest {
        val repo = FakeHistoryRepository()
        val id1 = repo.add(item())
        val id2 = repo.add(item(sourceText = "두 번째"))
        val viewModel = HistoryViewModel(repo, FakeTtsEngine(), InMemorySettingsStore(AppSettings()))
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.items.collect {} }

        val first = repo.items.first { it.id == id1 }
        viewModel.select(first)
        viewModel.delete(first)

        assertEquals(listOf(id2), repo.items.map { it.id })
        assertNull(viewModel.selected.value)
        job.cancel()
    }

    @Test
    fun `delete all clears history and shows message`() = runTest {
        val repo = FakeHistoryRepository()
        repo.add(item())
        repo.add(item(sourceText = "두 번째"))
        val viewModel = HistoryViewModel(repo, FakeTtsEngine(), InMemorySettingsStore(AppSettings()))
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.items.collect {} }

        viewModel.deleteAll()

        assertTrue(repo.items.isEmpty())
        assertEquals("대화 기록을 모두 삭제했습니다.", viewModel.message.value)
        job.cancel()
    }

    @Test
    fun `speak replays translated text in target language with saved speed`() = runTest {
        val tts = FakeTtsEngine()
        val settings = InMemorySettingsStore(AppSettings(ttsSpeed = TtsSpeed.SLOW))
        val viewModel = HistoryViewModel(FakeHistoryRepository(), tts, settings)
        val saved = item()

        viewModel.speak(saved)

        assertEquals(1, tts.spoken.size)
        assertEquals("역은 어디인가요?", tts.spoken[0].first)
        assertEquals(AppLanguage.KOREAN, tts.spoken[0].second)
        assertEquals(TtsSpeed.SLOW, tts.spoken[0].third)
        assertNull(viewModel.speakingId.value)
    }

    @Test
    fun `speak unsupported language shows TTS installation guidance`() = runTest {
        val tts = FakeTtsEngine().apply {
            resultProvider = { _, _ -> TtsResult.Unsupported(AppLanguage.ITALIAN) }
        }
        val viewModel = HistoryViewModel(FakeHistoryRepository(), tts, InMemorySettingsStore(AppSettings()))
        val saved = item(target = AppLanguage.ITALIAN, translatedText = "Dov'è la stazione?")

        viewModel.speak(saved)

        val message = viewModel.message.value
        assertTrue(message!!.contains("이 언어의 음성 출력을 사용할 수 없습니다."))
        assertTrue(message.contains("설정 > TTS 음성 데이터 설치"))
    }

    @Test
    fun `history repository errors become messages instead of crashes`() = runTest {
        val repo = object : com.kkabi.translator.data.local.HistoryRepository {
            override fun observeAll() = kotlinx.coroutines.flow.flowOf(emptyList<ConversationItem>())
            override suspend fun add(item: ConversationItem): Long = 1L
            override suspend fun delete(id: Long) = throw RuntimeException("fail")
            override suspend fun clearAll() = throw RuntimeException("fail")
        }
        val viewModel = HistoryViewModel(repo, FakeTtsEngine(), InMemorySettingsStore(AppSettings()))

        viewModel.delete(item(id = 1))
        assertEquals("기록을 삭제하지 못했습니다. 잠시 후 다시 시도해 주세요.", viewModel.message.value)

        viewModel.dismissMessage()
        assertNull(viewModel.message.value)

        viewModel.deleteAll()
        assertEquals("대화 기록을 전체 삭제하지 못했습니다.", viewModel.message.value)
    }
}
