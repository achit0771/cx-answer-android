package com.cxanswer.answer

import com.cxanswer.model.Question
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class NetworkTest {
    private val server = MockWebServer()
    private val q = Question("哪个是 A+B & C？", listOf("A. 1", "B. 2"))
    private fun bank() = QuestionBankClient("example", server.url("/query").toString())
    private fun model() = DeepSeekClient("example", endpoint = server.url("/chat").toString())

    @After fun close() = server.shutdown()

    @Test fun bankEscapesTitleAndOptions() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"code":1,"data":{"answer":"B"}}"""))
        assertEquals(Reply.Hit("B"), bank().query(q))
        val url = requireNotNull(server.takeRequest().requestUrl)
        assertEquals(q.stem, url.queryParameter("title"))
        assertEquals(q.options.joinToString("\n"), url.queryParameter("options"))
    }

    @Test fun rejectRedirectAndDoNotRepeatCredentials() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", server.url("/other")))
        server.enqueue(MockResponse().setResponseCode(404))
        assertTrue(bank().query(q) is Reply.Failure)
        assertEquals(1, server.requestCount)
    }

    @Test fun classifyHttpFailuresWithoutEchoingResponse() = runBlocking {
        mapOf(401 to "凭据", 402 to "余额", 429 to "频繁", 503 to "暂时").forEach { (code, expected) ->
            server.enqueue(MockResponse().setResponseCode(code).setBody("PRIVATE_RESPONSE"))
            val error = bank().query(q) as Reply.Failure
            assertTrue(expected, error.message.contains(expected))
            assertFalse(error.message.contains("PRIVATE_RESPONSE"))
        }
    }

    @Test fun invalidJsonAndEmptyAnswerAreDistinct() = runBlocking {
        server.enqueue(MockResponse().setBody("not json"))
        server.enqueue(MockResponse().setBody("""{"code":1,"data":{"answer":null}}"""))
        assertTrue(bank().query(q) is Reply.Failure)
        assertEquals(Reply.Miss, bank().query(q))
    }

    @Test fun modelPostsShortNonThinkingRequestAndRejectsTruncation() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"choices":[{"finish_reason":"stop","message":{"content":"B"}}]}"""))
        server.enqueue(MockResponse().setBody("""{"choices":[{"finish_reason":"length","message":{"content":"A"}}]}"""))
        assertEquals(Reply.Hit("B"), model().query(q))
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        val body = JSONObject(request.body.readUtf8())
        assertEquals("deepseek-flash", body.getString("model"))
        assertEquals("disabled", body.getJSONObject("thinking").getString("type"))
        assertTrue(model().query(q) is Reply.Failure)
    }
}
