package com.cxanswer.service

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import com.cxanswer.model.Question

object QuestionExtractor {
    const val TARGET = "com.chaoxing.mobile"
    data class Extracted(val question: Question, val window: Int, val options: List<AccessibilityNodeInfo>)

    fun extract(root: AccessibilityNodeInfo?): Extracted? {
        if (root?.packageName?.toString() != TARGET) return null
        val nodes = mutableListOf<AccessibilityNodeInfo>()
        val texts = mutableListOf<TextNode>()
        val stack = ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
        val rect = Rect()
        var count = 0
        while (stack.isNotEmpty()) {
            if (++count > 800) return null
            val n = stack.removeLast()
            if (n.isPassword || n.isEditable || n.packageName?.toString()?.let { it != TARGET } == true) continue
            val text = n.text?.toString()?.trim()
            if (n.isVisibleToUser && !text.isNullOrBlank()) {
                n.getBoundsInScreen(rect)
                if (!rect.isEmpty) {
                    texts.add(TextNode(text, rect.left, rect.top, rect.right, rect.bottom, nodes.size))
                    nodes.add(n)
                }
            }
            if (n.childCount + count + stack.size > 800) return null
            for (i in n.childCount - 1 downTo 0) n.getChild(i)?.let(stack::addLast)
        }
        val parsed = QuestionParser.parse(texts) ?: return null
        return Extracted(parsed.question, root.windowId, parsed.nodeIds.map(nodes::get))
    }
}
