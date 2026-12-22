package com.cxanswer.answer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * 言溪题库客户端：GET https://tk.enncy.cn/query?token=&title=&options=&type=
 * 命中返回答案文本；未命中/失败返回 null。
 * token 支持「服务端下发」：从配置 URL 拉取（默认 GitHub Gist），也可手动填写。
 */
class QuestionBankClient(private val token: String) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /** 查询题库，返回答案文本；未命中/失败返回 null */
    suspend fun query(stem: String, options: List<String>): String? = withContext(Dispatchers.IO) {
        val url = "https://tk.enncy.cn/query?" + buildQuery(token, stem, options)
        val request = Request.Builder().url(url).build()
        try {
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string() ?: return@withContext null
                val json = JSONObject(body)
                // 命中判定：code == 1 且 message == "请求成功"
                if (json.optInt("code") != 1) return@withContext null
                if (json.optString("message") != "请求成功") return@withContext null
                val answer = json.optJSONObject("data")?.optString("answer") ?: return@withContext null
                val clean = answer.trim()
                if (clean.isEmpty()) return@withContext null
                clean
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun buildQuery(token: String, stem: String, options: List<String>): String {
        val sb = StringBuilder()
        sb.append("token=").append(enc(token))
        sb.append("&title=").append(enc(stem))
        if (options.isNotEmpty()) {
            sb.append("&options=").append(enc(options.joinToString("\n")))
        }
        return sb.toString()
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    companion object {
        /** 预置默认 token（兜底；token 失效可改 Gist 下发覆盖，无需重打包） */
        const val DEFAULT_TOKEN = "b55c3d55ccad4a7dbc7899a8e67ed20c"

        /** 默认 token 下发 URL（GitHub Gist，可更新 token） */
        const val DEFAULT_TOKEN_URL =
            "https://gist.githubusercontent.com/achit0771/b9f6b10ea3d438a612bdfb104d0ce346/raw/tk-token.json"

        /** 从下发 URL 拉取 token（JSON {"token":"..."} 或纯文本） */
        suspend fun fetchToken(url: String): String = withContext(Dispatchers.IO) {
            try {
                val client = OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(10, TimeUnit.SECONDS)
                    .build()
                val request = Request.Builder().url(url).build()
                client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext ""
                    val body = resp.body?.string() ?: return@withContext ""
                    parseToken(body)
                }
            } catch (e: Exception) {
                ""
            }
        }

        private fun parseToken(body: String): String {
            val t = body.trim()
            if (t.isEmpty()) return ""
            return try {
                JSONObject(t).optString("token", "").trim()
            } catch (e: Exception) {
                t
            }
        }

        /** 答案文本 -> 选项下标；无法确定返回 -1 */
        fun mapAnswerToOption(answer: String, options: List<String>): Int {
            val a = answer.trim().trim('\n').trim()
            if (a.isEmpty() || options.isEmpty()) return -1

            // 去序号前缀 A. / A、 / (A)
            val stripped = a.replace(Regex("^\\s*[A-Ha-h]\\s*[.、．:：)）]\\s*"), "").trim()

            // 1. 精确相等
            options.forEachIndexed { i, opt ->
                val o = opt.trim()
                if (o == stripped || o == a) return i
            }
            // 2. 选项包含答案
            options.forEachIndexed { i, opt ->
                val o = opt.trim()
                if (o.isNotEmpty() && stripped.isNotEmpty() && o.contains(stripped)) return i
            }
            // 3. 答案包含选项（取最长匹配，避免「北京」与「北京故宫」误选短项）
            var best = -1
            var bestLen = -1
            options.forEachIndexed { i, opt ->
                val o = opt.trim()
                if (o.isNotEmpty() && stripped.isNotEmpty() && stripped.contains(o) && o.length > bestLen) {
                    best = i
                    bestLen = o.length
                }
            }
            if (best >= 0) return best
            // 4. 单字母 A-H
            val single = stripped.uppercase()
            if (single.length == 1 && single[0] in 'A'..'H') {
                return single[0] - 'A'
            }
            return -1
        }
    }
}
