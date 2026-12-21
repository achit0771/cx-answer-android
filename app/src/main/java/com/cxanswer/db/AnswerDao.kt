package com.cxanswer.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface AnswerDao {
    @Query("SELECT * FROM answer_cache WHERE questionHash = :hash LIMIT 1")
    suspend fun find(hash: String): AnswerCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AnswerCacheEntity)
}
