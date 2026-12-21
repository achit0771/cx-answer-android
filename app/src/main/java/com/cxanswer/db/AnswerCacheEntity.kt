package com.cxanswer.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "answer_cache")
data class AnswerCacheEntity(
    @PrimaryKey val questionHash: String,
    val stem: String,
    val optionsJson: String,
    val answerIndex: Int,
    val updatedAt: Long,
)
