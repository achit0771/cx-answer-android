package com.cxanswer.decrypt

/**
 * 字体解密占位接口。
 * 学习通题目文字使用自定义字体映射（常用字置换），无障碍读到的 text 可能是乱码。
 * 第一版：不实现解密，乱码题标记为需要解密，不阻塞主流程。
 * 后续：接字体映射表（参考 PC 端 DaRin1403 / tzg-nz 的映射逻辑）。
 */
object FontDecryptor {
    /** 判断文本是否疑似乱码（出现大量生僻/置换字） */
    fun looksGarbled(text: String): Boolean {
        if (text.isBlank()) return false
        // 占位启发式：含私有区字符(U+E000~U+F8FF)视为乱码
        return text.any { it.code in 0xE000..0xF8FF }
    }

    /** 占位解密：第一版原样返回，后续替换为真实映射 */
    fun decrypt(text: String): String = text

    /** 对整道题做解密占位处理，返回是否命中乱码 */
    fun decryptQuestion(stem: String, options: List<String>): Pair<String, List<String>> {
        return stem to options // 第一版直接透传
    }
}
