package com.kkabi.translator.domain.model

/** 한 번의 번역 결과(원문·번역문·언어·엔진). */
data class TranslationResult(
    val sourceLanguage: AppLanguage,
    val targetLanguage: AppLanguage,
    val sourceText: String,
    val translatedText: String,
    val timestamp: Long = System.currentTimeMillis(),
    val engineName: String = "",
)
