package com.cxanswer.click

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityNodeInfo

/**
 * 点击执行器：优先 performAction(ACTION_CLICK)，节点不可点时向上遍历找可点击祖先，
 * 再兜底 dispatchGesture 按坐标模拟触摸。
 */
object GestureClicker {

    /** 点击选项节点，返回是否成功触发点击动作 */
    fun clickNode(node: AccessibilityNodeInfo?): Boolean {
        if (node == null) return false
        var cur: AccessibilityNodeInfo? = node
        var guard = 0
        while (cur != null && guard < 10) {
            if (cur.isClickable) {
                return cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            cur = cur.parent
            guard++
        }
        // 无可点击祖先，退回坐标手势
        return clickByBounds(node)
    }

    /** 按节点屏幕坐标 dispatchGesture 模拟点击 */
    fun clickByBounds(node: AccessibilityNodeInfo?): Boolean {
        if (node == null) return false
        val bounds = android.graphics.Rect()
        node.getBoundsInScreen(bounds)
        return clickAt((bounds.centerX()).toFloat(), (bounds.centerY()).toFloat())
    }

    /** 按绝对坐标模拟点击（需要服务实例） */
    private var serviceRef: AccessibilityService? = null

    fun attach(service: AccessibilityService) {
        serviceRef = service
    }

    fun clickAt(x: Float, y: Float): Boolean {
        val service = serviceRef ?: return false
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 60))
            .build()
        return service.dispatchGesture(gesture, null, null)
    }
}
