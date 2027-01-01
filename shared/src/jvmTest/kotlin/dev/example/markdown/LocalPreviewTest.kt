package dev.example.markdown

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.example.markdown.resources.Res
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Test

/** Pass -PmarkdownFile to check a private UTF-8 file without adding it to the project. */
@OptIn(ExperimentalTestApi::class)
class LocalPreviewTest {
    @Test
    fun bundledDocumentMatchesFileAndRenders() = runComposeUiTest {
        val file = File(checkNotNull(System.getProperty("markdownFile")))
        val packaged = runBlocking { Res.readBytes("files/local-preview.md") }
        check(file.readBytes().contentEquals(packaged)) { "Bundled preview differs from the source" }
        setContent {
            Box(Modifier.width(320.dp).fillMaxHeight().testTag("viewport")) {
                MarkdownResource("files/local-preview.md") { error -> throw error }
            }
        }
        waitUntil("Markdown viewport", 30_000) {
            onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().isNotEmpty()
        }
        val frame = onNodeWithTag("viewport").captureToImage()
        check(frame.width > 0 && frame.height > 0)
    }
}
