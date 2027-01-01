package dev.example.markdown

import com.hrm.markdown.parser.ast.Link
import com.hrm.markdown.parser.ast.Node
import com.hrm.markdown.parser.ast.Text
import com.hrm.markdown.parser.core.CharacterUtils

// 匹配普通文本里的候选项。只从本地部分的起点匹配，避免对长单词逐字符回溯。
private val candidate = Regex(
    """(?<![^\s*_~(])(?:https?://|www\.)[^\s<]+|""" +
        """(?<![A-Za-z0-9.+_-])(?:(?:mailto|xmpp):)?[A-Za-z0-9.+_-]+@[A-Za-z0-9._-]+""",
    RegexOption.IGNORE_CASE,
)
private val xmppResource = Regex("""/[a-zA-Z0-9@._-]+""")

/** GFM 6.9 只处理普通文字。链接标签、代码和原始 HTML 不再自动嵌套链接。 */
internal fun autolinkText(text: String): List<Node>? {
    if ('@' !in text && !text.contains("www.", true) && "://" !in text) return null
    var cursor = 0
    val output = mutableListOf<Node>()
    for (match in candidate.findAll(text)) {
        val start = match.range.first
        if (start < cursor) continue
        val raw = match.value
        val website = raw.startsWith("www.", true) || raw.startsWith("http://", true) ||
            raw.startsWith("https://", true)
        val label: String
        val destination: String
        if (website) {
            label = trimUrl(raw)
            val host = label.substringAfter("://").takeWhile { it.isLetterOrDigit() || it in ".-_" }
            val parts = host.split('.')
            if (parts.size < 2 || parts.any { it.isEmpty() } || parts.takeLast(2).any { '_' in it }) continue
            destination = if (label.startsWith("www.", true)) "http://$label" else label
        } else {
            val email = raw.trimEnd('.')
            val domain = email.substringAfter('@')
            if ('.' !in domain || domain.startsWith('.') || ".." in domain || domain.last() in "-_") continue
            val resource = if (raw.startsWith("xmpp:", true)) {
                xmppResource.matchAt(text, start + email.length)?.value.orEmpty()
            } else ""
            label = email + resource
            destination = if (':' in email) label else "mailto:$label"
        }
        if (start > cursor) output += Text(text.substring(cursor, start))
        output += Link(destination = CharacterUtils.percentEncodeUrl(destination)).apply { appendChild(Text(label)) }
        cursor = start + label.length
    }
    if (cursor == 0) return null
    if (cursor < text.length) output += Text(text.substring(cursor))
    return output
}

private fun trimUrl(raw: String): String {
    var extra = raw.count { it == ')' } - raw.count { it == '(' }
    var end = raw.length
    while (end > 0) {
        val ch = raw[end - 1]
        when {
            ch == ';' -> {
                var begin = end - 1
                while (begin > 0 && raw[begin - 1].isLetterOrDigit()) begin--
                if (begin in 1 until end - 1 && raw[begin - 1] == '&') return raw.take(begin - 1)
                end--
            }
            ch == ')' && extra > 0 -> {
                extra--
                end--
            }
            ch in "?!.,:*_~" -> end--
            else -> break
        }
    }
    return raw.take(end)
}
