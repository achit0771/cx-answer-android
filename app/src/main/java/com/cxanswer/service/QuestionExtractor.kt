package com.cxanswer.service

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import com.cxanswer.decrypt.FontDecryptor
import com.cxanswer.model.Question

/**
 * 从无障碍语义树中提取题目与选项。
 * 通用启发式：收集所有非空文本节点，按屏幕位置排序，
 * 以 A./A、/(A) 等开头或单字母 A-H 的作选项，其余较长文本作题干。
 */
object QuestionExtractor {

    data class Extracted(
        val question: Question,
        val optionNodes: List<AccessibilityNodeInfo>,
    )

    // 选项开头：A. / A、 / A: / A： / (A) / （A） / A) / A） / A 后跟空格
    private val optionRegex = Regex("^[\\s（(]*[A-Ha-h]\\s*[.、．:：)）]?\\s*")

    fun extract(root: AccessibilityNodeInfo?): Extracted? {
        if (root == null) return null
        val nodes = collectTextNodes(root)
        if (nodes.isEmpty()) return null

        nodes.sortWith(compareBy({ boundsOf(it).top }, { boundsOf(it).left }))

        val optionNodes = ArrayList<AccessibilityNodeInfo>()
        val stemParts = ArrayList<String>()

        for (n in nodes) {
            val raw = n.text?.toString()?.trim() ?: ""
            if (raw.isEmpty()) continue
            val text = FontDecryptor.decrypt(raw)
            if (isOptionStart(text)) {
                optionNodes.add(n)
            } else if (text.length > 1) {
                stemParts.add(text)
            }
        }

        if (optionNodes.size < 2) return null
        val stem = stemParts.joinToString(" ")
        if (stem.isBlank()) return null

        val options = optionNodes.map { n ->
            FontDecryptor.decrypt(n.text?.toString()?.trim() ?: "")
        }
        return Extracted(Question(stem, options), optionNodes)
    }

    /** 判断文本是否为选项开头 */
    private fun isOptionStart(text: String): Boolean {
        val t = text.trim()
        if (t.isEmpty()) return false
        if (optionRegex.containsMatchIn(t)) return true
        // 单字母 A-H（字母与选项内容分开渲染的情况）
        if (t.length == 1 && (t[0] in 'A'..'H' || t[0] in 'a'..'h')) return true
        return false
    }

    /** 诊断：返回当前窗口的节点数、选项数、文本样本（用于排查识别失败） */
    fun diagnose(root: AccessibilityNodeInfo?): String {
        if (root == null) return "root=null"
        val nodes = collectTextNodes(root)
        var optCount = 0
        val samples = ArrayList<String>()
        for (n in nodes) {
            val t = n.text?.toString()?.trim() ?: ""
            if (t.isEmpty()) continue
            if (isOptionStart(t)) optCount++
            if (samples.size < 6) samples.add(t.take(24))
        }
        return "节点=" + nodes.size + " 选项=" + optCount + " | " + samples.joinToString(" || ")
    }

    private fun collectTextNodes(node: AccessibilityNodeInfo?): MutableList<AccessibilityNodeInfo> {
        val out = ArrayList<AccessibilityNodeInfo>()
        collectInto(node, out)
        return out
    }

    private fun collectInto(node: AccessibilityNodeInfo?, out: MutableList<AccessibilityNodeInfo>) {
        if (node == null) return
        val t = node.text?.toString()?.trim()
        if (!t.isNullOrEmpty()) out.add(node)
        for (i in 0 until node.childCount) {
            collectInto(node.getChild(i), out)
        }
    }

    private fun boundsOf(n: AccessibilityNodeInfo): Rect {
        val r = Rect()
        n.getBoundsInScreen(r)
        return r
    }
}
