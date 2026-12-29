package com.cxanswer.click

import android.view.accessibility.AccessibilityNodeInfo
import com.cxanswer.service.QuestionExtractor

/** Only click a visible, enabled option. No coordinate fallback or retained service. */
object GestureClicker {
    fun clickNode(node: AccessibilityNodeInfo, window: Int): Boolean {
        var current = node
        repeat(4) {
            if (current.windowId != window || current.packageName?.toString() != QuestionExtractor.TARGET ||
                !current.isVisibleToUser || !current.isEnabled) return false
            if (current.isChecked || current.isSelected) return true
            if (current.isClickable) return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            current = current.parent ?: return false
        }
        return false
    }
}
