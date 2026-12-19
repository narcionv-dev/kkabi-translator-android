package com.kkabi.translator.domain

import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.BuiltInPhrases
import com.kkabi.translator.domain.model.Phrase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltInPhrasesTest {

    @Test
    fun `provides the fifteen prompt phrases in order`() {
        val expected = listOf(
            "안녕하세요",
            "감사합니다",
            "잠시만 기다려 주세요",
            "천천히 말씀해 주세요",
            "다시 말씀해 주세요",
            "잘 모르겠습니다",
            "얼마인가요?",
            "이것은 무엇인가요?",
            "화장실이 어디인가요?",
            "도와주세요",
            "괜찮습니다",
            "잠시 기다려 주세요",
            "사진을 보여 주세요",
            "여기로 와 주세요",
            "다시 한번 말씀해 주세요",
        )
        assertEquals(15, BuiltInPhrases.all.size)
        assertEquals(expected, BuiltInPhrases.all.map { it.korean })
    }

    @Test
    fun `every phrase has fixed translations for all five partner languages`() {
        val keys = BuiltInPhrases.all.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
        val koreans = BuiltInPhrases.all.map { it.korean }
        assertEquals(koreans.size, koreans.toSet().size)

        BuiltInPhrases.all.forEach { phrase ->
            assertEquals(AppLanguage.PARTNER_LANGUAGES.toSet(), phrase.translations.keys)
            phrase.translations.forEach { (language, text) ->
                assertTrue("${phrase.key}/${language.name} 번역이 비어 있음", text.isNotBlank())
                assertTrue("${phrase.key}/${language.name} 번역이 한국어 그대로", text != phrase.korean)
            }
        }
    }

    @Test
    fun `translation lookup by key and language`() {
        assertEquals("こんにちは", BuiltInPhrases.translation("hello", AppLanguage.JAPANESE))
        assertEquals("¿Cuánto cuesta?", BuiltInPhrases.translation("how_much", AppLanguage.SPANISH))
        assertEquals("多少钱？", BuiltInPhrases.translation("how_much", AppLanguage.CHINESE))
        assertNull(BuiltInPhrases.translation("hello", AppLanguage.KOREAN))
        assertNull(BuiltInPhrases.translation("missing", AppLanguage.JAPANESE))
    }

    @Test
    fun `phrase fixedTranslation uses catalog for built-in and null for user phrase`() {
        val builtIn = Phrase(id = 1, korean = "안녕하세요", fixedKey = "hello", isBuiltIn = true)
        assertEquals("Hola", builtIn.fixedTranslation(AppLanguage.SPANISH))
        assertNotNull(builtIn.fixedTranslation(AppLanguage.JAPANESE))
        assertNull(builtIn.fixedTranslation(AppLanguage.KOREAN))

        val user = Phrase(id = 2, korean = "이거 얼마예요?", fixedKey = null, isBuiltIn = false)
        assertNull(user.fixedTranslation(AppLanguage.JAPANESE))
    }
}
