package com.kkabi.translator.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.AppSettings
import com.kkabi.translator.domain.model.FontScaleOption
import com.kkabi.translator.domain.model.InputMode
import com.kkabi.translator.domain.model.TranslationDirection
import com.kkabi.translator.domain.model.TtsSpeed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

/** 사용자 설정 저장소 계약(DataStore 구현·테스트용 가짜 구현이 같은 계약을 쓴다). */
interface SettingsStore {
    val settings: Flow<AppSettings>
    suspend fun current(): AppSettings
    suspend fun update(transform: (AppSettings) -> AppSettings)
    suspend fun setMode(mode: InputMode)
    suspend fun setManualDirection(direction: TranslationDirection)
    suspend fun setPartnerLanguage(language: AppLanguage)
    suspend fun setTtsSpeed(speed: TtsSpeed)
    suspend fun setFontScale(option: FontScaleOption)
    suspend fun setInitialModelPromptDone(done: Boolean)
    suspend fun setTtsSupport(support: Map<AppLanguage, Boolean>)
}

private val Context.translatorSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "translator_settings",
)

fun createAppPreferences(context: Context): AppPreferences =
    AppPreferences(context.applicationContext.translatorSettingsDataStore)

/**
 * DataStore Preferences 기반 설정 저장소.
 *
 * 저장 항목: 자동/수동 모드, 수동 방향, 상대 언어, TTS 속도, 글자 크기,
 * 첫 실행 안내 여부, 언어별 TTS 사용 가능 여부.
 */
class AppPreferences(private val dataStore: DataStore<Preferences>) : SettingsStore {

    override val settings: Flow<AppSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { it.toAppSettings() }

    override suspend fun current(): AppSettings = settings.first()

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        dataStore.edit { prefs ->
            val updated = transform(prefs.toAppSettings())
            prefs.writeFrom(updated)
        }
    }

    override suspend fun setMode(mode: InputMode) = update { it.copy(mode = mode) }

    override suspend fun setManualDirection(direction: TranslationDirection) =
        update { it.copy(manualDirection = direction) }

    override suspend fun setPartnerLanguage(language: AppLanguage) =
        update { it.copy(partnerLanguage = language) }

    override suspend fun setTtsSpeed(speed: TtsSpeed) = update { it.copy(ttsSpeed = speed) }

    override suspend fun setFontScale(option: FontScaleOption) = update { it.copy(fontScale = option) }

    override suspend fun setInitialModelPromptDone(done: Boolean) =
        update { it.copy(initialModelPromptDone = done) }

    override suspend fun setTtsSupport(support: Map<AppLanguage, Boolean>) =
        update { it.copy(ttsSupport = support) }

    companion object {
        internal val KEY_MODE = stringPreferencesKey("mode")
        internal val KEY_MANUAL_DIRECTION = stringPreferencesKey("manual_direction")
        internal val KEY_PARTNER_LANGUAGE = stringPreferencesKey("partner_language")
        internal val KEY_TTS_SPEED = stringPreferencesKey("tts_speed")
        internal val KEY_FONT_SCALE = stringPreferencesKey("font_scale")
        internal val KEY_INITIAL_MODEL_PROMPT_DONE = booleanPreferencesKey("initial_model_prompt_done")
        internal val KEY_TTS_CHECKED = booleanPreferencesKey("tts_checked")
        internal val KEY_TTS_SUPPORTED_TAGS = stringSetPreferencesKey("tts_supported_tags")
    }
}

internal fun Preferences.toAppSettings(): AppSettings {
    val ttsChecked = this[AppPreferences.KEY_TTS_CHECKED] ?: false
    val supportedTags = this[AppPreferences.KEY_TTS_SUPPORTED_TAGS] ?: emptySet()
    val ttsSupport = if (!ttsChecked) {
        emptyMap()
    } else {
        AppLanguage.entries.associateWith { it.bcp47 in supportedTags }
    }
    return AppSettings(
        mode = enumOrDefault(this[AppPreferences.KEY_MODE], InputMode.AUTO),
        manualDirection = enumOrDefault(
            this[AppPreferences.KEY_MANUAL_DIRECTION],
            TranslationDirection.KOREAN_TO_PARTNER,
        ),
        partnerLanguage = AppLanguage.fromTagOrDefault(this[AppPreferences.KEY_PARTNER_LANGUAGE]),
        ttsSpeed = enumOrDefault(this[AppPreferences.KEY_TTS_SPEED], TtsSpeed.NORMAL),
        fontScale = enumOrDefault(this[AppPreferences.KEY_FONT_SCALE], FontScaleOption.LARGE),
        initialModelPromptDone = this[AppPreferences.KEY_INITIAL_MODEL_PROMPT_DONE] ?: false,
        ttsSupport = ttsSupport,
    )
}

internal fun androidx.datastore.preferences.core.MutablePreferences.writeFrom(settings: AppSettings) {
    this[AppPreferences.KEY_MODE] = settings.mode.name
    this[AppPreferences.KEY_MANUAL_DIRECTION] = settings.manualDirection.name
    this[AppPreferences.KEY_PARTNER_LANGUAGE] = settings.partnerLanguage.bcp47
    this[AppPreferences.KEY_TTS_SPEED] = settings.ttsSpeed.name
    this[AppPreferences.KEY_FONT_SCALE] = settings.fontScale.name
    this[AppPreferences.KEY_INITIAL_MODEL_PROMPT_DONE] = settings.initialModelPromptDone
    // TTS 확인 결과: 지원하는 언어 태그 집합. 비어 있으면 "아직 확인 전"과 구분하기 위해 KEY_TTS_CHECKED를 함께 쓴다.
    this[AppPreferences.KEY_TTS_CHECKED] = settings.ttsSupport.isNotEmpty()
    this[AppPreferences.KEY_TTS_SUPPORTED_TAGS] =
        settings.ttsSupport.filterValues { it }.keys.map { it.bcp47 }.toSet()
}

private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: default
