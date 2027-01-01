package dev.example.markdown

import com.hrm.markdown.parser.LineRange
import com.hrm.markdown.parser.ast.BlockQuote
import com.hrm.markdown.parser.ast.ContainerNode
import com.hrm.markdown.parser.ast.Paragraph
import com.hrm.markdown.parser.ast.Table
import com.hrm.markdown.parser.ast.TableBody
import com.hrm.markdown.parser.ast.TableCell
import com.hrm.markdown.parser.ast.TableHead
import com.hrm.markdown.parser.ast.TableRow
import com.hrm.markdown.parser.inline.InlineParser

/**
 * GFM 4.10。上游按整段识别表头，且表体可能还带着引用标记。
 * 仅对解析器已识别的表格按源码行重新划分，围栏代码中的竖线不参与处理。
 */
internal fun normalizeTable(
    parent: ContainerNode,
    index: Int,
    table: Table,
    lines: List<String>,
    inline: InlineParser,
) {
    val depth = generateSequence(table.parent) { it.parent }.count { it is BlockQuote }
    fun line(number: Int): String {
        var value = lines[number].trimStart()
        repeat(depth) { value = value.removePrefix(">").trimStart() }
        return value.trimEnd()
    }
    fun paragraph(start: Int, end: Int) = Paragraph().apply {
        lineRange = LineRange(start, end)
        rawContent = (start until end).joinToString("\n") { line(it) }
        inline.parseInlines(rawContent.orEmpty(), this)
    }

    val start = table.lineRange.startLine
    val head = table.children.firstOrNull() as? TableHead ?: return
    val header = head.lineRange.endLine - 1
    var end = table.lineRange.endLine
    if (header < start || end > lines.size || header + 2 > end) return
    val following = parent.children.getOrNull(index + 1) as? Paragraph
    if (following != null && following.lineRange.startLine == end) {
        // 普通续行仍是表格的一行，其他块级结构和空行会截断表格。
        end = following.lineRange.endLine
        parent.removeChildAt(index + 1)
    }

    val alignments = table.columnAlignments
    val headings = splitCells(line(header))
    if (headings.size != alignments.size) {
        parent.replaceChild(table, paragraph(start, end))
        return
    }
    fun row(number: Int, cells: List<String>) = TableRow().apply {
        lineRange = LineRange(number, number + 1)
        for ((column, alignment) in alignments.withIndex()) {
            val cell = TableCell(alignment, isHeader = number == header)
            cell.lineRange = lineRange
            cell.rawContent = cells.getOrNull(column).orEmpty()
            inline.parseInlines(cell.rawContent, cell)
            appendChild(cell)
        }
    }

    if (start < header) parent.insertChild(index, paragraph(start, header))
    table.lineRange = LineRange(header, end)
    table.clearChildren()
    table.appendChild(TableHead().apply {
        lineRange = LineRange(header, header + 1)
        appendChild(row(header, headings))
    })
    if (header + 2 < end) {
        table.appendChild(TableBody().apply {
            lineRange = LineRange(header + 2, end)
            for (number in header + 2 until end) appendChild(row(number, splitCells(line(number))))
        })
    }
}

/** 先解开分隔符转义，再解析行内代码。行末的转义竖线也属于单元格。 */
private fun splitCells(source: String): List<String> = buildList {
    val cell = StringBuilder()
    var escaped = false
    var ended = false
    for (char in source.removePrefix("|")) {
        ended = false
        when {
            char == '|' && !escaped -> {
                add(cell.toString().trim())
                cell.clear()
                ended = true
            }
            char == '|' -> cell.set(cell.lastIndex, '|')
            else -> cell.append(char)
        }
        escaped = !escaped && char == '\\'
    }
    if (!ended) add(cell.toString().trim())
}
