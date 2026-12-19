package com.kkabi.translator.domain.model

/** 자주 쓰는 말 한 줄. 내장 15개는 [fixedKey]로 검수된 고정 번역을 찾는다. */
data class Phrase(
    val id: Long = 0L,
    val korean: String,
    val fixedKey: String? = null,
    val isBuiltIn: Boolean = false,
    val isFavorite: Boolean = false,
) {
    /** 내장 문장이면 언어별 검수된 고정 번역을 돌려준다. 사용자 문장이면 null(번역 엔진 사용). */
    fun fixedTranslation(language: AppLanguage): String? =
        fixedKey?.let { BuiltInPhrases.translation(it, language) }
}
