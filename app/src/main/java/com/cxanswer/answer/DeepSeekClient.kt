package com.cxanswer.answer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * DeepSeek 官方 API 客户端（纯文本模型，不支持图片）。
 * 题面文本 -> /chat/completions -> 答案。
 */
class DeepSeekClient(private val apiKey: String) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    /** 让模型从选项中选择一个答案，返回选中的选项下标（0 起）；-1 表示无法确定。 */
    suspend fun chooseOption(stem: String, options: List<String>): Int = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext -1
        val labels = charArrayOf('A', 'B', 'C', 'D', 'E', 'F', 'G', 'H')
        val optText = options.mapIndexed { i, o ->
            labels.getOrElse(i) { '?' }.toString() + ". " + o
        }.joinToString("\n")

        val prompt = buildString {
            append("你是答题助手。请从下列选项中选择唯一正确答案。\n")
            append("只回复一个字母（如 A 或 B），不要解释。若无法确定，回复 X。\n\n")
            append("题目：").append(stem).append("\n\n")
            append("选项：\n").append(optText)
        }

        val body = JSONObject()
            .put("model", "deepseek-chat")
            .put("messages", JSONArray().put(
                JSONObject().put("role", "user").put("content", prompt)
            ))
            .put("temperature", 0.1)
            .put("max_tokens", 16)
            .toString()

        val request = Request.Builder()
            .url("https://api.deepseek.com/chat/completions")
            .header("Authorization", "Bearer " + apiKey)
            .post(body.toRequestBody(jsonMedia))
            .build()

        try {
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext -1
                val text = resp.body?.string() ?: return@withContext -1
                val content = JSONObject(text)
                    .optJSONArray("choices")?.optJSONObject(0)
                    ?.optJSONObject("message")?.optString("content") ?: return@withContext -1
                val letter = content.trim().firstOrNull()?.uppercaseChar()
                return@withContext labels.indexOfFirst { it == letter }
            }
        } catch (e: Exception) {
            return@withContext -1
        }
    }
}
