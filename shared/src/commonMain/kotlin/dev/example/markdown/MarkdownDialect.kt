package dev.example.markdown

import com.hrm.markdown.parser.MarkdownParser
import com.hrm.markdown.parser.ast.AbbreviationDefinition
import com.hrm.markdown.parser.ast.BlankLine
import com.hrm.markdown.parser.ast.ContainerNode
import com.hrm.markdown.parser.ast.Document
import com.hrm.markdown.parser.ast.FrontMatter
import com.hrm.markdown.parser.ast.Heading
import com.hrm.markdown.parser.ast.HtmlBlock
import com.hrm.markdown.parser.ast.LinkReferenceDefinition
import com.hrm.markdown.parser.ast.Node
import com.hrm.markdown.parser.ast.SetextHeading
import com.hrm.markdown.parser.block.postprocessors.FigureProcessor
import com.hrm.markdown.parser.block.postprocessors.HeadingIdProcessor
import com.hrm.markdown.parser.block.postprocessors.HtmlFilterProcessor
import com.hrm.markdown.parser.block.postprocessors.PostProcessor
import com.hrm.markdown.parser.block.starters.FrontMatterStarter
import com.hrm.markdown.parser.flavour.CommonMarkFlavour
import com.hrm.markdown.parser.flavour.ExtendedFlavour
import com.hrm.markdown.parser.flavour.GFMFlavour

enum class MarkdownDialect { CommonMark, GFM, Extended }

internal fun parseDocument(
    source: String,
    dialect: MarkdownDialect = MarkdownDialect.Extended,
    gfmExtensions: Boolean = true,
    presentation: PostProcessor? = null,
): Document {
    val flavour = when (dialect) {
        MarkdownDialect.CommonMark -> CommonMarkFlavour
        MarkdownDialect.GFM -> if (gfmExtensions) {
            GFMFlavour.copy(enableEmphasisCoalescing = false, enableGfmAutolinks = false)
        } else CommonMarkFlavour
        MarkdownDialect.Extended -> ExtendedFlavour.copy(
            enableGfmAutolinks = false,
            blockStarters = if (hasMetadata(source)) ExtendedFlavour.blockStarters
                else ExtendedFlavour.blockStarters.filterNot { it is FrontMatterStarter },
            postProcessors = ExtendedFlavour.postProcessors.filterNot {
                it is FigureProcessor || it is HtmlFilterProcessor || it is HeadingIdProcessor
            },
        )
    }
    val rules = flavour.with(MarkdownRules(source, dialect, gfmExtensions))
    return MarkdownParser(if (presentation == null) rules else rules.with(presentation)).parse(source)
}

// 两个分隔线或一个未闭合的分隔符也可能是普通 Markdown。
// 只隐藏有键值且已闭合的文档头。这里不读取或执行其中的任何配置。
private fun hasMetadata(source: String): Boolean {
    if (!source.startsWith("---") && !source.startsWith("+++")) return false
    val lines = source.lineSequence().iterator()
    val marker = lines.next().trimEnd()
    val separator = when (marker) {
        "---" -> ':'
        "+++" -> '='
        else -> return false
    }
    var found = false
    for (line in lines) {
        val value = line.trim()
        if (value == marker) return found
        if (found || value.isBlank() || value.startsWith('#')) continue
        if (separator == '=' && value.startsWith('[') && value.endsWith(']')) continue
        val index = value.indexOf(separator)
        if (index <= 0) return false
        if (separator == ':' && value.getOrNull(index + 1)?.isWhitespace() == false) return false
        found = true
    }
    return false
}

private val detailsOpener = Regex(
    """<details(?:\s+open)?\s*>(?:\s*<summary>[\s\S]*?</summary>)?\s*""",
    RegexOption.IGNORE_CASE,
)

/** 与顶层可见块对齐。成对 details 内的 Markdown 共用一个块，未闭合的保持原布局。 */
internal fun headingTargets(document: Document): Map<String, Int> = buildMap {
    val open = ArrayDeque<Int>()
    val grouped = mutableMapOf<Int, Int>()
    document.children.forEachIndexed { i, node ->
        if (node !is HtmlBlock) return@forEachIndexed
        val tag = node.literal.trim()
        if (detailsOpener.matches(tag)) open.addLast(i)
        else if (tag.equals("</details>", true) && open.isNotEmpty()) grouped[open.removeLast()] = i
    }
    val used = mutableMapOf<String, Int>()
    fun collect(node: Node, index: Int) {
        when (node) {
            is Heading, is SetextHeading -> {
                val id = if (node is Heading) node.id else (node as SetextHeading).id
                val slug = id ?: HeadingIdProcessor.deduplicateId(
                    HeadingIdProcessor.generateSlug(HeadingIdProcessor.extractPlainText(node)), used,
                )
                put(slug, index)
            }
            is ContainerNode -> node.children.forEach { collect(it, index) }
            else -> Unit
        }
    }
    var index = 0
    var groupEnd = -1
    document.children.forEachIndexed { position, node ->
        when (node) {
            is FrontMatter, is LinkReferenceDefinition, is AbbreviationDefinition, is BlankLine -> return@forEachIndexed
            else -> Unit
        }
        if (position > groupEnd) groupEnd = grouped[position] ?: position
        collect(node, index)
        if (position == groupEnd) index++
    }
}
