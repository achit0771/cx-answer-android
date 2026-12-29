package com.cxanswer.answer

import com.cxanswer.model.AnswerResult
import com.cxanswer.model.AnswerSource
import com.cxanswer.model.Question

/** External sources are opt-in. Only a user confirmation can create a trusted record. */
class AnswerEngine(
    private val local: suspend (Question) -> Int?,
    private val bank: (suspend (Question) -> Reply)? = null,
    private val llm: (suspend (Question) -> Reply)? = null,
) {
    suspend fun answer(question: Question): AnswerResult {
        val confirmed = local(question)
        if (confirmed != null && confirmed in question.options.indices)
            return AnswerResult(confirmed, AnswerSource.USER)
        if (bank != null) when (val reply = bank.invoke(question)) {
            is Reply.Failure -> return AnswerResult(detail = "题库 · " + reply.message)
            is Reply.Hit -> {
                val i = QuestionBankClient.mapAnswerToOption(reply.answer, question.options)
                return if (i < 0) AnswerResult(detail = "题库答案不唯一或不匹配，请手动确认")
                else AnswerResult(i, AnswerSource.BANK)
            }
            Reply.Miss -> Unit
        }
        if (llm != null) when (val reply = llm.invoke(question)) {
            is Reply.Failure -> return AnswerResult(detail = "AI · " + reply.message)
            is Reply.Hit -> {
                val i = OptionMatcher.modelLetter(reply.answer, question.options.size)
                if (i >= 0) return AnswerResult(i, AnswerSource.LLM)
            }
            Reply.Miss -> Unit
        }
        return AnswerResult(detail = when {
            llm != null -> "AI 无法确定，请手动判断"
            bank != null -> "题库未命中，可在应用中记录答案"
            else -> "本地未收录，可在应用中记录答案"
        })
    }
}
