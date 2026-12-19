package com.kkabi.translator.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** 기기 안에만 저장되는 앱 데이터베이스(대화 기록 + 자주 쓰는 말). */
@Database(
    entities = [TranslationHistoryEntity::class, PhraseEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class TranslatorDatabase : RoomDatabase() {

    abstract fun translationHistoryDao(): TranslationHistoryDao

    abstract fun phraseDao(): PhraseDao

    companion object {
        private const val DATABASE_NAME = "kkabi_translator.db"

        fun create(context: Context): TranslatorDatabase =
            Room.databaseBuilder(context.applicationContext, TranslatorDatabase::class.java, DATABASE_NAME)
                .build()
    }
}
