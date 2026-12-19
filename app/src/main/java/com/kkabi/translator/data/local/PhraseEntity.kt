package com.kkabi.translator.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.kkabi.translator.domain.model.Phrase

/**
 * 자주 쓰는 말 테이블.
 *
 * · 내장 15개: [fixedKey]가 있고 [isBuiltIn] = true. 번역은 [com.kkabi.translator.domain.model.BuiltInPhrases]의 고정 문장.
 * · 사용자 추가 문장: [fixedKey] = null. 누를 때 선택된 상대 언어로 번역 엔진이 번역한다.
 */
@Entity(
    tableName = "phrases",
    indices = [Index(value = ["fixedKey"], unique = true)],
)
data class PhraseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val korean: String,
    val fixedKey: String? = null,
    val isBuiltIn: Boolean = false,
    val isFavorite: Boolean = false,
    val createdAt: Long,
)

fun PhraseEntity.toDomain(): Phrase = Phrase(
    id = id,
    korean = korean,
    fixedKey = fixedKey,
    isBuiltIn = isBuiltIn,
    isFavorite = isFavorite,
)
