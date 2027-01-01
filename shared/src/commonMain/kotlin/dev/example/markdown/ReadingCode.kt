// SPDX-License-Identifier: Apache-2.0
package dev.example.markdown

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hrm.codehigh.renderer.CodeColors
import com.hrm.codehigh.renderer.buildHighlightedString
import com.hrm.codehigh.stream.IncrementalHighlighter
import com.hrm.markdown.renderer.*
import com.hrm.markdown.runtime.MarkdownBlockDirectiveRenderer
import com.hrm.markdown.runtime.MarkdownDirectivePlugin
import com.hrm.markdown.runtime.MarkdownPluginRegistrar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlin.math.floor

/** Keep link navigation with the host. Changing the callback alone must not rebuild the document. */
@Composable
internal fun rememberReadingPlugin(
    tables: List<ReadingTable>,
    style: TextStyle,
    palette: MarkdownColors,
    code: CodeColors,
    onLink: (String) -> Unit,
): MarkdownDirectivePlugin {
    val measurer = rememberTextMeasurer()
    val latestLink by rememberUpdatedState(onLink)
    return remember(tables, style, palette, code, measurer) {
        object : MarkdownDirectivePlugin {
            override val id = "dev.example.markdown.reading"
            override val blockDirectiveRenderers: Map<String, MarkdownBlockDirectiveRenderer> =
                mapOf(TABLE_TAG to { scope ->
                    val index = scope.directive.args["index"]?.toIntOrNull()
                    val table = index?.let(tables::getOrNull)
                    if (table == null) scope.content?.invoke()
                    else TableView(table, style, palette, code, measurer) { latestLink(it) }
                })

            override fun registerReplacements(registrar: MarkdownPluginRegistrar) {
                registrar.replace(MarkdownRenderKeys.InlineCode, MarkdownInlineCodeRenderer { inlineCode(it, measurer) })
                registrar.replace(MarkdownRenderKeys.CodeBlock, MarkdownCodeBlockRenderer { codeBlock(it, measurer, code) })
            }
        }
    }
}

// The renderer treats a code span as one inline object. Its intrinsic width can exceed
// the entire line. Measure the wrapped text at the same integer padding used for painting.
private fun inlineCode(span: MarkdownInlineCodeRequest, measurer: TextMeasurer): MarkdownMeasuredContent {
    val x = with(span.density) { 5.dp.roundToPx() }
    val y = with(span.density) { 2.dp.roundToPx() }
    val limit = if (span.maxWidthPx.isFinite()) floor(span.maxWidthPx).toInt() else 16_000
    val available = (limit - 2 * x).coerceIn(1, 16_000)
    val result = measurer.measure(
        span.code, span.textStyle, constraints = Constraints(maxWidth = available),
        layoutDirection = span.layoutDirection, density = span.density,
    )
    // A one-pixel guard prevents a second layout from breaking a fractional-width last glyph.
    val width = minOf(result.size.width + 1, available) + 2 * x
    val height = result.size.height.coerceAtMost(12_000)
    return MarkdownMeasuredContent(width.toFloat(), (height + 2 * y).toFloat()) { modifier ->
        val bounds = modifier.background(span.backgroundColor, RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp)
        BasicText(
            span.code, style = span.textStyle,
            modifier = if (result.size.height == height) bounds else bounds.verticalScroll(rememberScrollState()),
        )
    }
}

// Use the original text even for incomplete or unrecognised lexer tokens. The terminal
// newline belongs to the fence, not to an extra numbered line. Copy always uses block.code.
internal fun displayCode(raw: String, language: String, colors: CodeColors): AnnotatedString {
    val source = raw.removeSuffix("\n")
    if (source.isEmpty() || language.isBlank() || source.length > 32_768) return AnnotatedString(source)
    return try {
        val tokens = IncrementalHighlighter().update(source, language).tokens
        buildHighlightedString(tokens, colors).takeIf { it.text == source } ?: AnnotatedString(source)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        AnnotatedString(source)
    } catch (_: StackOverflowError) {
        AnnotatedString(source)
    }
}

