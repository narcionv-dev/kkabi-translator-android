package com.kkabi.translator.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.kkabi.translator.domain.model.AppLanguage
import com.kkabi.translator.domain.model.ConversationItem

/** 대화 기록 테이블. 날짜/시간·원문 언어·원문·번역 언어·번역 결과만 기기 안에 저장한다. */
@Entity(tableName = "translation_history")
data class TranslationHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestamp: Long,
    val sourceLanguage: String,
    val sourceText: String,
    val targetLanguage: String,
    val translatedText: String,
)

fun TranslationHistoryEntity.toDomain(): ConversationItem = ConversationItem(
    id = id,
    timestamp = timestamp,
    sourceLanguage = AppLanguage.fromTagOrDefault(sourceLanguage, AppLanguage.KOREAN),
    sourceText = sourceText,
    targetLanguage = AppLanguage.fromTagOrDefault(targetLanguage, AppLanguage.KOREAN),
    translatedText = translatedText,
)

fun ConversationItem.toEntity(): TranslationHistoryEntity = TranslationHistoryEntity(
    id = id,
    timestamp = timestamp,
    sourceLanguage = sourceLanguage.bcp47,
    sourceText = sourceText,
    targetLanguage = targetLanguage.bcp47,
    translatedText = translatedText,
)
