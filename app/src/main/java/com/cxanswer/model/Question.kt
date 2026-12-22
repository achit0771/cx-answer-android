package com.cxanswer.model

/** 一道客观题：题干 + 选项文本列表 */
data class Question(
    val stem: String,
    val options: List<String>,
) {
    /** 题干 + 选项拼接的稳定指纹，用于防抖与缓存命中 */
    fun fingerprint(): String {
        return (stem + "\u0001" + options.joinToString("\u0002")).hashCode().toString(36)
    }
}

/** 答题结果：命中来源 + 选中的选项下标（-1 表示不确定不自动答）；detail 为诊断信息 */
data class AnswerResult(
    val optionIndex: Int,
    val source: AnswerSource,
    val confidence: Float = 0f,
    val detail: String = "",
)

enum class AnswerSource { CACHE, BANK, LLM, NONE }
