package com.cxanswer.service

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import com.cxanswer.decrypt.FontDecryptor
import com.cxanswer.model.Question

/**
 * 从无障碍语义树中提取题目与选项。
 * 学习通选项常为「字母节点 + 内容节点」分开渲染，这里按位置把它们合并成完整选项。
 */
object QuestionExtractor {

    data class Extracted(
        val question: Question,
        val optionNodes: List<AccessibilityNodeInfo>,
    )

    // 完整选项：字母 + 序号，如 A. / A、 / A) / (A)
    private val fullOptionRegex = Regex("^[\\s（(]*[A-Ha-h]\\s*[.、．:：)）]+")

    private val noiseTexts = setOf(
        "上一题", "下一题", "答题卡", "下拉可以刷新", "下拉刷新",
        "交卷", "提交", "提交试卷", "返回", "收藏", "分享",
        "重新答题", "再做一次", "查看解析", "查看答案", "确定", "取消",
        "加载中", "加载更多", "暂无数据", "重新加载", "答题进度"
    )

    private val chapterRegex = Regex("^第[一二三四五六七八九十百零\\d]+章.*(测试|测验|作业|考试|练习)")

    private val typeLabels = setOf("单选题", "多选题", "判断题", "填空题", "简答题", "论述题", "案例分析题")

    fun extract(root: AccessibilityNodeInfo?): Extracted? {
        if (root == null) return null
        val nodes = collectTextNodes(root)
        if (nodes.isEmpty()) return null
        nodes.sortWith(compareBy({ boundsOf(it).top }, { boundsOf(it).left }))

        val optionNodes = ArrayList<AccessibilityNodeInfo>()
        val options = ArrayList<String>()
        val stemCandidates = ArrayList<String>()
        val used = HashSet<AccessibilityNodeInfo>()

        for (n in nodes) {
            if (used.contains(n)) continue
            val raw = n.text?.toString()?.trim() ?: ""
            if (raw.isEmpty()) continue
            val text = FontDecryptor.decrypt(raw)

            if (isFullOption(text)) {
                // 完整选项，如 "A.战斗力"
                options.add(text)
                optionNodes.add(n)
            } else if (isSingleLetter(text)) {
                // 字母节点：找右侧同行内容节点合并
                val content = findSameRowRight(n, nodes, used)
                if (content != null) {
                    used.add(content)
                    val contentText = FontDecryptor.decrypt(content.text?.toString()?.trim() ?: "")
                    options.add(text + "." + contentText)
                    optionNodes.add(n)
                } else {
                    options.add(text)
                    optionNodes.add(n)
                }
            } else if (!isNoise(text) && text.length > 1) {
                stemCandidates.add(text)
            }
        }

        if (options.size < 2) return null
        val stem = pickStem(stemCandidates)
        if (stem.isBlank()) return null

        return Extracted(Question(stem, options), optionNodes)
    }

    private fun isFullOption(text: String): Boolean {
        val t = text.trim()
        if (t.isEmpty()) return false
        return fullOptionRegex.containsMatchIn(t)
    }

    private fun isSingleLetter(text: String): Boolean {
        val t = text.trim()
        return t.length == 1 && (t[0] in 'A'..'H' || t[0] in 'a'..'h')
    }

    private fun isNoise(text: String): Boolean {
        val t = text.trim()
        if (t.isEmpty()) return true
        if (t in noiseTexts) return true
        if (t in typeLabels) return true
        if (chapterRegex.containsMatchIn(t)) return true
        return false
    }

    /** 找字母节点右侧、垂直重叠的最近文本节点（作为选项内容） */
    private fun findSameRowRight(
        letter: AccessibilityNodeInfo,
        all: List<AccessibilityNodeInfo>,
        used: Set<AccessibilityNodeInfo>,
    ): AccessibilityNodeInfo? {
        val lb = boundsOf(letter)
        var best: AccessibilityNodeInfo? = null
        var bestDist = Int.MAX_VALUE
        for (n in all) {
            if (n === letter || used.contains(n)) continue
            val t = n.text?.toString()?.trim() ?: ""
            if (t.isEmpty()) continue
            val b = boundsOf(n)
            // 垂直重叠
            if (b.top >= lb.bottom || b.bottom <= lb.top) continue
            // 在字母右侧
            if (b.left < lb.right) continue
            val dist = b.left - lb.right
            if (dist < bestDist) {
                best = n
                bestDist = dist
            }
        }
        return best
    }

    private fun pickStem(candidates: List<String>): String {
        if (candidates.isEmpty()) return ""
        val featured = candidates.filter { c ->
            c.contains("？") || c.contains("?") || c.contains("。") ||
                    c.contains("（") || c.contains("(")
        }
        val pool = if (featured.isNotEmpty()) featured else candidates
        return pool.joinToString(" ")
    }

    fun diagnose(root: AccessibilityNodeInfo?): String {
        if (root == null) return "root=null"
        val ex = extract(root)
        if (ex != null) {
            return "选项=" + ex.question.options.joinToString("|").take(80) + " 题干=" + ex.question.stem.take(40)
        }
        val nodes = collectTextNodes(root)
        var letters = 0
        var fulls = 0
        for (n in nodes) {
            val t = n.text?.toString()?.trim() ?: ""
            if (isSingleLetter(t)) letters++
            else if (isFullOption(t)) fulls++
        }
        return "节点=" + nodes.size + " 单字母=" + letters + " 完整选项=" + fulls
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
