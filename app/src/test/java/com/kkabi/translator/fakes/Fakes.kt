package com.kkabi.translator.fakes

import android.graphics.Bitmap
import com.kkabi.translator.data.local.HistoryRepository
import com.kkabi.translator.data.local.PhraseRepository
import com.kkabi.translator.data.local.SettingsStore
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.AppSettings
import com.kkabi.translator.domain.model.BuiltInPhrases
import com.kkabi.translator.domain.model.ConversationItem
import com.kkabi.translator.domain.model.FontScaleOption
import com.kkabi.translator.domain.model.InputMode
import com.kkabi.translator.domain.model.Phrase
import com.kkabi.translator.domain.model.TranslationDirection
import com.kkabi.translator.domain.model.TranslationResult
import com.kkabi.translator.domain.model.TtsSpeed
import com.kkabi.translator.ocr.OcrEngine
import com.kkabi.translator.ocr.OcrLanguageSupport
import com.kkabi.translator.ocr.OcrResult
import com.kkabi.translator.speech.LanguageDetection
import com.kkabi.translator.speech.LanguageDetector
import com.kkabi.translator.speech.SpeechEngine
import com.kkabi.translator.speech.SpeechRecognitionError
import com.kkabi.translator.speech.SpeechRecognitionResult
import com.kkabi.translator.speech.TtsEngine
import com.kkabi.translator.speech.TtsResult
import com.kkabi.translator.translation.ModelState
import com.kkabi.translator.translation.TranslationEngine
import com.kkabi.translator.translation.TranslationException
import com.kkabi.translator.util.ConnectivityObserver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class InMemorySettingsStore(
    initial: AppSettings = AppSettings(initialModelPromptDone = true),
) : SettingsStore {
    private val _settings = MutableStateFlow(initial)
    override val settings: Flow<AppSettings> = _settings

    override suspend fun current(): AppSettings = _settings.value
    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        _settings.update(transform)
    }

    override suspend fun setMode(mode: InputMode) = update { it.copy(mode = mode) }
    override suspend fun setManualDirection(direction: TranslationDirection) = update { it.copy(manualDirection = direction) }
    override suspend fun setPartnerLanguage(language: AppLanguage) = update { it.copy(partnerLanguage = language) }
    override suspend fun setTtsSpeed(speed: TtsSpeed) = update { it.copy(ttsSpeed = speed) }
    override suspend fun setFontScale(option: FontScaleOption) = update { it.copy(fontScale = option) }
    override suspend fun setInitialModelPromptDone(done: Boolean) = update { it.copy(initialModelPromptDone = done) }
    override suspend fun setTtsSupport(support: Map<AppLanguage, Boolean>) = update { it.copy(ttsSupport = support) }
}

class FakeTranslationEngine(
    initialStates: Map<AppLanguage, ModelState> = AppLanguage.entries.associateWith { ModelState.Installed },
    var translateLambda: (String, AppLanguage, AppLanguage) -> String = { text, _, target -> "[${target.mlKitTag}] $text" },
) : TranslationEngine {
    override val engineName: String = "Fake 번역"
    override val requiresNetwork: Boolean = false
    override val supportsOfflineModels: Boolean = true

    private val _modelStates = MutableStateFlow(initialStates)
    override val modelStates: StateFlow<Map<AppLanguage, ModelState>> = _modelStates.asStateFlow()

    val translateCalls = mutableListOf<Triple<String, AppLanguage, AppLanguage>>()
    val downloaded = mutableListOf<AppLanguage>()
    val deleted = mutableListOf<AppLanguage>()
    var refreshCount = 0
    var downloadFailure: Exception? = null
    var deleteFailure: Exception? = null
    var translateFailure: Exception? = null

    fun setModelState(language: AppLanguage, state: ModelState) {
        _modelStates.update { it + (language to state) }
    }

    override suspend fun refreshModelStates() {
        refreshCount++
    }

    override suspend fun downloadModel(language: AppLanguage) {
        downloadFailure?.let { throw it }
        _modelStates.update { it + (language to ModelState.Downloading) }
        _modelStates.update { it + (language to ModelState.Installed) }
        downloaded.add(language)
    }

    override suspend fun deleteModel(language: AppLanguage) {
        deleteFailure?.let { throw it }
        _modelStates.update { it + (language to ModelState.NotInstalled) }
        deleted.add(language)
    }

    override suspend fun translate(
        text: String,
        source: AppLanguage,
        target: AppLanguage,
    ): TranslationResult {
        translateCalls.add(Triple(text, source, target))
        translateFailure?.let { throw it }
        if (text.isBlank()) throw TranslationException.EmptyInput
        val states = _modelStates.value
        val missing = listOf(source, target).distinct().filter { states[it] != ModelState.Installed }
        if (missing.isNotEmpty()) throw TranslationException.MissingModel(missing)
        val trimmed = text.trim()
        return TranslationResult(
            sourceLanguage = source,
            targetLanguage = target,
            sourceText = trimmed,
            translatedText = translateLambda(trimmed, source, target),
            engineName = engineName,
        )
    }
}

class FakeHistoryRepository : HistoryRepository {
    private val _items = MutableStateFlow<List<ConversationItem>>(emptyList())
    private var nextId = 1L
    var addFailure: Exception? = null

    val items: List<ConversationItem> get() = _items.value

    override fun observeAll(): Flow<List<ConversationItem>> = _items

    override suspend fun add(item: ConversationItem): Long {
        addFailure?.let { throw it }
        val id = if (item.id != 0L) item.id else nextId++
        _items.update { listOf(item.copy(id = id)) + it }
        return id
    }

