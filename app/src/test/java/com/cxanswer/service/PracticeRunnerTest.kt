package com.cxanswer.service

import com.cxanswer.model.*
import com.cxanswer.ui.Session
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PracticeRunnerTest {
    private val first = Page(11, Question("第一题", listOf("A. 甲", "B. 乙")))
    private val second = Page(11, first.question.copy(stem = "第二题"))
    private var visible: Page? = first
    private var state = Session(enabled = true, auto = true)
    private val requests = mutableListOf<Question>()
    private val shown = mutableListOf<Page>()
    private val clicks = mutableListOf<Pair<Page, Int>>()

    private fun TestScope.runner(
        source: AnswerSource = AnswerSource.USER,
        latency: Long = 0,
    ) = PracticeRunner(this, { state }, { visible }, { question, _ ->
        requests.add(question)
        if (latency > 0) withContext(NonCancellable) { delay(latency) }
        AnswerResult(if (question == first.question) 0 else 1, source)
    }, { page, _ -> shown.add(page) }, { page, index -> clicks.add(page to index); true }, {})

    @Test fun switchBeforeLayoutSettles() = runTest {
        val r = runner()
        r.scan()
        advanceTimeBy(120)
        visible = second
        r.scan()
        advanceUntilIdle()
        assertEquals(listOf(second.question), requests)
        assertEquals(listOf(second to 1), clicks)
    }

    @Test fun switchAfterAnswerBeforeClick() = runTest {
        val r = runner()
        r.scan()
        advanceTimeBy(350)
        visible = second
        r.scan()
        advanceUntilIdle()
        assertEquals(listOf(second to 1), clicks)
    }

    @Test fun lateNonCooperativeResponseDiscarded() = runTest {
        val r = runner(latency = 500)
        r.scan()
        advanceTimeBy(300)
        visible = second
        r.scan()
        advanceUntilIdle()
        assertEquals(listOf(second), shown)
        assertEquals(listOf(second to 1), clicks)
    }

    @Test fun screenDisappearsWithoutEvent() = runTest {
        runner().scan()
        advanceTimeBy(400)
        visible = null
        advanceUntilIdle()
        assertTrue(clicks.isEmpty())
    }

    @Test fun windowChangesWithSameText() = runTest {
        runner().scan()
        advanceTimeBy(400)
        visible = first.copy(window = 99)
        advanceUntilIdle()
        assertTrue(clicks.isEmpty())
    }

    @Test fun stopBeforeClick() = runTest {
        val r = runner()
        r.scan()
        advanceTimeBy(400)
        r.invalidate()
        advanceUntilIdle()
        assertTrue(clicks.isEmpty())
    }

    @Test fun disableAutoDuringDelay() = runTest {
        runner().scan()
        advanceTimeBy(400)
        state = state.changed(auto = false)
        advanceUntilIdle()
        assertTrue(clicks.isEmpty())
    }

    @Test fun repeatedEventsAndRetryClickOnlyOnce() = runTest {
        val r = runner()
        repeat(12) { r.scan() }
        advanceUntilIdle()
        assertEquals(1, requests.size)
        r.scan(retry = true)
        advanceUntilIdle()
        assertEquals(2, requests.size)
        assertEquals(listOf(first to 0), clicks)
    }

    @Test fun externalSuggestionsNeverClicked() = runTest {
        listOf(AnswerSource.BANK, AnswerSource.LLM).forEach {
            runner(it).scan()
            advanceUntilIdle()
        }
        assertEquals(2, shown.size)
        assertTrue(clicks.isEmpty())
    }

    @Test fun pauseCancelsInFlightResults() = runTest {
        runner(latency = 500).scan()
        advanceTimeBy(300)
        state = Session()
        advanceUntilIdle()
        assertTrue(shown.isEmpty() && clicks.isEmpty())
    }
}
