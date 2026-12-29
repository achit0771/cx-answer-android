package com.cxanswer.answer

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

sealed interface Reply {
    data class Hit(val answer: String) : Reply
    data object Miss : Reply
    data class Failure(val message: String) : Reply
}

object Transport {
    private val client = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(22, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun error(code: Int) = Reply.Failure(when (code) {
        401, 403 -> "凭据无效或没有权限"
        402 -> "账户余额不足"
        429 -> "请求过于频繁，请稍后重试"
        in 500..599 -> "服务暂时不可用"
        else -> "请求失败（HTTP $code）"
    })

    // Never log a full URL, authorization header or service response.
    suspend fun execute(request: Request, decode: (JSONObject) -> Reply): Reply =
        suspendCancellableCoroutine { cont ->
            val call = client.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    val msg = if (e is SocketTimeoutException || e is java.io.InterruptedIOException)
                        "请求超时" else "网络连接失败"
                    cont.resume(Reply.Failure(msg))
                }

                override fun onResponse(call: Call, response: Response) {
                    val result = try {
                        response.use {
                            if (!it.isSuccessful) error(it.code)
                            else {
                                val source = it.body?.source()
                                if (source == null || source.request(256L * 1024)) {
                                    Reply.Failure("响应内容异常")
                                } else decode(JSONObject(source.readUtf8()))
                            }
                        }
                    } catch (_: IOException) {
                        Reply.Failure("读取响应失败")
                    } catch (_: Exception) {
                        Reply.Failure("响应格式异常")
                    }
                    cont.resume(result)
                }
            })
        }
}
