// SPDX-License-Identifier: Apache-2.0
package dev.example.markdown

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.hrm.codehigh.renderer.CodeColors
import com.hrm.markdown.parser.ast.*
import com.hrm.markdown.parser.ast.Text
import com.hrm.markdown.renderer.MarkdownColors

// This tag contains a space, so it cannot be parsed from a document's directive name.
internal const val TABLE_TAG = "cmr natural table"
internal class ReadingTable(val rows: List<List<TableCell>>, val columns: List<Table.Alignment>)

/** Only the display pass replaces tables. Keep specialised inline widgets on their native path. */
internal fun MutableList<ReadingTable>.capture(parent: ContainerNode, table: Table) {
    val rows = table.children.filterIsInstance<ContainerNode>().flatMap { section ->
        section.children.filterIsInstance<TableRow>().map { it.children.filterIsInstance<TableCell>() }
    }
    if (rows.isEmpty() || table.columnAlignments.isEmpty()) return
    if (rows.any { row ->
            row.size != table.columnAlignments.size || row.any { cell -> !cell.children.all(::supported) }
        }) return
    val replacement = DirectiveBlock(TABLE_TAG, mapOf("index" to size.toString()))
    replacement.lineRange = table.lineRange
    add(ReadingTable(rows, table.columnAlignments))
    parent.replaceChild(table, replacement)
}

private val breakTag = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)

private fun supported(node: Node): Boolean = when (node) {
    is Text, is EscapedChar, is HtmlEntity, is InlineCode, is Autolink, is Emoji,
    is SoftLineBreak, is HardLineBreak -> true
    is InlineHtml -> breakTag.matches(node.literal)
    is Emphasis, is StrongEmphasis, is Strikethrough, is Highlight, is InsertedText,
    is Superscript, is Subscript, is Link -> node.children.all(::supported)
    else -> false
}

internal fun tableText(
    cell: TableCell,
    palette: MarkdownColors,
    code: CodeColors,
    onLink: (String) -> Unit,
): AnnotatedString = buildAnnotatedString {
    fun link(destination: String, content: () -> Unit) {
        val style = SpanStyle(color = palette.link, textDecoration = TextDecoration.Underline)
        withLink(LinkAnnotation.Clickable(destination, TextLinkStyles(style)) { onLink(destination) }) {
            content()
        }
    }
    fun visit(node: Node) {
        when (node) {
            is InlineCode -> withStyle(SpanStyle(
                fontFamily = FontFamily.Monospace, fontSize = 0.92.em,
                background = code.inlineBackground, color = code.inlineText,
            )) { append(node.literal) }
            is HtmlEntity -> append(node.resolved)
            is InlineHtml -> append('\n')
            is Emoji -> append(node.unicode ?: node.literal)
            is Autolink -> link(node.destination) { append(node.literal) }
            is Link -> link(node.destination) { node.children.forEach(::visit) }
            is ContainerNode -> {
                val span = when (node) {
                    is StrongEmphasis -> SpanStyle(fontWeight = FontWeight.Bold)
                    is Emphasis -> SpanStyle(fontStyle = FontStyle.Italic)
                    is Highlight -> SpanStyle(background = palette.highlight)
                    is Strikethrough -> SpanStyle(textDecoration = TextDecoration.LineThrough)
                    is InsertedText -> SpanStyle(textDecoration = TextDecoration.Underline)
                    is Superscript -> SpanStyle(fontSize = 0.8.em, baselineShift = BaselineShift.Superscript)
                    is Subscript -> SpanStyle(fontSize = 0.8.em, baselineShift = BaselineShift.Subscript)
                    else -> SpanStyle()
                }
                withStyle(span) { node.children.forEach(::visit) }
            }
            is LeafNode -> append(node.literal)
        }
    }
    cell.children.forEach(::visit)
}

@Composable
internal fun TableView(
    table: ReadingTable,
    style: TextStyle,
    palette: MarkdownColors,
    code: CodeColors,
    measurer: TextMeasurer,
    onLink: (String) -> Unit,
) {
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    val body = style.copy(color = palette.text)
    val header = body.copy(fontWeight = FontWeight.Bold)
    val values = remember(table, palette, code) {
        table.rows.map { row -> row.map { tableText(it, palette, code, onLink) } }
    }
    // Size each column to its widest *shaped* cell. Never shrink a column to the longest
    // whitespace-delimited token. A single scroller keeps the header and every row aligned.
    val widths = remember(values, body, measurer, density) {
        val padding = with(density) { 2 * 12.dp.roundToPx() + 2 }
        IntArray(table.columns.size) { col ->
            values.indices.maxOf { row ->
                val text = values[row][col]
                val measured = measurer.measure(text, if (row == 0) header else body, softWrap = false)
                (measured.size.width + padding).coerceAtMost(16_000)
            }.coerceAtLeast(with(density) { 54.dp.roundToPx() })
        }
    }
    val shape = RoundedCornerShape(10.dp)
    BoxWithConstraints(Modifier.fillMaxWidth().scrollIndicator(scroll, palette.text).padding(bottom = 6.dp)) {
        val extra = if (constraints.hasBoundedWidth) (constraints.maxWidth - widths.sum()).coerceAtLeast(0) else 0
        val columns = widths.mapIndexed { i, width ->
            val share = extra / widths.size + if (i < extra % widths.size) 1 else 0
            with(density) { (width + share).toDp() }
        }
        Box(Modifier.fillMaxWidth().clip(shape).border(1.dp, palette.tableBorder, shape).horizontalScroll(scroll)) {
            SelectionContainer {
                Column {
                    values.forEachIndexed { row, cells ->
                        val background = when {
                            row == 0 -> palette.tableHeaderBackground
                            row % 2 == 0 -> palette.text.copy(alpha = 0.027f)
                            else -> androidx.compose.ui.graphics.Color.Transparent
                        }
                        Row(Modifier.height(IntrinsicSize.Min).background(background)) {
                            cells.forEachIndexed { col, value ->
                                val align = when (table.columns[col]) {
                                    Table.Alignment.CENTER -> TextAlign.Center
                                    Table.Alignment.RIGHT -> TextAlign.End
                                    else -> TextAlign.Start
                                }
                                Box(
                                    Modifier.width(columns[col]).fillMaxHeight()
                                        .border(0.5.dp, palette.tableBorder)
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    BasicText(
                                        value, Modifier.fillMaxWidth(), softWrap = widths[col] == 16_000,
                                        style = (if (row == 0) header else body).copy(textAlign = align),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