    override suspend fun delete(id: Long) {
        _items.update { list -> list.filterNot { it.id == id } }
    }

    override suspend fun clearAll() {
        _items.value = emptyList()
    }
}

class FakePhraseRepository : PhraseRepository {
    private val _phrases = MutableStateFlow<List<Phrase>>(emptyList())
    private var nextId = 1L
    var seeded = false

    val phrases: List<Phrase> get() = _phrases.value

    override fun observeAll(): Flow<List<Phrase>> = _phrases

    override suspend fun ensureSeeded() {
        if (_phrases.value.isNotEmpty()) return
        seeded = true
        _phrases.value = BuiltInPhrases.all.map { builtIn ->
            Phrase(
                id = nextId++,
                korean = builtIn.korean,
                fixedKey = builtIn.key,
                isBuiltIn = true,
                isFavorite = false,
            )
        }
    }

    override suspend fun addUserPhrase(korean: String): Long? {
        val trimmed = korean.trim()
        if (trimmed.isEmpty()) return null
        if (_phrases.value.any { it.korean == trimmed }) return null
        val phrase = Phrase(id = nextId++, korean = trimmed, fixedKey = null, isBuiltIn = false, isFavorite = false)
        _phrases.update { listOf(phrase) + it }
        return phrase.id
    }

    override suspend fun setFavorite(id: Long, favorite: Boolean) {
        _phrases.update { list -> list.map { if (it.id == id) it.copy(isFavorite = favorite) else it } }
    }

    override suspend fun deleteUserPhrase(id: Long) {
        _phrases.update { list -> list.filterNot { it.id == id && !it.isBuiltIn } }
    }
}

class FakeSpeechEngine : SpeechEngine {
    private val queued = mutableMapOf<AppLanguage, ArrayDeque<Result<SpeechRecognitionResult>>>()
    val requestedLanguages = mutableListOf<AppLanguage>()
    var available = true
    var cancelCount = 0
    var destroyCount = 0
    /** true면 [recognize]가 취소될 때까지 멈춰 있어 "듣는 중" 상태를 검사할 수 있다. */
    var holdRecognition = false

    fun enqueue(language: AppLanguage, text: String, confidence: Float = 0.9f) {
        enqueueResult(language, Result.success(SpeechRecognitionResult(text, confidence)))
    }

    fun enqueueError(language: AppLanguage, error: SpeechRecognitionError) {
        enqueueResult(language, Result.failure(error))
    }

    private fun enqueueResult(language: AppLanguage, result: Result<SpeechRecognitionResult>) {
        queued.getOrPut(language) { ArrayDeque() }.addLast(result)
    }

    override fun isAvailable(): Boolean = available

    override suspend fun recognize(language: AppLanguage): SpeechRecognitionResult {
        requestedLanguages.add(language)
        if (!available) throw SpeechRecognitionError.Unavailable
        if (holdRecognition) kotlinx.coroutines.awaitCancellation()
        val result = queued[language]?.removeFirstOrNull() ?: Result.failure(SpeechRecognitionError.NoMatch)
        return result.getOrThrow()
    }

    override fun cancel() {
        cancelCount++
    }

    override fun destroy() {
        destroyCount++
    }
}

class FakeLanguageDetector(
    var detector: (String) -> LanguageDetection = { LanguageDecisionCombinerDefault.detect(it) },
) : LanguageDetector {
    override suspend fun detect(text: String): LanguageDetection = detector(text)
}

/** 테스트 기본 감지기: 문자셋만 보는 [com.kkabi.translator.speech.LanguageDecisionCombiner]와 같은 규칙. */
object LanguageDecisionCombinerDefault {
    fun detect(text: String): LanguageDetection =
        com.kkabi.translator.speech.LanguageDecisionCombiner.combine(text, emptyList(), mlKitAvailable = false)
}

class FakeTtsEngine : TtsEngine {
    private val _isReady = MutableStateFlow(true)
    override val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _availability = MutableStateFlow(AppLanguage.entries.associateWith { true })
    override val availability: StateFlow<Map<AppLanguage, Boolean>> = _availability.asStateFlow()

    val spoken = mutableListOf<Triple<String, AppLanguage, TtsSpeed>>()
    var resultProvider: (String, AppLanguage) -> TtsResult = { _, _ -> TtsResult.Completed }
    var stopCount = 0
    var releaseCount = 0
    var ensureInitializedCount = 0
    /** 설정하면 완료될 때까지 [speak]가 끝나지 않는다(연속 대화의 TTS 완료 대기 검증용). */
    var speakGate: CompletableDeferred<Unit>? = null

    override fun ensureInitialized() {
        ensureInitializedCount++
    }

    override suspend fun speak(text: String, language: AppLanguage, speed: TtsSpeed): TtsResult {
        spoken.add(Triple(text, language, speed))
        speakGate?.await()
        return resultProvider(text, language)
    }

    override fun stop() {
        stopCount++
    }

    override fun release() {
        releaseCount++
    }
}

class FakeConnectivityObserver(initial: Boolean = true) : ConnectivityObserver {
    private val _isOnline = MutableStateFlow(initial)
    override val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    fun setOnline(online: Boolean) {
        _isOnline.value = online
    }
}

class FakeOcrEngine : OcrEngine {
    var result: OcrResult = OcrResult.Success(emptyList())
    var supported: (AppLanguage) -> Boolean = { OcrLanguageSupport.isSupported(it) }
    val requestedLanguages = mutableListOf<AppLanguage>()

    override fun isLanguageSupported(language: AppLanguage): Boolean = supported(language)

    override suspend fun recognize(bitmap: Bitmap, language: AppLanguage): OcrResult {
        requestedLanguages.add(language)
        return result
    }
}
