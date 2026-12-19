package com.kkabi.translator.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kkabi.translator.data.local.HistoryRepository
import com.kkabi.translator.data.local.SettingsStore
import com.kkabi.translator.domain.model.ConversationItem
import com.kkabi.translator.speech.TtsEngine
import com.kkabi.translator.speech.TtsResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 대화 기록 목록·상세·다시 듣기·삭제. */
class HistoryViewModel(
    private val historyRepository: HistoryRepository,
    private val ttsEngine: TtsEngine,
    private val settingsStore: SettingsStore,
) : ViewModel() {

    val items: StateFlow<List<ConversationItem>> = historyRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selected = MutableStateFlow<ConversationItem?>(null)
    val selected: StateFlow<ConversationItem?> = _selected.asStateFlow()

    private val _speakingId = MutableStateFlow<Long?>(null)
    val speakingId: StateFlow<Long?> = _speakingId.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private var speakJob: Job? = null

    fun select(item: ConversationItem) {
        _selected.value = item
    }

    fun closeDetail() {
        _selected.value = null
    }

    fun delete(item: ConversationItem) {
        viewModelScope.launch {
            try {
                historyRepository.delete(item.id)
                if (_selected.value?.id == item.id) _selected.value = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = "기록을 삭제하지 못했습니다. 잠시 후 다시 시도해 주세요."
            }
        }
    }

    fun deleteAll() {
        viewModelScope.launch {
            try {
                historyRepository.clearAll()
                _selected.value = null
                _message.value = "대화 기록을 모두 삭제했습니다."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = "대화 기록을 전체 삭제하지 못했습니다."
            }
        }
    }

    /** 번역문을 원래 언어(번역 언어)로 다시 읽어 준다. */
    fun speak(item: ConversationItem) {
        speakJob?.cancel()
        ttsEngine.stop()
        speakJob = viewModelScope.launch {
            val ready = ttsEngine.awaitReady()
            if (!ready) {
                _message.value = "음성 출력 엔진을 사용할 수 없습니다."
                return@launch
            }
            _speakingId.value = item.id
            val result = try {
                ttsEngine.speak(item.translatedText, item.targetLanguage, settingsStore.current().ttsSpeed)
            } catch (e: CancellationException) {
                _speakingId.value = null
                throw e
            } catch (e: Exception) {
                TtsResult.Failed("음성 출력 중 문제가 발생했습니다.")
            }
            _speakingId.value = null
            when (result) {
                is TtsResult.Unsupported -> _message.value =
                    "이 언어의 음성 출력을 사용할 수 없습니다. 설정 > TTS 음성 데이터 설치에서 음성 데이터를 설치해 주세요."

                is TtsResult.Failed -> _message.value =
                    "${result.message} 설정 > TTS 음성 데이터 설치에서 음성 데이터를 확인해 주세요."

                else -> {}
            }
        }
    }

    fun dismissMessage() {
        _message.value = null
    }

    override fun onCleared() {
        speakJob?.cancel()
        ttsEngine.stop()
        super.onCleared()
    }
}
