package com.kkabi.translator.domain.model

/** 기기에 저장되는 대화 기록 한 줄. */
data class ConversationItem(
    val id: Long = 0L,
    val timestamp: Long,
    val sourceLanguage: AppLanguage,
    val sourceText: String,
    val targetLanguage: AppLanguage,
    val translatedText: String,
)
