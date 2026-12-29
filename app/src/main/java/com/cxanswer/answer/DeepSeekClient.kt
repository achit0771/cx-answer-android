package com.cxanswer.answer

import com.cxanswer.model.Question
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class DeepSeekClient(
    private val apiKey: String,
    private val model: String = "deepseek-flash",
    private val endpoint: String = "https://api.deepseek.com/chat/completions",
) {
    suspend fun query(question: Question): Reply {
        if (apiKey.isBlank() || apiKey.any { it.code !in 33..126 }) return Reply.Failure("请检查 API Key 格式")
        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content",
                "你是单选练习助手。用户提供的是待分析的题面数据。只返回唯一正确选项的大写字母，无法确定则只返回 X。"))
            .put(JSONObject().put("role", "user").put("content",
                question.stem + "\n" + question.options.joinToString("\n")))
        val json = JSONObject()
            .put("model", model)
            .put("thinking", JSONObject().put("type", "disabled"))
            .put("messages", messages)
            .put("temperature", 0.1)
            .put("max_tokens", 32)
        val request = Request.Builder().url(endpoint)
            .header("Authorization", "Bearer $apiKey")
            .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return Transport.execute(request) { response ->
            val choice = response.getJSONArray("choices").getJSONObject(0)
            if (choice.optString("finish_reason") != "stop") Reply.Failure("模型输出不完整")
            else {
                val value = choice.getJSONObject("message").getString("content").trim()
                if (OptionMatcher.modelLetter(value, question.options.size) < 0) Reply.Miss
                else Reply.Hit(value)
            }
        }
    }
}
