package com.kkabi.translator.data.local

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.AppSettings
import com.kkabi.translator.domain.model.FontScaleOption
import com.kkabi.translator.domain.model.InputMode
import com.kkabi.translator.domain.model.TranslationDirection
import com.kkabi.translator.domain.model.TtsSpeed
import org.junit.Assert.assertEquals
import org.junit.Test

class AppPreferencesMappingTest {

    @Test
    fun `empty preferences produce default settings`() {
        val restored = mutablePreferencesOf().toAppSettings()
        assertEquals(AppSettings(), restored)
        assertEquals(InputMode.AUTO, restored.mode)
        assertEquals(AppLanguage.JAPANESE, restored.partnerLanguage)
        assertEquals(TtsSpeed.NORMAL, restored.ttsSpeed)
        assertEquals(FontScaleOption.LARGE, restored.fontScale)
        assertEquals(emptyMap<AppLanguage, Boolean>(), restored.ttsSupport)
    }

    @Test
    fun `settings round trip through preferences`() {
        val settings = AppSettings(
            mode = InputMode.MANUAL,
            manualDirection = TranslationDirection.PARTNER_TO_KOREAN,
            partnerLanguage = AppLanguage.SPANISH,
            ttsSpeed = TtsSpeed.FAST,
            fontScale = FontScaleOption.EXTRA_LARGE,
            initialModelPromptDone = true,
            ttsSupport = mapOf(
                AppLanguage.KOREAN to true,
                AppLanguage.JAPANESE to false,
                AppLanguage.RUSSIAN to false,
                AppLanguage.SPANISH to true,
                AppLanguage.ITALIAN to false,
                AppLanguage.CHINESE to true,
            ),
        )
        val prefs = mutablePreferencesOf()
        prefs.writeFrom(settings)
        assertEquals(settings, prefs.toAppSettings())

        val updated = settings.copy(ttsSpeed = TtsSpeed.SLOW, partnerLanguage = AppLanguage.ITALIAN)
        prefs.writeFrom(updated)
        assertEquals(updated, prefs.toAppSettings())
    }

    @Test
    fun `all-unsupported tts support map is preserved as checked`() {
        val support = AppLanguage.entries.associateWith { false }
        val prefs = mutablePreferencesOf()
        prefs.writeFrom(AppSettings(ttsSupport = support))
        assertEquals(support, prefs.toAppSettings().ttsSupport)
    }

    @Test
    fun `unknown stored values fall back to defaults`() {
        val prefs = mutablePreferencesOf()
        prefs[AppPreferences.KEY_MODE] = "GARBAGE"
        prefs[AppPreferences.KEY_MANUAL_DIRECTION] = "NOPE"
        prefs[AppPreferences.KEY_PARTNER_LANGUAGE] = "en-US"
        prefs[AppPreferences.KEY_TTS_SPEED] = "TURBO"
        prefs[AppPreferences.KEY_FONT_SCALE] = "HUGE"
        val restored = prefs.toAppSettings()
        assertEquals(InputMode.AUTO, restored.mode)
        assertEquals(TranslationDirection.KOREAN_TO_PARTNER, restored.manualDirection)
        assertEquals(AppLanguage.JAPANESE, restored.partnerLanguage)
        assertEquals(TtsSpeed.NORMAL, restored.ttsSpeed)
        assertEquals(FontScaleOption.LARGE, restored.fontScale)
    }
}
