package com.cxanswer.answer

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 单选题的答案映射回归测试，直接调用项目方法，无需设备、网络或凭据。
 * 约定：索引从 0 开始，-1 表示无法唯一确定。多选返回值不应被折算成某个单选项。
 * 基线 f5c0722。修复前有预期失败，验收时应全部通过。
 */
class QuestionBankMappingTest {
    private val cities = listOf("A.北京", "B.南京", "C.天津", "D.广州")

    private fun expect(answer: String, expected: Int, options: List<String> = cities) {
        val actual = QuestionBankClient.mapAnswerToOption(answer, options)
        assertEquals("answer=$answer, options=$options", expected, actual)
    }

    @Test fun exactOptionText() = expect("南京", 1)
    @Test fun labelledOptionText() = expect("B. 南京", 1)
    @Test fun singleLetterA() = expect("A", 0)
    @Test fun singleLetterB() = expect("B", 1)
    @Test fun lowercaseLetter() = expect("b", 1)
    @Test fun rejectMultipleLetters() = expect("AB", -1)
    @Test fun rejectDelimitedLetters() = expect("A、B", -1)
    @Test fun rejectSharedSubstring() = expect("京", -1)
    @Test fun rejectUnknownAnswer() = expect("杭州", -1)
    @Test fun preserveEnglishInitial() = expect("Cat", 1, listOf("A.Bat", "B.Cat"))
    @Test fun preferExactTextToSubstring() = expect("铝", 1, listOf("A.氧化铝", "B.铝"))
    @Test fun rejectAmbiguousPartialNumber() = expect("4", -1, listOf("A.14", "B.24"))
}
