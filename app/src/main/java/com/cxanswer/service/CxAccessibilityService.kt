package com.cxanswer.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout
import android.widget.TextView
import com.cxanswer.answer.AnswerEngine
import com.cxanswer.answer.DeepSeekClient
import com.cxanswer.answer.QuestionBankClient
import com.cxanswer.click.GestureClicker
import com.cxanswer.db.AppDatabase
import com.cxanswer.model.AnswerSource
import com.cxanswer.model.Question
import com.cxanswer.ui.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 无障碍服务：监听窗口变化，提取题目 -> 答题 -> 模拟点击。
 * 悬浮窗由本服务直接用 TYPE_ACCESSIBILITY_OVERLAY 管理（该窗口类型仅无障碍服务可用）。
 */
class CxAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var lastFingerprint: String? = null
    private var lastOptionNodes: List<android.view.accessibility.AccessibilityNodeInfo> = emptyList()

    // 题库 token 内存缓存（避免每次答题都拉取下发 URL）
    private var cachedBankToken: String? = null

    // 悬浮窗
    private var windowManager: WindowManager? = null
    private var overlayView: LinearLayout? = null
    private var overlayText: TextView? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        GestureClicker.attach(this)
        showOverlay()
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
            val engine = AnswerEngine(
                dao,
                bank = {
                    val token = resolveBankToken(this@CxAccessibilityService)
                    if (token.isBlank()) null else QuestionBankClient(token)
                },
                llm = {
                    val key = AppSettings.getApiKey(this@CxAccessibilityService)
                    if (key.isBlank()) null else DeepSeekClient(key)
                }
            )
            val result = engine.answer(q)
            val label = optionLabel(result.optionIndex)
            updateOverlay("答案: " + label + " (" + sourceLabel(result.source) + ")")

            // 自动作答开关（默认开，需在设置里关闭）
            if (result.optionIndex >= 0 && AppSettings.getAutoAnswer(this@CxAccessibilityService)) {
                delay(600) // 拟人化延迟
                val node = lastOptionNodes.getOrNull(result.optionIndex)
                GestureClicker.clickNode(node)
            }
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        hideOverlay()
        super.onDestroy()
    }

    /** 解析题库 token：手动填 > 服务端下发 > 预置默认 */
    private suspend fun resolveBankToken(context: Context): String {
        // 1. 手动填优先
        val manual = AppSettings.getTkToken(context)
        if (manual.isNotBlank()) return manual
        // 2. 服务端下发（可更新）
        cachedBankToken?.let { if (it.isNotBlank()) return it }
        val url = AppSettings.getTkTokenUrl(context).ifBlank { QuestionBankClient.DEFAULT_TOKEN_URL }
        val t = QuestionBankClient.fetchToken(url)
        if (t.isNotBlank()) {
            cachedBankToken = t
            return t
        }
        // 3. 预置默认 token 兜底
        return QuestionBankClient.DEFAULT_TOKEN
    }

    private fun sourceLabel(source: AnswerSource): String = when (source) {
        AnswerSource.CACHE -> "缓存"
        AnswerSource.BANK -> "题库"
        AnswerSource.LLM -> "AI"
        AnswerSource.NONE -> "无"
    }

    // ---- 悬浮窗 ----

    private fun showOverlay() {
        if (!AppSettings.getShowOverlay(this)) return
        if (overlayView != null) return
        try {
            windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
            )
            params.gravity = Gravity.TOP or Gravity.START
            params.x = 40
            params.y = 200

            val container = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.argb(200, 30, 30, 30))
                setPadding(24, 16, 24, 16)
            }
            val text = TextView(this).apply {
                text = "识屏刷题运行中"
                setTextColor(Color.WHITE)
                textSize = 14f
            }
            container.addView(text)
            overlayText = text
            overlayView = container
            windowManager?.addView(container, params)
        } catch (e: Exception) {
            overlayView = null
            overlayText = null
        }
    }

    private fun hideOverlay() {
        overlayView?.let { v ->
            try { windowManager?.removeView(v) } catch (e: Exception) {}
        }
        overlayView = null
        overlayText = null
    }

    private fun updateOverlay(text: String) {
        if (overlayView == null && AppSettings.getShowOverlay(this)) {
            showOverlay()
        }
        overlayText?.text = text
    }

    private fun optionLabel(index: Int): String {
        if (index < 0) return "不确定"
        return if (index < 8) ('A'.code + index).toChar().toString() else "?"
    }
}
