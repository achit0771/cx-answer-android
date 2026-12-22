package com.cxanswer.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.util.Log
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

class CxAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "CxAnswer"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var lastFingerprint: String? = null
    private var lastOptionNodes: List<android.view.accessibility.AccessibilityNodeInfo> = emptyList()

    private var cachedBankToken: String? = null

    private var windowManager: WindowManager? = null
    private var overlayView: LinearLayout? = null
    private var overlayText: TextView? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.i(TAG, "无障碍服务已连接")
        GestureClicker.attach(this)
        showOverlay()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val et = event.eventType
        if (et != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            et != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) return

        Log.d(TAG, "收到事件 type=" + et + " pkg=" + event.packageName + " cls=" + event.className)

        val root = rootInActiveWindow
        if (root == null) {
            Log.w(TAG, "rootInActiveWindow 为 null")
            debug("调试：root=null")
            return
        }

        val extracted = QuestionExtractor.extract(root)
        if (extracted == null) {
            val diag = QuestionExtractor.diagnose(root)
            Log.w(TAG, "提取失败 -> " + diag)
            debug("调试：" + diag)
            return
        }

        val q: Question = extracted.question
        val fp = q.fingerprint()
        if (fp == lastFingerprint) return
        lastFingerprint = fp
        lastOptionNodes = extracted.optionNodes
        Log.i(TAG, "提取成功 题干=" + q.stem.take(60) + " 选项=" + q.options.joinToString("|"))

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
            Log.i(TAG, "答题结果 答案=" + label + " 来源=" + result.source + " 详情=" + result.detail)
            if (result.optionIndex < 0 && result.detail.isNotEmpty()) {
                updateOverlay("不确定(" + sourceLabel(result.source) + ") " + result.detail)
            } else {
                updateOverlay("答案: " + label + " (" + sourceLabel(result.source) + ")")
            }

            if (result.optionIndex >= 0 && AppSettings.getAutoAnswer(this@CxAccessibilityService)) {
                delay(600)
                val node = lastOptionNodes.getOrNull(result.optionIndex)
                GestureClicker.clickNode(node)
            }
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        Log.i(TAG, "无障碍服务销毁")
        hideOverlay()
        super.onDestroy()
    }

    private suspend fun resolveBankToken(context: Context): String {
        val manual = AppSettings.getTkToken(context)
        if (manual.isNotBlank()) return manual
        cachedBankToken?.let { if (it.isNotBlank()) return it }
        val url = AppSettings.getTkTokenUrl(context).ifBlank { QuestionBankClient.DEFAULT_TOKEN_URL }
        val t = QuestionBankClient.fetchToken(url)
        if (t.isNotBlank()) {
            cachedBankToken = t
            return t
        }
        return QuestionBankClient.DEFAULT_TOKEN
    }

    private fun sourceLabel(source: AnswerSource): String = when (source) {
        AnswerSource.CACHE -> "缓存"
        AnswerSource.BANK -> "题库"
        AnswerSource.LLM -> "AI"
        AnswerSource.NONE -> "无"
    }

    private fun debug(msg: String) {
        updateOverlay(msg)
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
                text = "等待学习通答题页..."
                setTextColor(Color.WHITE)
                textSize = 13f
            }
            container.addView(text)
            overlayText = text
            overlayView = container
            windowManager?.addView(container, params)
        } catch (e: Exception) {
            Log.e(TAG, "悬浮窗添加失败", e)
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
