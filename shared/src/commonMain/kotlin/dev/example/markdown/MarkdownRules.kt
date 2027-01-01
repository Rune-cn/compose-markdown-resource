package dev.example.markdown

import com.hrm.markdown.parser.ast.Autolink
import com.hrm.markdown.parser.ast.ContainerNode
import com.hrm.markdown.parser.ast.Document
import com.hrm.markdown.parser.ast.Highlight
import com.hrm.markdown.parser.ast.HtmlBlock
import com.hrm.markdown.parser.ast.Image
import com.hrm.markdown.parser.ast.InlineHtml
import com.hrm.markdown.parser.ast.InsertedText
import com.hrm.markdown.parser.ast.Link
import com.hrm.markdown.parser.ast.ListItem
import com.hrm.markdown.parser.ast.Node
import com.hrm.markdown.parser.ast.Paragraph
import com.hrm.markdown.parser.ast.Strikethrough
import com.hrm.markdown.parser.ast.Subscript
import com.hrm.markdown.parser.ast.Superscript
import com.hrm.markdown.parser.ast.Table
import com.hrm.markdown.parser.ast.Text
import com.hrm.markdown.parser.ast.TocPlaceholder
import com.hrm.markdown.parser.ast.WikiLink
import com.hrm.markdown.parser.block.postprocessors.HeadingIdProcessor
import com.hrm.markdown.parser.block.postprocessors.PostProcessor
import com.hrm.markdown.parser.inline.InlineParser

/** 将方言差异应用到 Compose 和规范测试共用的语法树上，发布后保持只读。 */
internal class MarkdownRules(
    private val source: String,
    private val dialect: MarkdownDialect,
    gfmExtensions: Boolean,
) : PostProcessor {
    private val lines by lazy { source.lines() }
    private val extended = dialect == MarkdownDialect.Extended
    private val github = dialect != MarkdownDialect.CommonMark && gfmExtensions
    private var hasToc = false
    private var hasReferences = false
    override val priority = 50

    override fun process(document: Document) {
        hasReferences = document.linkDefinitions.isNotEmpty()
        val inline = InlineParser(
            document,
            enableExtendedInline = extended,
            enableGfmAutolinks = false,
            enableStrikethrough = github,
        )
        visit(document, inline, github)
        // 目录需要标题节点自带 ID。普通锚点在 headingTargets 中按需生成。
        if (hasToc) HeadingIdProcessor().process(document)
    }

    private fun visit(parent: ContainerNode, inline: InlineParser, linkify: Boolean) {
        // 表格修正可能吸收其后的普通段落或新增表格前的段落。
        for (index in parent.children.indices.reversed()) {
            when (val node = parent.children[index]) {
                is Table -> normalizeTable(parent, index, node, lines, inline)
                is WikiLink -> resolveBrackets(parent, index, node, inline)
                is TocPlaceholder -> if (extended) {
                    hasToc = true
                } else {
                    val raw = lines.subList(node.lineRange.startLine, node.lineRange.endLine).joinToString("\n")
                    parent.replaceChild(node, Paragraph().apply {
                        lineRange = node.lineRange
                        rawContent = raw
                        inline.parseInlines(raw, this)
                    })
                }
                is ListItem -> if (!github && node.taskListItem) {
                    val prefix = taskMarker.find(lines[node.lineRange.startLine])?.value ?: "[ ]"
                    val first = node.children.firstOrNull() as? Paragraph
                    if (first == null) {
                        node.insertChild(0, Paragraph().apply { appendChild(Text(prefix)) })
                    } else {
                        first.insertChild(0, Text("$prefix "))
                    }
                    node.taskListItem = false
                    node.checked = false
                }
                is Highlight -> if (node.children.isEmpty()) parent.replaceChild(node, Text("===="))
                is InsertedText -> if (node.children.isEmpty()) parent.replaceChild(node, Text("++++"))
                is Superscript -> if (node.children.isEmpty()) parent.replaceChild(node, Text("^^"))
                is Subscript -> {
                    val before = parent.children.getOrNull(index - 1) as? Text
                    if (node.children.isEmpty()) {
                        parent.replaceChild(node, Text("~~"))
                    } else if (before?.literal?.lastOrNull()?.isLetterOrDigit() != true) {
                        // H~2~O 和 x~i~ 是下标，独立的 ~word~ 遵循 GFM 删除线语法。
                        val content = node.children.toList()
                        node.clearChildren()
                        parent.replaceChild(node, Strikethrough().apply { content.forEach(::appendChild) })
                    }
                }
                else -> Unit
            }
        }
        for (index in parent.children.indices.reversed()) {
            when (val node = parent.children[index]) {
                is ContainerNode -> visit(node, inline, linkify && node !is Link && node !is Image)
                is Autolink -> {
                    // Compose 默认直接显示 destination。单独保存原始标签和真正的邮件目标。
                    val target = if (node.isEmail) "mailto:${node.destination}" else node.destination
                    parent.replaceChild(node, Link(target).apply { appendChild(Text(node.literal)) })
                }
                is InlineHtml -> {
                    if (dialect == MarkdownDialect.GFM && invalidComment(node.literal)) {
                        parent.replaceChild(node, Text(node.literal))
                    } else if (github) node.literal = filterTags(node.literal)
                }
                is HtmlBlock -> if (github) node.literal = filterTags(node.literal)
                is Text -> {
                    val parts = if (linkify) autolinkText(node.literal) else null
                    if (parts != null) parent.replaceChildren(index, index + 1, parts)
                }
                else -> Unit
            }
        }
        if (github && !extended) singleStrike(parent)
    }

    // 双层方括号中已有可解析的 Markdown 引用时，让引用优先。
    // 额外的左括号和引用定义形状的文本不作为 Wiki 目标。
    private fun resolveBrackets(parent: ContainerNode, index: Int, node: WikiLink, inline: InlineParser) {
        if (node.label != null) return
        val next = parent.children.getOrNull(index + 1) as? Text
        val target = node.target
        if ('[' in target || ']' in target || (index == 0 && next?.literal?.startsWith(':') == true)) {
            parent.replaceChild(node, Text("[[$target]]"))
        } else if (hasReferences) {
            val fragment = Paragraph()
            inline.parseInlines("[$target]", fragment)
            val link = fragment.children.singleOrNull() as? Link ?: return
            fragment.clearChildren()
            parent.replaceChildren(index, index + 1, listOf(Text("["), link, Text("]")))
        }
    }
}

