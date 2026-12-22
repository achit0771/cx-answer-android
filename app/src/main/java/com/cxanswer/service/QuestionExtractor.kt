package com.cxanswer.service

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import com.cxanswer.decrypt.FontDecryptor
import com.cxanswer.model.Question

/**
 * 从无障碍语义树中提取题目与选项。
 * 通用启发式：收集文本节点，过滤学习通 UI 噪声，识别选项与题干。
 */
object QuestionExtractor {

    data class Extracted(
        val question: Question,
        val optionNodes: List<AccessibilityNodeInfo>,
    )

    // 选项开头：A. / A、 / A: / A： / (A) / （A） / A) / A）
    private val optionRegex = Regex("^[\\s（(]*[A-Ha-h]\\s*[.、．:：)）]?\\s*")

    // 学习通答题页固定 UI 噪声（精确匹配）
    private val noiseTexts = setOf(
        "上一题", "下一题", "答题卡", "下拉可以刷新", "下拉刷新",
        "交卷", "提交", "提交试卷", "返回", "收藏", "分享",
        "重新答题", "再做一次", "查看解析", "查看答案", "确定", "取消",
        "加载中", "加载更多", "暂无数据", "重新加载", "答题进度"
    )

    // 章节标题：第X章...测试/测验/作业/考试
    private val chapterRegex = Regex("^第[一二三四五六七八九十百零\\d]+章.*(测试|测验|作业|考试|练习)")

    // 题型标签
    private val typeLabels = setOf("单选题", "多选题", "判断题", "填空题", "简答题", "论述题", "案例分析题")

    fun extract(root: AccessibilityNodeInfo?): Extracted? {
        if (root == null) return null
        val nodes = collectTextNodes(root)
        if (nodes.isEmpty()) return null

        nodes.sortWith(compareBy({ boundsOf(it).top }, { boundsOf(it).left }))

        val optionNodes = ArrayList<AccessibilityNodeInfo>()
        val stemCandidates = ArrayList<String>()

        for (n in nodes) {
            val raw = n.text?.toString()?.trim() ?: ""
            if (raw.isEmpty()) continue
            val text = FontDecryptor.decrypt(raw)
            if (isOptionStart(text)) {
                optionNodes.add(n)
            } else if (isNoise(text)) {
                // 过滤 UI 噪声
            } else if (text.length > 1) {
                stemCandidates.add(text)
            }
        }

        if (optionNodes.size < 2) return null
        val stem = pickStem(stemCandidates)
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
        if (t.length == 1 && (t[0] in 'A'..'H' || t[0] in 'a'..'h')) return true
        return false
    }

    /** 判断是否为 UI 噪声文本 */
    private fun isNoise(text: String): Boolean {
        val t = text.trim()
        if (t.isEmpty()) return true
        if (t in noiseTexts) return true
        if (t in typeLabels) return true
        if (chapterRegex.containsMatchIn(t)) return true
        return false
    }

    /** 从候选中挑题干：优先含题目特征（问号/句号/括号）的片段 */
    private fun pickStem(candidates: List<String>): String {
        if (candidates.isEmpty()) return ""
        val featured = candidates.filter { c ->
            c.contains("？") || c.contains("?") || c.contains("。") ||
                    c.contains("（") || c.contains("(")
        }
        val pool = if (featured.isNotEmpty()) featured else candidates
        return pool.joinToString(" ")
    }

    /** 诊断：返回节点数、选项数、过滤后题干候选（用于排查） */
    fun diagnose(root: AccessibilityNodeInfo?): String {
        if (root == null) return "root=null"
        val nodes = collectTextNodes(root)
        var optCount = 0
        var noiseCount = 0
        val stems = ArrayList<String>()
        for (n in nodes) {
            val t = n.text?.toString()?.trim() ?: ""
            if (t.isEmpty()) continue
            if (isOptionStart(t)) optCount++
            else if (isNoise(t)) noiseCount++
            else if (t.length > 1 && stems.size < 4) stems.add(t.take(24))
        }
        return "节点=" + nodes.size + " 选项=" + optCount + " 噪声=" + noiseCount + " | 题干=" + stems.joinToString(" || ")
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
