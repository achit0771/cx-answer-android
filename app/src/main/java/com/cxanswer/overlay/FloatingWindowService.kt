package com.cxanswer.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/**
 * 悬浮窗服务：显示答题状态/答案，常驻前台。
 * 第一版：一个可拖动消失的简单 TextView。
 */
class FloatingWindowService : Service() {

    companion object {
        const val ACTION_UPDATE = "com.cxanswer.overlay.UPDATE"
        const val EXTRA_TEXT = "text"
        @Volatile
        var instance: FloatingWindowService? = null
            private set
        var lastText = ""

        fun update(context: Context, text: String) {
            lastText = text
            val i = Intent(context, FloatingWindowService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_TEXT, text)
            }
            context.startService(i)
        }
    }

    private var windowManager: WindowManager? = null
    private var textView: TextView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        startForeground(1, buildNotification())
        addOverlay()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val text = intent?.getStringExtra(EXTRA_TEXT) ?: lastText
        textView?.text = text
        return START_STICKY
    }

    private fun addOverlay() {
        if (Build.VERSION.SDK_INT < 23) return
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
        textView = TextView(this).apply {
            text = "识屏刷题运行中"
            setTextColor(Color.WHITE)
            textSize = 14f
        }
        container.addView(textView)
        container.setOnClickListener { stopSelf() }
        windowManager?.addView(container, params)
    }

    private fun buildNotification(): Notification {
        val channelId = "cx_overlay"
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(channelId, "悬浮窗", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
        }
        return Notification.Builder(this, channelId)
            .setContentTitle("识屏刷题")
            .setContentText("无障碍取题服务运行中")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        textView?.let { view -> windowManager?.removeView(view.parent as View) }
        instance = null
    }
}
