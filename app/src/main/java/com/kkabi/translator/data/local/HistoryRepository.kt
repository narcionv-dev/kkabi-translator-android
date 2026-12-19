package com.kkabi.translator.data.local

import com.kkabi.translator.domain.model.ConversationItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 대화 기록 저장소 계약. */
interface HistoryRepository {
    fun observeAll(): Flow<List<ConversationItem>>
    suspend fun add(item: ConversationItem): Long
    suspend fun delete(id: Long)
    suspend fun clearAll()
}

/** Room으로 기기 안에만 저장하는 구현. */
class RoomHistoryRepository(private val dao: TranslationHistoryDao) : HistoryRepository {

    override fun observeAll(): Flow<List<ConversationItem>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun add(item: ConversationItem): Long =
        dao.insert(item.toEntity())

    override suspend fun delete(id: Long) = dao.deleteById(id)

    override suspend fun clearAll() = dao.clearAll()
}
