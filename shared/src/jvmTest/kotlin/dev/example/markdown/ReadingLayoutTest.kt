package dev.example.markdown

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.hrm.codehigh.renderer.CodeColors
import com.hrm.markdown.parser.ast.Table
import com.hrm.markdown.renderer.MarkdownColors
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class ReadingLayoutTest {
    private fun page(text: String) = runBlocking { preparePage(text, MarkdownDialect.Extended, "", 220) }

    @Test fun inMemoryDocumentsReplaceTheOldPreviewAndIgnoreAnInitialBom() = runComposeUiTest {
        val source = mutableStateOf("\uFEFF## 第一篇")
        setContent { MarkdownText(source.value, Modifier.width(220.dp)) }
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("第一篇").fetchSemanticsNodes().isNotEmpty() }
        runOnIdle { source.value = "## 第二篇" }
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("第二篇").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("第一篇").assertDoesNotExist()
        onNodeWithText("第二篇").assertIsDisplayed()
    }

    @Test fun highlightingNeverChangesSourceOrNumbersTheFence() {
        val code = "变量名 = \"🌿\"  // 混排\n\tprint(变量名)\n\n"
        for (language in listOf("", "python", "json", "kotlin", "diff", "unknown")) {
            assertEquals(code.dropLast(1), displayCode(code, language, CodeColors()).text)
            assertEquals("中文末尾", displayCode("中文末尾", language, CodeColors()).text)
        }
    }

    @Test fun tablesRetainRichTextEscapedPipesAndExplicitBreaks() {
        val source = "| 位置 | 说明 |\n|:---|---:|\n|**入口**|`左\\|右` <br> [去终点](#end)|\n\n## 终点"
        val prepared = page(source)
        val table = prepared.tables.single()
        assertEquals(listOf(Table.Alignment.LEFT, Table.Alignment.RIGHT), table.columns)
        val text = tableText(table.rows[1][1], MarkdownColors(), CodeColors()) {}
        assertEquals("左|右 \n 去终点", text.text)
        assertEquals("#end", (text.getLinkAnnotations(0, text.length).single().item as androidx.compose.ui.text.LinkAnnotation.Clickable).tag)
        assertTrue(text.spanStyles.isNotEmpty())
        assertEquals(1, headingTargets(prepared.document)["终点"])
        assertTrue(parseDocument(source).children.first() is Table)
    }

    @Test fun readingAtNarrowWidthWrapsOnlyTheLongInlineChip() = runComposeUiTest {
        val span = "中文混排function(字符串和参数必须一直保留到中文结束)"
        val cell = "咖啡 100 千克 · 第二批"
        val source = "之前`$span`之后\n\n| 名称 | 具体数量 | 备注 |\n|---|---|---|\n| 手冲 | $cell | 保持原行 |"
        val page = page(source)
        setContent {
            Box(Modifier.width(220.dp)) {
                DocumentContent(page.document, "", false, page.images, page.tables)
            }
        }
        val layouts = mutableListOf<TextLayoutResult>()
        fun layout(value: String): TextLayoutResult {
            onNodeWithText(value, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(layouts)) }
            return layouts.last()
        }
        val inline = layout(span)
        assertTrue(inline.lineCount > 1)
        assertFalse(inline.hasVisualOverflow)
        assertEquals(span.length, inline.getLineEnd(inline.lineCount - 1))
        val count = layout(cell)
        assertEquals(1, count.lineCount)
        assertFalse(count.hasVisualOverflow)
        onNodeWithText("之后").assertIsDisplayed()
        onNodeWithText("保持原行").performScrollTo().assertIsDisplayed()
    }

    @Test fun largeCodeCanReachTheLastLineInItsOwnViewport() = runComposeUiTest {
        val page = page("```text\n" + "行文 🌿\n".repeat(350) + "末尾一行\n```")
        setContent {
            Box(Modifier.width(220.dp)) {
                DocumentContent(page.document, "", false, page.images, page.tables)
            }
        }
        onNode(hasScrollToIndexAction()).performScrollToIndex(350)
        onNodeWithText("末尾一行").assertIsDisplayed()
        onNodeWithText("复制").assertHasClickAction()
    }

    @Test fun fencedCodeKeepsTheFinalLineAndOffersCopy() = runComposeUiTest {
        val code = "// 混排🌿\nval 值 = \"第一行\"\nprintln(值) // 最后"
        val page = page("```kotlin\n$code\n```")
        setContent {
            Box(Modifier.width(220.dp)) {
                DocumentContent(page.document, "", false, page.images, page.tables)
            }
        }
        onNodeWithText(code).assertIsDisplayed()
        onNodeWithText("1\n2\n3").assertIsDisplayed()
        onNodeWithText("复制").assertHasClickAction()
    }
}