private val taskMarker = Regex("""\[[xX ]\]""")
private val disallowed = Regex(
    """<(?=/?(?:title|textarea|style|xmp|iframe|noembed|noframes|script|plaintext)(?:\s|/?>))""",
    RegexOption.IGNORE_CASE,
)

private fun filterTags(raw: String): String = disallowed.replace(raw, "&lt;")

// GFM 0.29 的行内注释规则与 CommonMark 0.31.2 不同。
private fun invalidComment(raw: String): Boolean {
    if (!raw.startsWith("<!--")) return false
    if (!raw.endsWith("-->") || raw.length < 7) return true
    val body = raw.substring(4, raw.length - 3)
    return body.startsWith('>') || body.startsWith("->") || body.endsWith('-') || "--" in body
}

private val singleTilde = Regex("""(?<!~)~(?!~)""")

/** GFM 中一对单波浪线也是删除线。保留中间已解析的强调、代码等行内节点。 */
private fun singleStrike(parent: ContainerNode) {
    if (parent.children.none { it is Text && '~' in it.literal }) return
    val result = mutableListOf<Node>()
    var opener = -1
    var changed = false
    for (child in parent.children) {
        if (child !is Text || '~' !in child.literal) {
            result += child
            continue
        }
        val text = child.literal
        var start = 0
        for (marker in singleTilde.findAll(text)) {
            val position = marker.range.first
            if (position > start) result += Text(text.substring(start, position))
            if (opener >= 0 && result.size > opener + 1 && text.getOrNull(position - 1)?.isWhitespace() != true) {
                val deleted = Strikethrough()
                for (i in opener + 1 until result.size) deleted.appendChild(result[i])
                result.subList(opener, result.size).clear()
                result += deleted
                changed = true
                opener = -1
            } else {
                if (text.getOrNull(position + 1)?.isWhitespace() != true) opener = result.size
                result += Text("~")
            }
            start = position + 1
        }
        if (start < text.length) result += Text(text.substring(start))
    }
    if (changed) {
        parent.replaceChildren(0, parent.children.size, result)
        // replaceChildren 会先断开原有子节点。恢复移入删除线中的嵌套元素的父引用。
        for (strike in result.filterIsInstance<Strikethrough>()) {
            strike.children.forEach { it.parent = strike }
        }
    }
}