private fun codeBlock(
    block: MarkdownCodeBlockRequest,
    measurer: TextMeasurer,
    colors: CodeColors,
): MarkdownMeasuredContent {
    val code = displayCode(block.code, block.language, colors)
    val style = block.textStyle.copy(textDirection = TextDirection.Ltr)
    val toolbar = with(block.density) { maxOf(40.dp.roundToPx(), 25.sp.roundToPx()) }
    val padding = with(block.density) { 12.dp.roundToPx() }
    // Very tall blocks must not become a single oversized Compose placeable. The limit
    // affects only presentation. The copy action above the viewport still owns the full source.
    if (code.length > 32_768 || code.text.count { it == '\n' } >= 200) {
        return largeCodeBlock(block, code, style, colors, toolbar)
    }
    // Measure actual shaped glyphs and their fallback fonts, including bold and CJK text.
    val body = measurer.measure(code, style, softWrap = false, density = block.density, layoutDirection = block.layoutDirection)
    val width = if (block.maxWidthPx.isFinite()) block.maxWidthPx else (body.size.width + 2 * padding).toFloat()
    if (body.size.width > 16_000 || body.size.height > 32_000) {
        return largeCodeBlock(block, code, style, colors, toolbar)
    }
    val height = toolbar + body.size.height + 2 * padding
    return MarkdownMeasuredContent(width, height.toFloat()) { modifier ->
        val density = LocalDensity.current
        val numberStyle = style.copy(color = colors.lineNumber, textAlign = TextAlign.End)
        val scroll = rememberScrollState()
        Column(modifier.clip(RoundedCornerShape(12.dp)).background(colors.background)) {
            CodeToolbar(block, colors, Modifier.fillMaxWidth().height(with(density) { toolbar.toDp() }))
            Row(
                Modifier.fillMaxWidth().scrollIndicator(scroll, colors.lineNumber)
                    .horizontalScroll(scroll).padding(12.dp),
            ) {
                if (block.showLineNumbers) {
                    val numbers = remember(body.lineCount, block.startLine) {
                        (0 until body.lineCount).joinToString("\n") { (block.startLine + it).toString() }
                    }
                    BasicText(numbers, Modifier.padding(end = 12.dp), style = numberStyle, softWrap = false)
                }
                BasicText(
                    code, style = style, softWrap = false,
                    modifier = Modifier.drawBehind {
                        for (line in 0 until body.lineCount) {
                            val color = when {
                                line + 1 in block.highlightedLines -> colors.highlightedLineBackground
                                block.language != "diff" -> continue
                                else -> when (code.text.getOrNull(body.getLineStart(line))) {
                                    '+' -> colors.diffAddedLineBackground
                                    '-' -> colors.diffRemovedLineBackground
                                    '@' -> colors.diffHunkLineBackground
                                    else -> continue
                                }
                            }
                            val top = body.getLineTop(line)
                            drawRect(color, Offset(0f, top), Size(size.width, body.getLineBottom(line) - top))
                        }
                    },
                )
            }
        }
    }
}

private fun largeCodeBlock(
    block: MarkdownCodeBlockRequest,
    code: AnnotatedString,
    style: TextStyle,
    colors: CodeColors,
    toolbar: Int,
): MarkdownMeasuredContent {
    val density = block.density
    val width = if (block.maxWidthPx.isFinite()) block.maxWidthPx else with(density) { 640.dp.toPx() }
    val starts = buildList {
        add(0)
        code.text.forEachIndexed { i, c -> if (c == '\n') add(i + 1) }
    }
    val maxWidth = with(density) { 16_000.toDp() }
    val lineHeight = with(density) { style.lineHeight.toPx().coerceAtLeast(1f) }
    val height = with(density) {
        val extraLines = code.length * style.fontSize.toPx() / 16_000
        toolbar + (lineHeight * (starts.size + extraLines + 1) + 24.dp.toPx()).coerceAtMost(460.dp.toPx())
    }
    return MarkdownMeasuredContent(width, height) { modifier ->
        val scroll = rememberScrollState()
        Column(modifier.clip(RoundedCornerShape(12.dp)).background(colors.background)) {
            CodeToolbar(block, colors, Modifier.fillMaxWidth().height(with(density) { toolbar.toDp() }))
            LazyColumn(
                modifier = Modifier.fillMaxWidth().scrollIndicator(scroll, colors.lineNumber)
                    .horizontalScroll(scroll),
                contentPadding = PaddingValues(12.dp),
            ) {
                items(starts.size) { i ->
                    val end = starts.getOrNull(i + 1)?.minus(1) ?: code.length
                    val line = remember(code, i) { code.subSequence(starts[i], end) }
                    val highlight = if (i + 1 in block.highlightedLines) colors.highlightedLineBackground else Color.Transparent
                    Row(Modifier.background(highlight)) {
                        if (block.showLineNumbers) {
                            val digits = (block.startLine + starts.lastIndex).toString().length
                            BasicText((block.startLine + i).toString().padStart(digits), Modifier.padding(end = 12.dp),
                                style = style.copy(color = colors.lineNumber))
                        }
                        // Fold only pathological single lines beyond the platform measurement limit.
                        BasicText(line, Modifier.widthIn(max = maxWidth), style = style)
                    }
                }
            }
        }
    }
}

@Suppress("DEPRECATION") // Common Android and desktop plain-text clipboard.
@Composable
private fun CodeToolbar(block: MarkdownCodeBlockRequest, colors: CodeColors, modifier: Modifier) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(block.code) { mutableStateOf(false) }
    if (copied) LaunchedEffect(Unit) { delay(1700); copied = false }
    val label = listOfNotNull(block.title, block.language).filter { it.isNotBlank() }
        .joinToString("  ·  ").ifEmpty { "代码" }
    val text = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium)
    Row(
        modifier.background(colors.lineNumber.copy(alpha = 0.07f)).padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(label, Modifier.weight(1f), style = text.copy(color = colors.language),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(
            Modifier.fillMaxHeight().clickable {
                clipboard.setText(AnnotatedString(block.code))
                copied = true
            }.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(if (copied) "已复制" else "复制", style = text.copy(color = colors.action))
        }
    }
}

internal fun Modifier.scrollIndicator(state: androidx.compose.foundation.ScrollState, color: Color) =
    drawBehind {
        val max = state.maxValue
        if (max > 0 && max < Int.MAX_VALUE) {
            val width = (size.width * size.width / (size.width + max)).coerceAtLeast(18.dp.toPx())
            val x = (size.width - width) * (state.value.toFloat() / max)
            drawRoundRect(color.copy(alpha = 0.42f), Offset(x, size.height - 3.dp.toPx()), Size(width, 2.dp.toPx()),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.dp.toPx()))
        }
    }
