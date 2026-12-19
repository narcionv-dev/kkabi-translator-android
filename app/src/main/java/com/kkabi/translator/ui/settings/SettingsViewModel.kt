package com.kkabi.translator.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kkabi.translator.data.local.HistoryRepository
import com.kkabi.translator.data.local.SettingsStore
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.AppSettings
import com.kkabi.translator.domain.model.FontScaleOption
import com.kkabi.translator.domain.model.InputMode
import com.kkabi.translator.domain.model.TtsSpeed
import com.kkabi.translator.speech.TtsEngine
import com.kkabi.translator.speech.TtsResult
import com.kkabi.translator.translation.ModelState
import com.kkabi.translator.translation.TranslationEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 설정 화면·오프라인 언어 모델 관리 화면의 상태·동작. */
class SettingsViewModel(
    private val settingsStore: SettingsStore,
    private val historyRepository: HistoryRepository,
    private val translationEngine: TranslationEngine,
    private val ttsEngine: TtsEngine,
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val modelStates: StateFlow<Map<AppLanguage, ModelState>> = translationEngine.modelStates

    val ttsAvailability: StateFlow<Map<AppLanguage, Boolean>> = ttsEngine.availability

    val ttsReady: StateFlow<Boolean> = ttsEngine.isReady

    private val _historyCount = MutableStateFlow(0)
    val historyCount: StateFlow<Int> = _historyCount.asStateFlow()

    private val _busyModel = MutableStateFlow<AppLanguage?>(null)
    val busyModel: StateFlow<AppLanguage?> = _busyModel.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                translationEngine.refreshModelStates()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
        viewModelScope.launch {
            try {
                historyRepository.observeAll().collect { list -> _historyCount.value = list.size }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    fun setMode(mode: InputMode) = updateSetting { settingsStore.setMode(mode) }

    fun setTtsSpeed(speed: TtsSpeed) = updateSetting { settingsStore.setTtsSpeed(speed) }

    fun setFontScale(option: FontScaleOption) = updateSetting { settingsStore.setFontScale(option) }

    fun downloadModel(language: AppLanguage) {
        if (_busyModel.value != null) return
        viewModelScope.launch {
            _busyModel.value = language
            try {
                translationEngine.downloadModel(language)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = e.message ?: "모델을 다운로드하지 못했습니다. 네트워크 연결을 확인해 주세요."
            } finally {
                if (_busyModel.value == language) _busyModel.value = null
            }
        }
    }

    /** 처음 추천하는 일본어·한국어 모델을 내려받는다. */
    fun downloadRecommended() {
        if (_busyModel.value != null) return
        viewModelScope.launch {
            for (language in listOf(AppLanguage.JAPANESE, AppLanguage.KOREAN)) {
                if (translationEngine.modelStates.value[language] == ModelState.Installed) continue
                _busyModel.value = language
                try {
                    translationEngine.downloadModel(language)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _message.value = e.message ?: "모델을 다운로드하지 못했습니다. 네트워크 연결을 확인해 주세요."
                    _busyModel.value = null
                    return@launch
                }
            }
            _busyModel.value = null
        }
    }

    fun deleteModel(language: AppLanguage) {
        if (_busyModel.value != null) return
        viewModelScope.launch {
            _busyModel.value = language
            try {
                translationEngine.deleteModel(language)
                _message.value = "${language.koreanName} 모델을 삭제했습니다."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = e.message ?: "모델을 삭제하지 못했습니다."
            } finally {
                if (_busyModel.value == language) _busyModel.value = null
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            try {
                historyRepository.clearAll()
                _message.value = "대화 기록을 모두 삭제했습니다."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = "대화 기록을 전체 삭제하지 못했습니다."
            }
        }
    }

    /** 설정한 TTS 속도를 한국어 샘플로 들어 본다. */
    fun previewTts() {
        viewModelScope.launch {
            val ready = ttsEngine.awaitReady()
            if (!ready) {
                _message.value = "음성 출력 엔진을 사용할 수 없습니다."
                return@launch
            }
            val result = try {
                ttsEngine.speak("안녕하세요. 까비 통역기입니다.", AppLanguage.KOREAN, settingsStore.current().ttsSpeed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                TtsResult.Failed("음성 출력 중 문제가 발생했습니다.")
            }
            when (result) {
                is TtsResult.Unsupported -> _message.value =
                    "한국어 음성 출력을 사용할 수 없습니다. 설정 > TTS 음성 데이터 설치에서 음성 데이터를 설치해 주세요."

                is TtsResult.Failed -> _message.value =
                    "${result.message} 설정 > TTS 음성 데이터 설치에서 음성 데이터를 확인해 주세요."

                else -> {}
            }
        }
    }

    fun dismissMessage() {
        _message.value = null
    }

    private fun updateSetting(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = "설정을 저장하지 못했습니다."
            }
        }
    }

    override fun onCleared() {
        ttsEngine.stop()
        super.onCleared()
    }
}
