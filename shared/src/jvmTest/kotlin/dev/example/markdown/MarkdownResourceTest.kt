package dev.example.markdown

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.example.markdown.resources.Res
import dev.example.markdown.resources.guide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class MarkdownResourceTest {
    @Test
    fun oneLineRendererLoadsPackagedMarkdown() = runComposeUiTest {
        setContent {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                MarkdownResource("README.md", MarkdownDialect.CommonMark)
            }
        }
        awaitText("山间手记")
        awaitText("徒步路线")
    }

    @Test
    fun resolvesLocalImagesWithoutLeavingTheBundle() {
        assertEquals("files/docs/img/a.png", localFile("docs", "./img/a.png"))
        assertEquals("files/img/日落.png", localFile("docs", "../img/日落.png"))
        assertEquals("files/README.md", localFile("", "README.md"))
        for (link in listOf("../../x", "/x", "C:\\x", "https://host/x", "%2e%2e/x", "#x", "")) {
            assertNull(link, localFile("docs", link))
        }
    }

    @Test
    fun rendersMarkdownAndRelativeImageFromRealResources() = runComposeUiTest {
        setContent { MarkdownResource("files/README.md") }
        awaitText("山间手记")
        awaitText("徒步路线")
        awaitImage("日落时分的山谷和湖泊")
        onNodeWithText("# 山间手记").assertDoesNotExist()
        val code = "MarkdownResource(\"files/README.md\")"
        onNode(hasScrollToIndexAction()).performScrollToNode(hasText(code, substring = true))
        awaitText(code)
    }

    @Test
    fun rendersStringResourceAndVector() = runComposeUiTest {
        setContent { MarkdownResource(Res.string.guide) }
        awaitText("一行渲染")
        awaitText("多语言文案")
        awaitImage("山峰")
    }

    @Test
    fun changingThePathClearsErrorsAndOldContent() = runComposeUiTest {
        val path = mutableStateOf("files/missing.md")
        setContent { MarkdownResource(path.value) { Text("读取失败") } }
        awaitText("读取失败")
        runOnIdle { path.value = "README.md" }
        awaitText("山间手记")
        onNodeWithText("读取失败").assertDoesNotExist()
        runOnIdle { path.value = "files/missing-again.md" }
        awaitText("读取失败")
        onNodeWithText("山间手记").assertDoesNotExist()
    }

    @Test
    fun sampleCanSwitchDocuments() = runComposeUiTest {
        setContent { Example() }
        awaitText("山间手记")
        onNodeWithText("用法").performClick()
        awaitText("一行渲染")
        onNodeWithText("山间手记").assertDoesNotExist()
        onNodeWithText("手记").performClick()
        awaitImage("日落时分的山谷和湖泊")
        onNodeWithText("一行渲染").assertDoesNotExist()
    }

    private fun ComposeUiTest.awaitText(text: String) {
        waitUntil("Text '$text'", 8_000) {
            onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun ComposeUiTest.awaitImage(alt: String) {
        waitUntil("Image '$alt'", 8_000) {
            onAllNodes(hasContentDescription(alt)).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
