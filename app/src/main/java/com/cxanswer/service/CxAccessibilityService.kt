package com.cxanswer.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.cxanswer.answer.AnswerEngine
import com.cxanswer.answer.DeepSeekClient
import com.cxanswer.click.GestureClicker
import com.cxanswer.db.AppDatabase
import com.cxanswer.model.Question
import com.cxanswer.overlay.FloatingWindowService
import com.cxanswer.ui.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 无障碍服务：监听窗口变化，提取题目 -> 答题 -> 模拟点击。
 * 第一版 MVP：不自动点击，答案经悬浮窗显示，人工确认后可选自动点击。
 */
class CxAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var lastFingerprint: String? = null
    private var lastAnswerIndex = -1
    private var lastOptionNodes: List<android.view.accessibility.AccessibilityNodeInfo> = emptyList()

    override fun onServiceConnected() {
        super.onServiceConnected()
        GestureClicker.attach(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) return

        val root = rootInActiveWindow ?: return
        val extracted = QuestionExtractor.extract(root) ?: return
        val q: Question = extracted.question
        val fp = q.fingerprint()
        if (fp == lastFingerprint) return
        lastFingerprint = fp
        lastOptionNodes = extracted.optionNodes

        scope.launch {
            val dao = AppDatabase.get(this@CxAccessibilityService).answerDao()
            val engine = AnswerEngine(dao) {
                val key = AppSettings.getApiKey(this@CxAccessibilityService)
                if (key.isBlank()) null else DeepSeekClient(key)
            }
            val result = engine.answer(q)
            val label = optionLabel(result.optionIndex)
            FloatingWindowService.update(this@CxAccessibilityService, "答案: $label (${result.source})")

            // 自动作答开关（默认关，需在设置里开启）
            if (result.optionIndex >= 0 && AppSettings.getAutoAnswer(this@CxAccessibilityService)) {
                delay(600) // 拟人化延迟
                val node = lastOptionNodes.getOrNull(result.optionIndex)
                GestureClicker.clickNode(node)
            }
        }
    }

    private fun optionLabel(index: Int): String {
        if (index < 0) return "不确定"
        return if (index < 8) ('A'.code + index).toChar().toString() else "?"
    }

    override fun onInterrupt() {}
}
