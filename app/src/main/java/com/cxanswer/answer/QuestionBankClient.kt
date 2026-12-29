package com.cxanswer.answer

import com.cxanswer.model.Question
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject

class QuestionBankClient(
    private val token: String,
    private val endpoint: String = "https://tk.enncy.cn/query",
) {
    suspend fun query(question: Question): Reply {
        if (token.isBlank()) return Reply.Failure("尚未配置题库")
        val url = endpoint.toHttpUrl().newBuilder()
            .addQueryParameter("token", token)
            .addQueryParameter("title", question.stem)
            .addQueryParameter("options", question.options.joinToString("\n"))
            .build()
        return Transport.execute(Request.Builder().url(url).build(), ::decode)
    }

    companion object {
        fun mapAnswerToOption(answer: String, options: List<String>) = OptionMatcher.match(answer, options)

        internal fun decode(json: JSONObject): Reply {
            val message = json.optString("message")
            if (json.optInt("code") != 1) {
                return when {
                    message.contains("token", ignoreCase = true) || message.contains("密钥") ->
                        Reply.Failure("凭据无效，请检查题库设置")
                    message.contains("积分") || message.contains("余额") -> Reply.Failure("题库积分不足")
                    message.contains("频繁") -> Reply.Failure("请求过于频繁")
                    listOf("未找到", "未搜索到", "暂无答案", "查无此题", "未查询到", "未命中")
                        .any(message::contains) -> Reply.Miss
                    else -> Reply.Failure("查询失败，请检查题库配置")
                }
            }
            val data = json.optJSONObject("data") ?: return Reply.Failure("题库响应格式异常")
            if (!data.has("answer")) return Reply.Failure("未返回答案字段")
            if (data.isNull("answer")) return Reply.Miss
            val answer = (data.opt("answer") as? String)?.trim() ?: return Reply.Failure("答案格式不受支持")
            return if (answer.isBlank()) Reply.Miss else Reply.Hit(answer)
        }
    }
}
