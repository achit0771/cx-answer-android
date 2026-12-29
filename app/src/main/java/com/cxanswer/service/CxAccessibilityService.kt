package com.cxanswer.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent
import com.cxanswer.answer.AnswerEngine
import com.cxanswer.answer.DeepSeekClient
import com.cxanswer.answer.QuestionBankClient
import com.cxanswer.click.GestureClicker
import com.cxanswer.db.AppDatabase
import com.cxanswer.model.AnswerResult
import com.cxanswer.model.Preview
import com.cxanswer.model.Question
import com.cxanswer.ui.AppSettings
import com.cxanswer.ui.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class CxAccessibilityService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val dao by lazy { AppDatabase.get(this).answerDao() }
    private val overlay by lazy { PracticeOverlay(this, { runner.scan(retry = true) }, AppSettings::pause) }
    private var monitor: Job? = null
    private var scheduled: Job? = null
    private val runner: PracticeRunner by lazy {
        PracticeRunner(
            scope, { AppSettings.session.value }, ::current, ::lookup,
            publish = { page, result ->
                AppSettings.preview.value = Preview(page.question, result)
                if (AppSettings.session.value.overlay) {
                    val suffix = if (result.optionIndex >= 0 && result.detail.isNotBlank()) " · " + result.detail else ""
                    overlay.show(result.display() + suffix)
                }
            },
            click = { page, index ->
                val fresh = extract()
                if (fresh == null || fresh.window != page.window || fresh.question != page.question) false
                else fresh.options.getOrNull(index)?.let { node ->
                    runCatching { GestureClicker.clickNode(node, page.window) }.getOrDefault(false)
                } ?: false
            },
            clear = { overlay.hide() },
        )
    }

    private fun activeRoot() = runCatching {
        if (!getSystemService(PowerManager::class.java).isInteractive ||
            getSystemService(KeyguardManager::class.java).isKeyguardLocked) null
        else rootInActiveWindow?.takeIf { it.packageName?.toString() == QuestionExtractor.TARGET }
    }.getOrNull()

    private fun extract() = runCatching { QuestionExtractor.extract(activeRoot()) }.getOrNull()
    private fun current() = extract()?.let { Page(it.window, it.question) }

    private suspend fun lookup(q: Question, s: Session): AnswerResult {
        val bank = s.bank.takeIf { it.isNotBlank() }?.let { QuestionBankClient(it) }
        val ai = s.apiKey.takeIf { it.isNotBlank() }?.let { DeepSeekClient(it, s.model) }
        return AnswerEngine(
            local = { dao.find(it.fingerprint())?.verifiedIndex(it) },
            bank = if (bank == null) null else bank::query,
            llm = if (ai == null) null else ai::query,
        ).answer(q)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        AppSettings.connected.value = true
        monitor?.cancel()
        monitor = scope.launch {
            launch {
                AppSettings.session.collect { state ->
                    scheduled?.cancel()
                    runner.invalidate()
                    if (state.enabled) runner.scan()
                }
            }
            // The XML event filter only delivers events from the target package.
            // Drop the overlay on app switches even if no departure event arrives.
            while (isActive) {
                delay(500)
                val window = runner.activeWindow ?: continue
                if (activeRoot()?.windowId != window) runner.invalidate()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!AppSettings.connected.value || !AppSettings.session.value.enabled) return
        if (event?.packageName?.toString() != QuestionExtractor.TARGET) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            runner.activeWindow != event.windowId) runner.invalidate()
        if (scheduled?.isActive == true) return
        scheduled = scope.launch {
            delay(120)
            runner.scan()
        }
    }

    override fun onInterrupt() {
        scheduled?.cancel()
        runner.invalidate()
        AppSettings.pause()
    }

    override fun onDestroy() {
        AppSettings.connected.value = false
        scope.cancel()
        runner.invalidate()
        AppSettings.pause()
        super.onDestroy()
    }
}
