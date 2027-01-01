package dev.example.markdown

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.hrm.markdown.parser.ast.Document
import com.hrm.markdown.parser.html.HtmlRenderer
import java.io.File
import java.util.Base64
import kotlinx.coroutines.runBlocking
import org.junit.Test

/** 由 scripts/specs.py 准备经过校验的官方输入。普通 jvmTest 离线运行其他测试。 */
@OptIn(ExperimentalTestApi::class)
class SpecTest {
    @Test
    fun renderExamples() = runComposeUiTest {
        val directory = File(checkNotNull(System.getProperty("markdownSpecs")))
        val current = mutableStateOf<ResourcePage?>(null)
        setContent {
            current.value?.let { page ->
                key(page) {
                    Box(Modifier.width(320.dp).verticalScroll(rememberScrollState()).testTag("example")) {
                        DocumentContent(page.document, directory = "", scroll = false, images = page.images, tables = page.tables)
                    }
                }
            }
        }
        val renderer = HtmlRenderer()
        fun encode(doc: Document): String =
            Base64.getEncoder().encodeToString(renderer.render(doc).encodeToByteArray())

        fun measure(markdown: String, dialect: MarkdownDialect): String {
            val page = runBlocking { preparePage(markdown, dialect, directory = "", width = 320) }
            runOnIdle { current.value = page }
            waitForIdle()
            val example = onNodeWithTag("example")
            val size = example.fetchSemanticsNode().size
            check(size.width > 0)
            // 空输入、引用定义、隐藏的 HTML 注释等允许没有可见区域。
            if (size.height > 0) {
                val pixels = example.captureToImage()
                check(pixels.width > 0 && pixels.height > 0)
            }
            return "${size.width}\t${size.height}"
        }

        directory.resolve("actual.tsv").bufferedWriter().use { output ->
            directory.resolve("input.tsv").forEachLine { row ->
                val (suite, number, section, data) = row.split('\t')
                val markdown = Base64.getDecoder().decode(data).decodeToString()
                val dialect = MarkdownDialect.valueOf(suite)
                try {
                    // 固定配置实际进入 Compose。基础章节另跑一次关闭扩展的 GFM 0.29。
                    val document = parseDocument(markdown, dialect)
                    val fixed = encode(document)
                    val chapter = if (dialect == MarkdownDialect.GFM && !section.endsWith("(extension)")) {
                        encode(parseDocument(markdown, dialect, gfmExtensions = false))
                    } else fixed
                    val extended = encode(parseDocument(markdown, MarkdownDialect.Extended))
                    val size = measure(markdown, dialect)
                    val defaultSize = measure(markdown, MarkdownDialect.Extended)
                    output.appendLine("$suite\t$number\t$chapter\t$fixed\t$size\t$extended\t$defaultSize")
                } catch (failure: Throwable) {
                    throw AssertionError("$suite $number ($section)", failure)
                }
            }
        }
    }
}
