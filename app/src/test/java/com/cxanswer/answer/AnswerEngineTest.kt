package com.cxanswer.answer

import com.cxanswer.model.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class AnswerEngineTest {
    private val q = Question("选择水果", listOf("A. 苹果", "B. 石头"))

    @Test fun localConfirmationWinsWithoutNetworking() = runTest {
        val engine = AnswerEngine({ 0 }, { error("external call") }, { error("external call") })
        assertEquals(AnswerResult(0, AnswerSource.USER), engine.answer(q))
    }

    @Test fun offlineAndOutOfBoundsNeverProduceAnAnswer() = runTest {
        assertEquals(-1, AnswerEngine({ null }).answer(q).optionIndex)
        assertEquals(-1, AnswerEngine({ 6 }).answer(q).optionIndex)
    }

    @Test fun bankSuggestionStaysUnverified() = runTest {
        val engine = AnswerEngine({ null }, { Reply.Hit("苹果") }, { error("unneeded model") })
        repeat(2) { assertEquals(AnswerResult(0, AnswerSource.BANK), engine.answer(q)) }
    }

    @Test fun onlyExplicitMissCanUseModel() = runTest {
        var requests = 0
        val model: suspend (Question) -> Reply = { requests++; Reply.Hit("B") }
        val failed = AnswerEngine({ null }, { Reply.Failure("拒绝") }, model)
        assertTrue(failed.answer(q).detail.contains("拒绝"))
        assertEquals(-1, AnswerEngine({ null }, { Reply.Hit("AB") }, model).answer(q).optionIndex)
        assertEquals(0, requests)
        assertEquals(AnswerResult(1, AnswerSource.LLM), AnswerEngine({ null }, { Reply.Miss }, model).answer(q))
        assertEquals(1, requests)
    }

    @Test fun rejectTruncatedOrExtraneousModelContent() = runTest {
        listOf("X", "A and B", "ABC", "H", "", "A. 苹果").forEach { value ->
            assertEquals(-1, AnswerEngine({ null }, llm = { Reply.Hit(value) }).answer(q).optionIndex)
        }
    }

    @Test fun rejectContradictoryLabels() {
        assertEquals(-1, OptionMatcher.match("B. 苹果", q.options))
        assertEquals(-1, OptionMatcher.match("H", q.options))
        assertEquals(-1, OptionMatcher.match("B", listOf("A. 水", "C. 火")))
    }
}
