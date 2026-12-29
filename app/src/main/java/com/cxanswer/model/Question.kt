package com.cxanswer.model

import java.security.MessageDigest

data class Question(val stem: String, val options: List<String>) {
    /** Include order and field lengths. A shuffled question must be checked again. */
    fun fingerprint(): String {
        val bytes = (listOf(stem) + options).joinToString("") { it.length.toString() + ":" + it }
        return MessageDigest.getInstance("SHA-256").digest(bytes.toByteArray())
            .joinToString("") { "%02x".format(it.toInt() and 255) }
    }
}

enum class AnswerSource(val label: String) {
    USER("已确认"), BANK("题库建议"), LLM("AI 建议"), NONE("待确认")
}

data class AnswerResult(
    val optionIndex: Int = -1,
    val source: AnswerSource = AnswerSource.NONE,
    val detail: String = "",
) {
    fun display(): String = if (optionIndex in 0..7) {
        source.label + "  ·  " + ('A' + optionIndex)
    } else detail.ifBlank { "无法确定，请手动判断" }
}

data class Preview(val question: Question, val result: AnswerResult)
