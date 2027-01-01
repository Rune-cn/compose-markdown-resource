package dev.example.markdown

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hrm.codehigh.renderer.CodeDefaults
import com.hrm.diagram.core.theme.DiagramTheme
import com.hrm.markdown.parser.ast.Document
import com.hrm.markdown.renderer.InlineElementKinds
import com.hrm.markdown.renderer.Markdown
import com.hrm.markdown.renderer.MarkdownDefaults
import com.hrm.markdown.renderer.MarkdownImageData
import com.hrm.markdown.renderer.MarkdownInteractions
import com.hrm.markdown.renderer.MarkdownLayout
import com.hrm.markdown.renderer.MarkdownRenderKeys
import com.hrm.markdown.renderer.rememberMarkdownState
import com.hrm.markdown.runtime.MarkdownDirectivePlugin
import com.hrm.markdown.runtime.MarkdownPluginRegistrar
import dev.example.markdown.resources.Res
import dev.example.markdown.resources.allDrawableResources
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.rememberResourceEnvironment

/** 读取 composeResources/files 下的 UTF-8 文档，图片路径相对于文档目录。 */
@Composable
fun MarkdownResource(
    path: String,
    modifier: Modifier = Modifier,
    onError: @Composable (Throwable) -> Unit = { DocumentError() },
) = MarkdownResource(path, MarkdownDialect.Extended, modifier, onError)

@Composable
fun MarkdownResource(
    path: String,
    dialect: MarkdownDialect,
    modifier: Modifier = Modifier,
    onError: @Composable (Throwable) -> Unit = { DocumentError() },
) = key(path, dialect) {
    val file = path.removePrefix("files/")
    ResourceDocument(modifier, dialect, file.substringBeforeLast('/', ""), onError) {
        val resource = requireNotNull(localFile("", file)) { "Invalid resource path" }
        Res.readBytes(resource).decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
    }
}

/** 直接预览内存中的 Markdown。例如编辑器的正文，无需先生成文件或资源 ID。 */
@Composable
fun MarkdownText(
    source: String,
    modifier: Modifier = Modifier,
    dialect: MarkdownDialect = MarkdownDialect.Extended,
    onError: @Composable (Throwable) -> Unit = { DocumentError() },
) = key(source, dialect) {
    ResourceDocument(modifier, dialect, "", onError) { source.removePrefix("\uFEFF") }
}

/** 根据当前语言、主题等资源限定符选择字符串。 */
@Composable
fun MarkdownResource(
    resource: StringResource,
    modifier: Modifier = Modifier,
    onError: @Composable (Throwable) -> Unit = { DocumentError() },
) = MarkdownResource(resource, MarkdownDialect.Extended, modifier, onError)

@Composable
fun MarkdownResource(
    resource: StringResource,
    dialect: MarkdownDialect,
    modifier: Modifier = Modifier,
    onError: @Composable (Throwable) -> Unit = { DocumentError() },
) {
    val environment = rememberResourceEnvironment()
    key(resource, environment, dialect) {
        ResourceDocument(modifier, dialect, "", onError) { getString(environment, resource) }
    }
}

@Composable
private fun DocumentError() {
    Text("文档加载失败", color = MaterialTheme.colorScheme.error)
}

@Composable
private fun ResourceDocument(
    modifier: Modifier,
    dialect: MarkdownDialect,
    directory: String,
    onError: @Composable (Throwable) -> Unit,
    read: suspend () -> String,
) {
    BoxWithConstraints(modifier) {
        val width = if (constraints.hasBoundedWidth) maxWidth.value.roundToInt() else 640
        // 外层 key 在切换资源时丢弃旧内容。宽度变化时重新计算插图布局。
        val state by produceState<Result<ResourcePage>?>(null, width) {
            value = try {
                Result.success(withContext(Dispatchers.Default) { preparePage(read(), dialect, directory, width) })
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            } catch (error: StackOverflowError) {
                Result.failure(error)
            }
        }
        val loaded = state
        if (loaded == null) {
            CircularProgressIndicator(Modifier.size(24.dp))
        } else if (loaded.isFailure) {
            onError(loaded.exceptionOrNull()!!)
        } else {
            val page = loaded.getOrThrow()
            DocumentContent(page.document, directory, constraints.hasBoundedHeight, page.images, page.tables)
        }
    }
}

