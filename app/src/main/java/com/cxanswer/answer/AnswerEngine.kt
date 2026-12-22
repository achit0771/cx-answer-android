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
 * 答题引擎：三层命中 —— Room 缓存 -> 题库 API -> DeepSeek 兜底。
 */
class AnswerEngine(
    private val dao: AnswerDao,
    private val bank: suspend () -> QuestionBankClient?,
    private val llm: () -> DeepSeekClient?,
) {

    suspend fun answer(question: Question): AnswerResult {
        val hash = question.fingerprint()

        // 1) 本地缓存命中
        dao.find(hash)?.let { cached ->
            return AnswerResult(cached.answerIndex, AnswerSource.CACHE, confidence = 1f)
        }

        var detail = ""

        // 2) 题库 API
        val bankClient = bank()
        if (bankClient != null) {
            val answerText = bankClient.query(question.stem, question.options)
            if (answerText != null) {
                val idx = QuestionBankClient.mapAnswerToOption(answerText, question.options)
                if (idx >= 0) {
                    cache(hash, question, idx)
                    return AnswerResult(idx, AnswerSource.BANK, confidence = 0.9f)
                } else {
                    detail = "映射失败 答案=[" + answerText.take(20) + "] 选项=[" + question.options.joinToString("/").take(50) + "]"
                }
            } else {
                detail = "题库未命中[" + question.stem.take(30) + "]"
            }
        }

        // 3) DeepSeek 兜底
        val client = llm()
        if (client == null) {
            return AnswerResult(-1, AnswerSource.NONE, detail = if (detail.isEmpty()) "未配置DeepSeek" else detail)
        }
        val index = client.chooseOption(question.stem, question.options)
        if (index < 0) return AnswerResult(-1, AnswerSource.NONE, detail = if (detail.isEmpty()) "DeepSeek无法确定" else detail)
        cache(hash, question, index)
        return AnswerResult(index, AnswerSource.LLM, confidence = 0.8f)
    }

    private suspend fun cache(hash: String, question: Question, index: Int) {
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
    }
}
