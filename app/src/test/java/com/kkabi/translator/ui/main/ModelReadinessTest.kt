package com.kkabi.translator.ui.main

import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.translation.ModelState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelReadinessTest {

    private fun states(vararg pairs: Pair<AppLanguage, ModelState>): Map<AppLanguage, ModelState> =
        AppLanguage.entries.associateWith { ModelState.NotInstalled } + mapOf(*pairs)

    @Test
    fun `ready when Korean and partner models are installed - offline translation possible`() {
        val states = states(AppLanguage.KOREAN to ModelState.Installed, AppLanguage.JAPANESE to ModelState.Installed)
        val banner = ModelReadiness.describe(AppLanguage.JAPANESE, states, isOnline = false)
        assertEquals(ModelReadinessKind.READY_OFFLINE, banner.kind)
        assertEquals("●", banner.icon)
        assertEquals("● 오프라인 번역 가능", banner.titleWithIcon)
        assertEquals(emptyList<AppLanguage>(), ModelReadiness.missingForPair(AppLanguage.JAPANESE, states))
    }

    @Test
    fun `missing models online shows model required with online hint`() {
        val states = states(AppLanguage.KOREAN to ModelState.Installed)
        val banner = ModelReadiness.describe(AppLanguage.JAPANESE, states, isOnline = true)
        assertEquals(ModelReadinessKind.MODEL_REQUIRED_ONLINE, banner.kind)
        assertEquals("⚠ 번역 모델 필요", banner.titleWithIcon)
        assertTrue(banner.subtitle.contains("온라인"))
        assertTrue(banner.subtitle.contains("일본어"))
        assertEquals(listOf(AppLanguage.JAPANESE), ModelReadiness.missingForPair(AppLanguage.JAPANESE, states))
    }

    @Test
    fun `missing models offline asks to connect first`() {
        val states = states(AppLanguage.JAPANESE to ModelState.Installed)
        val banner = ModelReadiness.describe(AppLanguage.JAPANESE, states, isOnline = false)
        assertEquals(ModelReadinessKind.MODEL_REQUIRED_OFFLINE, banner.kind)
        assertTrue(banner.subtitle.contains("오프라인"))
        assertTrue(banner.subtitle.contains("한국어"))
        assertEquals(listOf(AppLanguage.KOREAN), ModelReadiness.missingForPair(AppLanguage.JAPANESE, states))
    }

    @Test
    fun `downloading state is shown as progress`() {
        val states = states(AppLanguage.KOREAN to ModelState.Installed, AppLanguage.JAPANESE to ModelState.Downloading)
        val banner = ModelReadiness.describe(AppLanguage.JAPANESE, states, isOnline = true)
        assertEquals(ModelReadinessKind.DOWNLOADING, banner.kind)
        assertTrue(banner.title.contains("다운로드 중"))
        assertTrue(banner.subtitle.contains("일본어"))
    }

    @Test
    fun `pair missing list has no duplicates when partner is Korean`() {
        val states = states()
        assertEquals(listOf(AppLanguage.KOREAN), ModelReadiness.missingForPair(AppLanguage.KOREAN, states))
    }
}
