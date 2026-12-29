package com.cxanswer.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.cxanswer.model.Question
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray

@Dao
abstract class AnswerDao {
    @Query("SELECT * FROM answer_cache WHERE questionHash = :hash LIMIT 1")
    abstract suspend fun find(hash: String): AnswerCacheEntity?

    @Query("SELECT * FROM answer_cache ORDER BY updatedAt DESC")
    abstract fun records(): Flow<List<AnswerCacheEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsert(entity: AnswerCacheEntity)

    @Query("DELETE FROM answer_cache WHERE questionHash = :hash")
    abstract suspend fun delete(hash: String)

    @Query("DELETE FROM answer_cache")
    abstract suspend fun clear()

    @Transaction
    open suspend fun confirm(question: Question, index: Int, origin: String, previousHash: String?) {
        require(index in question.options.indices)
        val hash = question.fingerprint()
        if (previousHash != null && previousHash != hash) delete(previousHash)
        upsert(AnswerCacheEntity(
            hash, question.stem, JSONArray(question.options).toString(), index,
            System.currentTimeMillis(), true, origin
        ))
    }
}
