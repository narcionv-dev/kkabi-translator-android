package com.kkabi.translator.ocr

import com.kkabi.translator.domain.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrLanguageSupportTest {

    @Test
    fun `selects the ML Kit model for each language`() {
        assertEquals(OcrModel.KOREAN, OcrLanguageSupport.modelFor(AppLanguage.KOREAN))
        assertEquals(OcrModel.JAPANESE, OcrLanguageSupport.modelFor(AppLanguage.JAPANESE))
        assertEquals(OcrModel.CHINESE, OcrLanguageSupport.modelFor(AppLanguage.CHINESE))
        assertEquals(OcrModel.LATIN, OcrLanguageSupport.modelFor(AppLanguage.SPANISH))
        assertEquals(OcrModel.LATIN, OcrLanguageSupport.modelFor(AppLanguage.ITALIAN))
        assertEquals(OcrModel.UNSUPPORTED, OcrLanguageSupport.modelFor(AppLanguage.RUSSIAN))
    }

    @Test
    fun `russian is unsupported with the agreed guidance message`() {
        assertFalse(OcrLanguageSupport.isSupported(AppLanguage.RUSSIAN))
        assertEquals("사진 인식 미지원 → 텍스트로 입력해 주세요", OcrLanguageSupport.RUSSIAN_UNSUPPORTED_MESSAGE)
    }

    @Test
    fun `korean japanese chinese latin languages are supported`() {
        listOf(
            AppLanguage.KOREAN,
            AppLanguage.JAPANESE,
            AppLanguage.CHINESE,
            AppLanguage.SPANISH,
            AppLanguage.ITALIAN,
        ).forEach { assertTrue(it.name, OcrLanguageSupport.isSupported(it)) }
    }
}
