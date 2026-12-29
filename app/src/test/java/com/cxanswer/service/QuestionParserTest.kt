package com.cxanswer.service

import org.junit.Assert.*
import org.junit.Test

class QuestionParserTest {
    private fun parse(vararg lines: String): Parsed? {
        var id = 0
        return QuestionParser.parse(lines.flatMapIndexed { row, line ->
            line.split('|').mapIndexedNotNull { col, text ->
                val y = row * 30 - col * 2
                if (text.isEmpty()) null else TextNode(text, col * 60, y, col * 60 + 48, y + 20, id++)
            }
        })
    }

    @Test fun offsetLabelsWithAndWithoutPunctuation() {
        val p = requireNotNull(parse("单选题", "哪种是水果？", "A|苹果", "B.|石头"))
        assertEquals("哪种是水果？", p.question.stem)
        assertEquals(listOf("A. 苹果", "B. 石头"), p.question.options)
        assertEquals(listOf(3, 5), p.nodeIds)
    }

    @Test fun preservePremiseAndDropNavigation() {
        val p = requireNotNull(parse("3/8", "已知 x = 2", "x 加 1 等于几？", "A.2", "B.3", "下一题"))
        assertEquals("已知 x = 2 x 加 1 等于几？", p.question.stem)
    }

    @Test fun fullWidthLabelsAndWrappedContent() {
        val p = requireNotNull(parse("选择城市", "（A）|内蒙古", "|呼和浩特", "B．上海"))
        assertEquals(listOf("A. 内蒙古 呼和浩特", "B. 上海"), p.question.options)
    }

    @Test fun preserveFractionOption() {
        val p = requireNotNull(parse("选择分数", "A.|1/3", "B.|2/3"))
        assertEquals(listOf("A. 1/3", "B. 2/3"), p.question.options)
    }

    @Test fun rejectUnsupportedOrGarbledPages() {
        listOf("多选题", "判断题", "正在考试", "填空题", "文字\uE120", "交卷").forEach {
            assertNull(parse(it, "选择水果", "A.苹果", "B.石头"))
        }
    }

    @Test fun rejectIncompleteOrAmbiguous() {
        assertNull(parse("选择水果", "A.", "B.苹果"))
        assertNull(parse("选择水果", "B.香蕉", "C.苹果"))
        assertNull(parse("选择水果", "A.苹果", "B.苹果"))
        assertNull(parse("选择水果", "A.苹果", "B.石头", "第二题", "A.橙子", "B.梨"))
        assertNull(parse("选择水果", "A.苹果", "C.橙子"))
    }
}
