package com.kkabi.translator.ui.phrases

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kkabi.translator.data.local.HistoryRepository
import com.kkabi.translator.data.local.PhraseRepository
import com.kkabi.translator.data.local.SettingsStore
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.ConversationItem
import com.kkabi.translator.domain.model.Phrase
import com.kkabi.translator.speech.TtsEngine
import com.kkabi.translator.speech.TtsResult
import com.kkabi.translator.translation.TranslationEngine
import com.kkabi.translator.translation.TranslationException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 자주 쓰는 말을 눌러 번역·재생한 결과. */
data class PhraseSpeechResult(
    val phraseId: Long,
    val korean: String,
    val translation: String,
    val partnerLanguage: AppLanguage,
    /** 내장 15개의 검수된 고정 번역을 썼는지(엔진을 거치지 않음). */
    val fromFixedCatalog: Boolean,
)

class PhrasesViewModel(
    private val phraseRepository: PhraseRepository,
    private val translationEngine: TranslationEngine,
    private val settingsStore: SettingsStore,
    private val ttsEngine: TtsEngine,
    private val historyRepository: HistoryRepository,
) : ViewModel() {

    val phrases: StateFlow<List<Phrase>> = phraseRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val partnerLanguage: StateFlow<AppLanguage> = settingsStore.settings
        .map { it.partnerLanguage }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppLanguage.JAPANESE)

    private val _speechResult = MutableStateFlow<PhraseSpeechResult?>(null)
    val speechResult: StateFlow<PhraseSpeechResult?> = _speechResult.asStateFlow()

    private val _busyPhraseId = MutableStateFlow<Long?>(null)
    val busyPhraseId: StateFlow<Long?> = _busyPhraseId.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _missingModels = MutableStateFlow<List<AppLanguage>>(emptyList())
    val missingModels: StateFlow<List<AppLanguage>> = _missingModels.asStateFlow()

    private var workJob: Job? = null

    init {
        viewModelScope.launch {
            try {
                phraseRepository.ensureSeeded()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = "기본 문장을 불러오지 못했습니다."
            }
        }
    }

    fun addPhrase(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            _message.value = "문장을 입력해 주세요."
            return
        }
        viewModelScope.launch {
            try {
                val id = phraseRepository.addUserPhrase(trimmed)
                _message.value = if (id != null) "자주 쓰는 말에 추가했습니다." else "이미 있는 문장이거나 추가하지 못했습니다."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = "문장을 저장하지 못했습니다."
            }
        }
    }

    fun toggleFavorite(phrase: Phrase) {
        viewModelScope.launch {
            try {
                phraseRepository.setFavorite(phrase.id, !phrase.isFavorite)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = "즐겨찾기를 바꾸지 못했습니다."
            }
        }
    }

    fun deletePhrase(phrase: Phrase) {
        if (phrase.isBuiltIn) return
        viewModelScope.launch {
            try {
                phraseRepository.deleteUserPhrase(phrase.id)
                if (_speechResult.value?.phraseId == phrase.id) _speechResult.value = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = "문장을 삭제하지 못했습니다."
            }
        }
    }

    /**
     * 문장을 누르면 바로 선택된 외국어로 번역하고 TTS로 읽어 준다.
     * 내장 15개는 검수된 고정 번역을 쓰고, 사용자 문장만 번역 엔진을 거친다.
     */
    fun speakPhrase(phrase: Phrase) {
        workJob?.cancel()
        ttsEngine.stop()
        workJob = viewModelScope.launch {
            _busyPhraseId.value = phrase.id
            _message.value = null
            _missingModels.value = emptyList()
            try {
                val partner = settingsStore.current().partnerLanguage
                val fixed = phrase.fixedTranslation(partner)
                val translation: String
                val fromFixed: Boolean
                if (fixed != null) {
                    translation = fixed
                    fromFixed = true
                } else {
                    val result = translationEngine.translate(phrase.korean, AppLanguage.KOREAN, partner)
                    translation = result.translatedText
                    fromFixed = false
                }
                _speechResult.value = PhraseSpeechResult(
                    phraseId = phrase.id,
                    korean = phrase.korean,
                    translation = translation,
                    partnerLanguage = partner,
                    fromFixedCatalog = fromFixed,
                )
                _busyPhraseId.value = null

                try {
                    historyRepository.add(
                        ConversationItem(
                            timestamp = System.currentTimeMillis(),
                            sourceLanguage = AppLanguage.KOREAN,
                            sourceText = phrase.korean,
                            targetLanguage = partner,
                            translatedText = translation,
                        ),
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _message.value = "대화 기록을 저장하지 못했습니다."
                }

                val ready = ttsEngine.awaitReady()
                if (!ready) {
                    _message.value = "음성 출력 엔진을 사용할 수 없습니다."
                    return@launch
                }
                val ttsResult = try {
                    ttsEngine.speak(translation, partner, settingsStore.current().ttsSpeed)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    TtsResult.Failed("음성 출력 중 문제가 발생했습니다.")
                }
                when (ttsResult) {
                    is TtsResult.Unsupported -> _message.value =
                        "이 언어의 음성 출력을 사용할 수 없습니다. 설정 > TTS 음성 데이터 설치에서 음성 데이터를 설치해 주세요."

                    is TtsResult.Failed -> _message.value =
                        "${ttsResult.message} 설정 > TTS 음성 데이터 설치에서 음성 데이터를 확인해 주세요."

                    else -> {}
                }
            } catch (e: CancellationException) {
                _busyPhraseId.value = null
                throw e
            } catch (e: TranslationException.MissingModel) {
                _busyPhraseId.value = null
                _missingModels.value = e.languages
                _message.value = e.message ?: "이 언어의 오프라인 번역 모델이 필요합니다."
            } catch (e: TranslationException) {
                _busyPhraseId.value = null
                _message.value = e.message ?: "번역하지 못했습니다. 다시 시도해 주세요."
            } catch (e: Exception) {
                _busyPhraseId.value = null
                _message.value = "문제가 발생했습니다. 다시 시도해 주세요."
            }
        }
    }

    /** 마지막으로 말한 문장을 다시 읽어 준다. */
    fun replayLast() {
        val last = _speechResult.value ?: return
        workJob?.cancel()
        ttsEngine.stop()
        workJob = viewModelScope.launch {
            val ready = ttsEngine.awaitReady()
            if (!ready) {
                _message.value = "음성 출력 엔진을 사용할 수 없습니다."
                return@launch
            }
            val result = try {
                ttsEngine.speak(last.translation, last.partnerLanguage, settingsStore.current().ttsSpeed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                TtsResult.Failed("음성 출력 중 문제가 발생했습니다.")
            }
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
        workJob?.cancel()
        ttsEngine.stop()
        super.onCleared()
    }
}
