package com.kkabi.translator.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PhraseDao {

    @Query("SELECT * FROM phrases ORDER BY isFavorite DESC, isBuiltIn DESC, id ASC")
    fun observeAll(): Flow<List<PhraseEntity>>

    @Query("SELECT COUNT(*) FROM phrases")
    suspend fun count(): Int

    @Query("SELECT * FROM phrases WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): PhraseEntity?

    @Query("SELECT * FROM phrases WHERE korean = :korean LIMIT 1")
    suspend fun findByKorean(korean: String): PhraseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(phrase: PhraseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(phrases: List<PhraseEntity>)

    @Update
    suspend fun update(phrase: PhraseEntity)

    @Delete
    suspend fun delete(phrase: PhraseEntity)

    @Query("DELETE FROM phrases WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteUserPhrase(id: Long)
}
