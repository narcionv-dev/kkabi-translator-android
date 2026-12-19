package com.kkabi.translator.translation

import android.content.Context
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.TranslationResult
import com.kkabi.translator.util.await
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * ML Kit 온디바이스 번역 엔진(1순위).
 *
 * · 번역은 기기 안에서만 한다(입력한 텍스트를 외부 서버로 보내지 않음).
 * · 언어 모델(약 30MB)은 앱에 넣지 않고 필요할 때 내려받는다(모델 관리 화면·첫 실행 안내).
 * · ML Kit은 부족한 언어(영어 포함)를 경유해 번역하며, 여기서는 원문·번역문 두 언어 모델만 확인한다.
 */
class MlKitTranslationEngine(context: Context) : TranslationEngine {

    private val appContext = context.applicationContext
    private val modelManager: RemoteModelManager = RemoteModelManager.getInstance()

    override val engineName: String = "ML Kit 온디바이스 번역"
    override val requiresNetwork: Boolean = false
    override val supportsOfflineModels: Boolean = true

    private val _modelStates: MutableStateFlow<Map<AppLanguage, ModelState>> = MutableStateFlow(
        AppLanguage.entries.associateWith<AppLanguage, ModelState> { ModelState.NotInstalled },
    )
    override val modelStates: StateFlow<Map<AppLanguage, ModelState>> = _modelStates.asStateFlow()

    private val refreshLock = Mutex()
    private val downloadLock = Mutex()

    @Volatile
    private var refreshedOnce = false

    override suspend fun refreshModelStates() {
        refreshLock.withLock {
            val downloadedTags: Set<String> = try {
                modelManager.getDownloadedModels(TranslateRemoteModel::class.java).await()
                    .map { it.language }
                    .toSet()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 목록을 못 읽어도 앱은 계속 동작해야 한다(다음 확인 때 다시 시도).
                return
            }
            _modelStates.update { current ->
                AppLanguage.entries.associateWith { language ->
                    when {
                        current[language] is ModelState.Downloading -> ModelState.Downloading
                        downloadedTags.contains(language.mlKitTag) -> ModelState.Installed
                        else -> ModelState.NotInstalled
                    }
                }
            }
            refreshedOnce = true
        }
    }

    override suspend fun downloadModel(language: AppLanguage) {
        downloadLock.withLock {
            _modelStates.update { it + (language to ModelState.Downloading) }
            val model = TranslateRemoteModel.Builder(language.mlKitTag).build()
            // Wi-Fi를 강제하지 않고(모바일 데이터에서도 받을 수 있게) 화면에서 Wi-Fi 권장 안내를 보여 준다.
            val conditions = DownloadConditions.Builder().build()
            try {
                modelManager.download(model, conditions).await()
                _modelStates.update { it + (language to ModelState.Installed) }
            } catch (e: CancellationException) {
                _modelStates.update { it + (language to ModelState.NotInstalled) }
                throw e
            } catch (e: Exception) {
                val failure = TranslationException.ModelDownloadFailed(language, e.message)
                _modelStates.update { it + (language to ModelState.Failed(failure.message ?: "다운로드 실패")) }
                throw failure
            }
        }
    }

    override suspend fun deleteModel(language: AppLanguage) {
        downloadLock.withLock {
            val model = TranslateRemoteModel.Builder(language.mlKitTag).build()
            try {
                modelManager.deleteDownloadedModel(model).await()
                _modelStates.update { it + (language to ModelState.NotInstalled) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throw TranslationException.ModelDeleteFailed(language, e.message)
            }
        }
    }

    override suspend fun translate(
        text: String,
        source: AppLanguage,
        target: AppLanguage,
    ): TranslationResult {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) throw TranslationException.EmptyInput
        if (source == target) {
            return TranslationResult(
                sourceLanguage = source,
                targetLanguage = target,
                sourceText = trimmed,
                translatedText = trimmed,
                engineName = engineName,
            )
        }

        if (!refreshedOnce) refreshModelStates()

        val states = _modelStates.value
        val missing = listOf(source, target).filter { states[it] != ModelState.Installed }
        if (missing.isNotEmpty()) throw TranslationException.MissingModel(missing)

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(source.mlKitTag)
            .setTargetLanguage(target.mlKitTag)
            .build()
        val translator = try {
            Translation.getClient(options)
        } catch (e: Exception) {
            throw TranslationException.EngineError(e)
        }

        return try {
            val translated = translator.translate(trimmed).await()
            TranslationResult(
                sourceLanguage = source,
                targetLanguage = target,
                sourceText = trimmed,
                translatedText = translated,
                engineName = engineName,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw TranslationException.EngineError(e)
        } finally {
            translator.close()
        }
    }
}
