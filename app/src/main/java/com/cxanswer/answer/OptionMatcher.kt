package com.cxanswer.answer

import java.text.Normalizer

/** Labels are structural. Never remove a leading letter from a word such as Cat. */
object OptionMatcher {
    private val prefix = Regex("""^(?:\(\s*([A-Ha-h])\s*\)|([A-Ha-h])\s*[.、:)\]])\s*(.*)$""")
    private val multiple = Regex("""(?i)^[A-H](?:[\s,、;#|/和与+&]*[A-H])+$""")
    private val blank = Regex("""[\s\u3000]+""")
    private fun fold(s: String) = Normalizer.normalize(s.trim(), Normalizer.Form.NFKC)
    private fun clean(s: String) = fold(s).trimEnd('。', '.', ',', ';').replace(blank, " ")

    fun split(s: String): Pair<Char, String>? {
        val match = prefix.matchEntire(fold(s)) ?: return null
        val label = (match.groupValues[1] + match.groupValues[2]).single().uppercaseChar()
        return label to match.groupValues[3].trim()
    }

    fun match(answer: String, options: List<String>): Int {
        if (options.size !in 2..8) return -1
        val elems = options.map(::split)
        if (elems.any { it != null } && elems.withIndex().any { (i, v) -> v?.first != 'A' + i }) return -1
        val texts = options.indices.map { clean(elems[it]?.second ?: options[it]) }
        if (texts.any { it.isBlank() } || texts.distinct().size != texts.size) return -1
        val raw = fold(answer)
        if (raw.isEmpty()) return -1
        if (raw.length == 1 && raw[0].uppercaseChar() in 'A'..'H') {
            val index = raw[0].uppercaseChar() - 'A'
            if (index !in options.indices || texts.any { it.equals(raw, ignoreCase = true) }) return -1
            return index
        }
        if (multiple.matches(raw)) return -1
        val labelled = split(raw)
        val target = clean(labelled?.second ?: raw)
        if (target.isBlank()) return -1
        val index = texts.indices.singleOrNull { texts[it] == target } ?: return -1
        if (labelled != null && labelled.first != 'A' + index) return -1
        return index
    }

    fun modelLetter(content: String, size: Int): Int {
        val c = content.trim().singleOrNull()?.uppercaseChar() ?: return -1
        return (c - 'A').takeIf { size in 2..8 && it in 0 until size } ?: -1
    }
}
