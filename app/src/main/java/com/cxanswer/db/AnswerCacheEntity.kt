package com.cxanswer.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.cxanswer.model.Question
import org.json.JSONArray

@Entity(tableName = "answer_cache")
data class AnswerCacheEntity(
    @PrimaryKey val questionHash: String,
    val stem: String,
    val optionsJson: String,
    val answerIndex: Int,
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "0") val confirmed: Boolean = false,
    @ColumnInfo(defaultValue = "'旧缓存'") val origin: String = "旧缓存",
) {
    fun question(): Question? = runCatching {
        val a = JSONArray(optionsJson)
        require(a.length() in 2..8)
        Question(stem, List(a.length()) { a.getString(it) })
    }.getOrNull()

    fun verifiedIndex(q: Question): Int? = answerIndex.takeIf {
        confirmed && it in q.options.indices && question() == q
    }
}
