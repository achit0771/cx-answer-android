package com.cxanswer.service

import com.cxanswer.answer.OptionMatcher
import com.cxanswer.model.Question

/** Detached text snapshot. No service or AccessibilityNodeInfo is retained. */
data class TextNode(val text: String, val x: Int, val top: Int, val right: Int, val bottom: Int, val id: Int)
data class Parsed(val question: Question, val nodeIds: List<Int>)

object QuestionParser {
    private val noise = setOf(
        "上一题", "下一题", "答题卡", "下拉可以刷新", "下拉刷新", "交卷", "提交", "提交试卷",
        "返回", "收藏", "分享", "重新答题", "再做一次", "查看解析", "查看答案", "确定", "取消",
        "加载中", "加载更多", "暂无数据", "重新加载", "答题进度", "单选题", "单项选择题",
    )
    private val chapter = Regex("""^第[一二三四五六七八九十百零\d]+章.*(测试|测验|作业|考试|练习)$""")
    private val unsupported = Regex("""多选题|多项选择题|判断题|填空题|简答题|论述题|案例分析题|交卷|提交试卷|考试剩余|考试倒计时|正在考试|期[中末]考试|监考中""")
    private val progress = Regex("""^\d+\s*/\s*\d+$""")
    private val letter = Regex("""^[A-Ha-h]$""")

    fun parse(input: List<TextNode>): Parsed? {
        if (input.isEmpty() || input.size > 400) return null
        val rows = input.map { it.copy(text = it.text.trim()) }
            .filter { it.text.isNotEmpty() }
            .sortedWith(compareBy({ it.top }, { it.x }))
        if (rows.any { n -> unsupported.containsMatchIn(n.text) ||
                n.text.any { it in '\uE000'..'\uF8FF' || it == '\uFFFD' } }) return null
        val nodes = rows.filterNot { it.text in noise || chapter.matches(it.text) }
        val stem = mutableListOf<String>()
        val choices = mutableListOf<String>()
        val targets = mutableListOf<Int>()
        val used = mutableSetOf<Int>()
        fun parts(s: String) = OptionMatcher.split(s) ?: if (letter.matches(s)) s[0].uppercaseChar() to "" else null
        // A text baseline can sit a few pixels above the letter in the same row.
        // Pair detached labels first so the text cannot also enter the stem.
        val peers = mutableMapOf<Int, TextNode>()
        for (label in nodes) {
            if (parts(label.text)?.second != "") continue
            val peer = nodes.asSequence().filter {
                it.id != label.id && it.x >= label.right &&
                    it.top < label.bottom && it.bottom > label.top
            }.minByOrNull { it.x } ?: return null
            if (parts(peer.text) != null || !used.add(peer.id)) return null
            peers[label.id] = peer
        }
        var labelX = 0
        for (node in nodes) {
            if (node.id in used) continue
            val s = node.text
            val pair = parts(s)
            if (pair == null) {
                if (choices.isEmpty()) {
                    if (!progress.matches(s)) stem.add(s)
                } else if (node.x > labelX) {
                    choices[choices.lastIndex] += " " + s
                } else if (!progress.matches(s)) return null
                continue
            }
            if (pair.first != 'A' + choices.size) return null
            labelX = node.x
            val peer = peers[node.id]
            val content = peer?.text ?: pair.second
            targets.add(peer?.id ?: node.id)
            choices.add(pair.first + ". " + content)
        }
        val title = stem.joinToString(" ").trim()
        if (title.length !in 2..2000 || choices.size !in 2..8 || choices.any { it.length > 512 }) return null
        if (choices.map { it.drop(3).trim() }.distinct().size != choices.size) return null
        return Parsed(Question(title, choices), targets)
    }
}
