package com.cxanswer.service

import com.cxanswer.model.AnswerResult
import com.cxanswer.model.AnswerSource
import com.cxanswer.model.Question
import com.cxanswer.ui.Session
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class Page(val window: Int, val question: Question)

/** Confined to the service main thread. Never keep a live view node across a suspension. */
class PracticeRunner(
    private val scope: CoroutineScope,
    private val settings: () -> Session,
    private val current: () -> Page?,
    private val lookup: suspend (Question, Session) -> AnswerResult,
    private val publish: (Page, AnswerResult) -> Unit,
    private val click: (Page, Int) -> Boolean,
    private val clear: () -> Unit,
) {
    private var job: Job? = null
    private var page: Page? = null
    private var generation = 0L
    private var clicked: Page? = null
    val activeWindow get() = page?.window

    fun invalidate() {
        generation++
        job?.cancel()
        job = null
        page = null
        clear()
    }

    fun scan(retry: Boolean = false) {
        val session = settings()
        val next = if (session.enabled) current() else null
        if (next == null) {
            invalidate()
            return
        }
        if (!retry && page == next) return
        invalidate()
        if (clicked != next) clicked = null
        page = next
        val ticket = generation
        fun live(): Boolean {
            if (ticket != generation) return false
            if (settings() !== session || current() != next) {
                invalidate()
                return false
            }
            return true
        }
        job = scope.launch {
            // Wait for the first layout to settle before sending any question off the device.
            delay(240)
            if (!live()) return@launch
            val result = try {
                lookup(next.question, session)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                AnswerResult(detail = "查询失败，可点重试")
            }
            if (!live()) return@launch
            publish(next, result)
            if (!session.auto || result.source != AnswerSource.USER ||
                result.optionIndex !in next.question.options.indices || clicked == next) return@launch
            delay(600)
            if (!live() || !settings().auto) return@launch
            clicked = next
            if (!click(next, result.optionIndex)) {
                publish(next, result.copy(detail = "请手动选择"))
            }
        }
    }
}
