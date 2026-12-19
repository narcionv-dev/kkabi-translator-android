package com.kkabi.translator.data.local

import com.kkabi.translator.domain.model.BuiltInPhrases
import com.kkabi.translator.domain.model.Phrase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 자주 쓰는 말 저장소 계약. */
interface PhraseRepository {
    fun observeAll(): Flow<List<Phrase>>

    /** 내장 15개가 아직 없으면 넣는다(최초 실행 시 1회). */
    suspend fun ensureSeeded()

    /** 사용자 문장을 추가한다. 비어 있거나 이미 있는 문장이면 null. */
    suspend fun addUserPhrase(korean: String): Long?

    suspend fun setFavorite(id: Long, favorite: Boolean)

    /** 사용자 문장만 삭제한다(내장 문장은 지우지 않음). */
    suspend fun deleteUserPhrase(id: Long)
}

class RoomPhraseRepository(private val dao: PhraseDao) : PhraseRepository {

    override fun observeAll(): Flow<List<Phrase>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun ensureSeeded() {
        if (dao.count() > 0) return
        val now = System.currentTimeMillis()
        val seeds = BuiltInPhrases.all.mapIndexed { index, phrase ->
            PhraseEntity(
                korean = phrase.korean,
                fixedKey = phrase.key,
                isBuiltIn = true,
                isFavorite = false,
                createdAt = now + index,
            )
        }
        dao.insertAll(seeds)
    }

    override suspend fun addUserPhrase(korean: String): Long? {
        val trimmed = korean.trim()
        if (trimmed.isEmpty()) return null
        if (dao.findByKorean(trimmed) != null) return null
        return dao.insert(
            PhraseEntity(
                korean = trimmed,
                fixedKey = null,
                isBuiltIn = false,
                isFavorite = false,
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    override suspend fun setFavorite(id: Long, favorite: Boolean) {
        val entity = dao.findById(id) ?: return
        dao.update(entity.copy(isFavorite = favorite))
    }

    override suspend fun deleteUserPhrase(id: Long) = dao.deleteUserPhrase(id)
}
