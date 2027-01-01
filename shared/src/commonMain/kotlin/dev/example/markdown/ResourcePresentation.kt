package dev.example.markdown

import androidx.compose.ui.graphics.ImageBitmap
import com.hrm.markdown.parser.ast.Abbreviation
import com.hrm.markdown.parser.ast.ContainerNode
import com.hrm.markdown.parser.ast.DiagramBlock
import com.hrm.markdown.parser.ast.Document
import com.hrm.markdown.parser.ast.EscapedChar
import com.hrm.markdown.parser.ast.Heading
import com.hrm.markdown.parser.ast.HtmlBlock
import com.hrm.markdown.parser.ast.Image
import com.hrm.markdown.parser.ast.Paragraph
import com.hrm.markdown.parser.ast.SetextHeading
import com.hrm.markdown.parser.ast.Text
import com.hrm.markdown.parser.ast.Table
import com.hrm.markdown.parser.block.postprocessors.HeadingIdProcessor
import com.hrm.markdown.parser.block.postprocessors.PostProcessor
import dev.example.markdown.resources.Res
import dev.example.markdown.resources.allDrawableResources
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.decodeToImageBitmap

internal data class ResourcePage(val document: Document, val images: Map<String, ImageBitmap>, val tables: List<ReadingTable>)

/**
 * 图片尺寸必须在 Compose 测量行之前确定。先从语法树提取真实引用，避开代码里的伪图片。
 * 只有读取到了本地位图才需要补上尺寸并重新解析，重复引用共用一次解码。
 */
internal suspend fun preparePage(
    source: String,
    dialect: MarkdownDialect,
    directory: String,
    width: Int,
): ResourcePage {
    val images = mutableMapOf<String, ImageBitmap>()
    val presentation = ResourcePresentation(directory, width, images)
    val document = parseDocument(source, dialect, presentation = presentation)
    for (path in presentation.requested) {
        readBitmap(path)?.let { images[path] = it }
    }
    if (images.isEmpty()) return ResourcePage(document, images, presentation.tables)
    val sized = ResourcePresentation(directory, width, images)
    return ResourcePage(parseDocument(source, dialect, presentation = sized), images, sized.tables)
}

internal suspend fun readBitmap(path: String): ImageBitmap? = try {
    Res.readBytes(path).decodeToImageBitmap()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
}

private class ResourcePresentation(
    private val directory: String,
    private val width: Int,
    private val images: Map<String, ImageBitmap>,
) : PostProcessor {
    val tables = mutableListOf<ReadingTable>()
    val requested = mutableSetOf<String>()
    override val priority = 500

    override fun process(document: Document) {
        visit(document)
    }

    private fun visit(parent: ContainerNode) {
        val divs = ArrayDeque<HtmlBlock>()
        for (node in parent.children.toList()) {
            when (node) {
                is Image -> prepareImage(parent, node)
                is DiagramBlock -> if (node.diagramType == "mermaid") {
                    node.literal = routeParallelLabels(node.literal)
                }
                is HtmlBlock -> {
                    val tag = node.literal.trim()
                    if (tag.startsWith("<div", true) && !tag.contains("</div>", true)) {
                        divs.addLast(node)
                    } else if (tag.equals("</div>", true) && divs.isNotEmpty()) {
                        val opening = divs.removeLast()
                        if (markdownDiv.matches(opening.literal.trim())) {
                            parent.removeChild(opening)
                            parent.removeChild(node)
                        }
                    }
                }
                // 上游生成目录时仅读取标题里的 Text 和 InlineCode。
                is Abbreviation, is EscapedChar -> if (parent is Heading || parent is SetextHeading) {
                    val label = if (node is Abbreviation) node.abbreviation else (node as EscapedChar).literal
                    parent.replaceChild(node, Text(label))
                }
                is Table -> {
                    visit(node)
                    tables.capture(parent, node)
                }
                is ContainerNode -> visit(node)
                else -> Unit
            }
        }
    }

    private fun prepareImage(parent: ContainerNode, node: Image) {
        val url = node.destination
        val drawable = url.startsWith("drawable://") && url.removePrefix("drawable://") in Res.allDrawableResources
        val path = localFile(directory, decodePath(url))
        if (path != null) requested += path
        val bitmap = path?.let { images[it] }
        if (bitmap == null && !drawable) {
            val alt = HeadingIdProcessor.extractPlainText(node).ifBlank { node.title.orEmpty() }
            parent.replaceChild(node, Text(alt))
            return
        }
        val standalone = parent is Paragraph && parent.children.size == 1
        val maxWidth = if (standalone) width else minOf(width, 80)
        val naturalWidth = bitmap?.width ?: 64
        val ratio = if (bitmap != null) bitmap.height.toFloat() / bitmap.width else 1f
        val targetWidth = (node.imageWidth ?: naturalWidth).coerceIn(1, maxWidth.coerceAtLeast(1))
        node.imageWidth = targetWidth
        node.imageHeight = (node.imageHeight ?: (targetWidth * ratio).roundToInt()).coerceIn(1, 480)
    }
}

private val markdownDiv = Regex("""<div\s+markdown\s*=\s*(?:"1"|'1'|1)\s*>""", RegexOption.IGNORE_CASE)

// 当前绘图库把同起点、同终点的标签画在同一坐标。仅对独立的带标签箭头增加中间标签，
// 不触碰原始资源、其他语法、带自定义边样式的图或包含引号的标签。
private val labelledEdge = Regex(
    """^(\s*)([A-Za-z_]\w*)(\[[^\]]*\]|\{[^}]*\})?\s*-->\|([^|"\[\]\r\n]+)\|\s*([A-Za-z_]\w*)(\[[^\]]*\]|\{[^}]*\})?\s*$""",
)

internal fun routeParallelLabels(source: String): String {
    val type = source.trimStart().substringBefore(' ')
    if (type !in setOf("flowchart", "graph") || "linkStyle" in source || "cmrEdgeLabel" in source) return source
    val lines = source.split('\n')
    val matches = lines.map { labelledEdge.matchEntire(it) }
    fun key(match: MatchResult) = match.groupValues[2] to match.groupValues[5]
    val counts = matches.filterNotNull().groupingBy(::key).eachCount()
    return lines.mapIndexed { i, line ->
        val match = matches[i] ?: return@mapIndexed line
        if (counts.getValue(key(match)) == 1) return@mapIndexed line
        val (indent, from, start, label, to, end) = match.destructured
        val id = "cmrEdgeLabel$i"
        "$indent$from$start --> $id[$label]\n$indent$id --> $to$end"
    }.joinToString("\n")
}
