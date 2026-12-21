package com.cxanswer.answer

import com.cxanswer.db.AnswerCacheEntity
import com.cxanswer.db.AnswerDao
import com.cxanswer.model.AnswerResult
import com.cxanswer.model.AnswerSource
import com.cxanswer.model.Question
import org.json.JSONArray
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 答题引擎：三层命中 —— 本地 Room 缓存精确匹配 -> LLM 作答 -> 不确定。
 */
class AnswerEngine(
    private val dao: AnswerDao,
    private val llm: () -> DeepSeekClient?,
) {

    suspend fun answer(question: Question): AnswerResult {
        val hash = question.fingerprint()

        // 1) 本地缓存命中
        dao.find(hash)?.let { cached ->
            return AnswerResult(cached.answerIndex, AnswerSource.CACHE, confidence = 1f)
        }

        // 2) LLM 作答
        val client = llm() ?: return AnswerResult(-1, AnswerSource.NONE)
        val index = client.chooseOption(question.stem, question.options)
        if (index < 0) return AnswerResult(-1, AnswerSource.NONE)

        // 3) 落库缓存
        withContext(Dispatchers.IO) {
            dao.upsert(
                AnswerCacheEntity(
                    questionHash = hash,
                    stem = question.stem,
                    optionsJson = JSONArray(question.options).toString(),
                    answerIndex = index,
                    updatedAt = System.currentTimeMillis(),
                )
            )
        }
        return AnswerResult(index, AnswerSource.LLM, confidence = 0.8f)
    }
}