@Composable
internal fun DocumentContent(
    document: Document,
    directory: String,
    scroll: Boolean,
    images: Map<String, ImageBitmap>,
    tables: List<ReadingTable>,
) {
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val state = rememberMarkdownState()
    val typography = MarkdownDefaults.typography()
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val code = if (dark) CodeDefaults.darkColors() else CodeDefaults.lightColors()
    var explanation by remember(document) { mutableStateOf<Pair<String, String>?>(null) }
    explanation?.let { (short, meaning) ->
        AlertDialog(
            onDismissRequest = { explanation = null },
            title = { Text(short) },
            text = { Text(meaning) },
            confirmButton = { TextButton(onClick = { explanation = null }) { Text("关闭") } },
        )
    }
    val targets = remember(document) { headingTargets(document) }
    val markdownColors = MarkdownDefaults.material3Colors()
    val codeColors = code.copy(
        background = colors.surfaceContainer, inlineBackground = colors.surfaceContainerHigh,
        inlineText = colors.onSurface, action = colors.primary,
        lineNumber = colors.onSurfaceVariant, language = colors.onSurfaceVariant,
    )
    val interactions = MarkdownInteractions(
        onLinkClick = { link ->
            if (link.startsWith('#')) {
                targets[decodePath(link.drop(1))]?.let { index ->
                    scope.launch { state.scrollToBlock(index) }
                }
            } else if (isExternalLink(link)) {
                try {
                    uriHandler.openUri(link)
                } catch (_: IllegalArgumentException) {
                    // 平台可能没有能打开该链接的应用。
                }
            }
        },
        onInlineElementClick = { event ->
            if (event.kind == InlineElementKinds.Abbreviation) {
                event.payload["fullText"]?.let { explanation = event.text to it }
            }
        },
    )
    val reading = rememberReadingPlugin(tables, typography.text, markdownColors, codeColors, checkNotNull(interactions.onLinkClick))
    val resources = remember(directory, images) { ResourceImages(directory, images) }
    Markdown(
        document = document,
        modifier = Modifier.fillMaxWidth(),
        colors = markdownColors,
        typography = typography.copy(h6 = typography.h6.copy(fontSize = 13.sp)),
        layout = MarkdownLayout(listIndent = 20.dp, blockQuotePadding = 10.dp),
        codeColors = codeColors,
        diagramTheme = if (dark) DiagramTheme.Dark else DiagramTheme.Default,
        enableScroll = scroll,
        state = state,
        directivePlugins = listOf(resources, reading),
        interactions = interactions,
    )
}

internal fun isExternalLink(value: String): Boolean =
    listOf("https://", "http://", "mailto:").any { value.startsWith(it, ignoreCase = true) } &&
        value.none { it.isWhitespace() || it.isISOControl() }

private class ResourceImages(
    private val directory: String,
    private val images: Map<String, ImageBitmap>,
) : MarkdownDirectivePlugin {
    override val id = "dev.example.markdown.resources"

    override fun registerReplacements(registrar: MarkdownPluginRegistrar) {
        registrar.replace(MarkdownRenderKeys.Image) { data, modifier ->
            key(directory, data.url) { ResourceImage(data, modifier, directory, images) }
        }
    }
}

@Composable
private fun ResourceImage(
    data: MarkdownImageData,
    modifier: Modifier,
    directory: String,
    images: Map<String, ImageBitmap>,
) {
    val link = data.url
    val painter = if (link.startsWith("drawable://")) {
        Res.allDrawableResources[link.removePrefix("drawable://")]?.let { painterResource(it) }
    } else {
        val path = localFile(directory, decodePath(link))
        val image by produceState<Painter?>(images[path]?.let { BitmapPainter(it) }, path, images) {
            // HTML 中的 <img> 也通过这个入口加载。
            if (value == null && path != null) {
                value = withContext(Dispatchers.Default) { readBitmap(path)?.let { BitmapPainter(it) } }
            }
        }
        image
    }
    val alt = data.altText.ifBlank { data.title.orEmpty() }
    if (painter != null) {
        Image(painter, alt, modifier.fillMaxWidth())
    } else if (alt.isNotBlank()) {
        Text(alt, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 还原解析器编码的中文与空格，保留路径语法字符的编码，交给 localFile 拦截。 */
internal fun decodePath(value: String): String = encodedText.replace(value) { match ->
    val bytes = match.value.chunked(3).map { it.drop(1).toInt(16).toByte() }.toByteArray()
    try {
        bytes.decodeToString(throwOnInvalidSequence = true)
    } catch (_: kotlin.text.CharacterCodingException) {
        match.value
    }
}

private val encodedText = Regex("(?:%(?:[89a-fA-F][0-9a-fA-F]|20))+")

/** 只解析包内路径，允许子目录引用 ../，但不得越出 files/。 */
internal fun localFile(directory: String, relative: String): String? {
    if (relative.isBlank() || relative.startsWith('/') || relative.endsWith('/')) return null
    val parts = mutableListOf<String>()
    for (part in (directory + "/" + relative).split('/')) {
        when (part) {
            "", "." -> continue
            ".." -> if (parts.isEmpty()) return null else parts.removeAt(parts.lastIndex)
            else -> {
                if (part.any { it in ":\\%?#\u0000" }) return null
                parts.add(part)
            }
        }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString("/", prefix = "files/")
}
