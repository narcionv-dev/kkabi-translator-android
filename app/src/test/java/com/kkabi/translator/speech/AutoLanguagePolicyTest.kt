package com.kkabi.translator.speech

import com.kkabi.translator.domain.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoLanguagePolicyTest {

    private fun detection(language: AppLanguage?, confidence: Float) = LanguageDetection(
        language = language,
        confidence = confidence,
        reason = if (language == null) DetectionReason.UNCERTAIN else DetectionReason.MLKIT_STRONG,
    )

    @Test
    fun `confident Korean gives UseKorean`() {
        val policy = AutoLanguagePolicy()
        val decision = policy.evaluate(detection(AppLanguage.KOREAN, 0.9f), AppLanguage.JAPANESE)
        assertTrue(decision is AutoDecision.UseKorean)
    }

    @Test
    fun `current partner gives UsePartner`() {
        val policy = AutoLanguagePolicy()
        val decision = policy.evaluate(detection(AppLanguage.JAPANESE, 0.95f), AppLanguage.JAPANESE)
        assertTrue(decision is AutoDecision.UsePartner)
        assertEquals(AppLanguage.JAPANESE, (decision as AutoDecision.UsePartner).language)
    }

    @Test
    fun `ambiguous detection keeps current language`() {
        val policy = AutoLanguagePolicy()
        val decision = policy.evaluate(detection(null, 0.3f), AppLanguage.JAPANESE)
        assertTrue(decision is AutoDecision.KeepCurrent)
        assertEquals(DetectionReason.UNCERTAIN, detection(null, 0.3f).reason)
    }

    @Test
    fun `low confidence detection keeps current language`() {
        val policy = AutoLanguagePolicy()
        val decision = policy.evaluate(detection(AppLanguage.KOREAN, 0.4f), AppLanguage.JAPANESE)
        assertTrue(decision is AutoDecision.KeepCurrent)
    }

    @Test
    fun `another foreign language needs two consecutive detections before switching`() {
        val policy = AutoLanguagePolicy()
        val first = policy.evaluate(detection(AppLanguage.SPANISH, 0.8f), AppLanguage.JAPANESE)
        assertTrue(first is AutoDecision.KeepCurrent)
        val second = policy.evaluate(detection(AppLanguage.SPANISH, 0.8f), AppLanguage.JAPANESE)
        assertTrue(second is AutoDecision.SwitchPartner)
        assertEquals(AppLanguage.JAPANESE, (second as AutoDecision.SwitchPartner).from)
        assertEquals(AppLanguage.SPANISH, second.to)
    }

    @Test
    fun `different foreign detections do not accumulate`() {
        val policy = AutoLanguagePolicy()
        assertTrue(policy.evaluate(detection(AppLanguage.SPANISH, 0.8f), AppLanguage.JAPANESE) is AutoDecision.KeepCurrent)
        assertTrue(policy.evaluate(detection(AppLanguage.ITALIAN, 0.8f), AppLanguage.JAPANESE) is AutoDecision.KeepCurrent)
        assertTrue(policy.evaluate(detection(AppLanguage.SPANISH, 0.8f), AppLanguage.JAPANESE) is AutoDecision.KeepCurrent)
    }

    @Test
    fun `very high confidence foreign script switches immediately`() {
        val policy = AutoLanguagePolicy()
        val decision = policy.evaluate(detection(AppLanguage.RUSSIAN, 0.95f), AppLanguage.JAPANESE)
        assertTrue(decision is AutoDecision.SwitchPartner)
        assertEquals(AppLanguage.RUSSIAN, (decision as AutoDecision.SwitchPartner).to)
    }

    @Test
    fun `ambiguous result resets pending consecutive count`() {
        val policy = AutoLanguagePolicy()
        assertTrue(policy.evaluate(detection(AppLanguage.SPANISH, 0.8f), AppLanguage.JAPANESE) is AutoDecision.KeepCurrent)
        assertTrue(policy.evaluate(detection(null, 0.2f), AppLanguage.JAPANESE) is AutoDecision.KeepCurrent)
        assertTrue(policy.evaluate(detection(AppLanguage.SPANISH, 0.8f), AppLanguage.JAPANESE) is AutoDecision.KeepCurrent)
    }

    @Test
    fun `reset clears pending detections`() {
        val policy = AutoLanguagePolicy()
        policy.evaluate(detection(AppLanguage.SPANISH, 0.8f), AppLanguage.JAPANESE)
        policy.reset()
        assertTrue(policy.evaluate(detection(AppLanguage.SPANISH, 0.8f), AppLanguage.JAPANESE) is AutoDecision.KeepCurrent)
    }
}
