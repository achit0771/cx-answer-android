package com.cxanswer.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/** Drag the answer label. Buttons remain separate touch targets. */
class PracticeOverlay(private val context: Context, private val retry: () -> Unit, private val pause: () -> Unit) {
    private val windows = context.getSystemService(WindowManager::class.java)
    private fun dp(v: Int) = (v * context.resources.displayMetrics.density).toInt()
    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START; x = dp(14); y = dp(92) }
    private var panel: LinearLayout? = null
    private var title: TextView? = null

    private fun label(value: String, color: String) = TextView(context).apply {
        text = value
        textSize = 14f
        setTextColor(Color.parseColor(color))
        gravity = Gravity.CENTER_VERTICAL
        minHeight = dp(48)
        setPadding(dp(10), dp(5), dp(10), dp(5))
    }

    @SuppressLint("ClickableViewAccessibility")
    fun show(text: String) {
        if (panel != null) { title?.text = text; return }
        val view = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(17).toFloat()
                setColor(Color.parseColor("#F2112A32"))
            }
        }
        val head = label(text, "#FFFFFF").apply { maxWidth = dp(190) }
        var dx = 0f
        var dy = 0f
        head.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { dx = e.rawX - params.x; dy = e.rawY - params.y }
                MotionEvent.ACTION_MOVE -> {
                    val bounds = context.resources.displayMetrics
                    params.x = (e.rawX - dx).toInt().coerceIn(0, (bounds.widthPixels - view.width).coerceAtLeast(0))
                    params.y = (e.rawY - dy).toInt().coerceIn(0, (bounds.heightPixels - view.height).coerceAtLeast(0))
                    runCatching { windows.updateViewLayout(view, params) }
                }
            }
            true
        }
        view.addView(head)
        view.addView(label("重试", "#78EAD1").apply { setOnClickListener { retry() } })
        view.addView(label("暂停", "#FFCE9C").apply { setOnClickListener { pause() } })
        runCatching { windows.addView(view, params) }.onSuccess { panel = view; title = head }
    }

    fun hide() {
        panel?.let { runCatching { windows.removeViewImmediate(it) } }
        panel = null
        title = null
    }
}
