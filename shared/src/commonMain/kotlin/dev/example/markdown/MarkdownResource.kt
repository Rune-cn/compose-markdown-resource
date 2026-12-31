package dev.example.markdown

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.ImageData
import com.mikepenz.markdown.model.ImageTransformer
import com.mikepenz.markdown.model.State
import com.mikepenz.markdown.model.markdownPadding
import com.mikepenz.markdown.model.parseMarkdown
import dev.example.markdown.resources.Res
import dev.example.markdown.resources.allDrawableResources
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.rememberResourceEnvironment

/** 读取 composeResources/files 下的 UTF-8 文档，图片路径相对于文档目录。 */
@Composable
fun MarkdownResource(
    path: String,
    modifier: Modifier = Modifier,
    onError: @Composable (Throwable) -> Unit = { DocumentError() },
) = key(path) {
    val file = path.removePrefix("files/")
    Document(modifier, file.substringBeforeLast('/', ""), onError) {
        val resource = requireNotNull(localFile("", file)) { "Invalid resource path" }
        Res.readBytes(resource).decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
    }
}

/** 根据当前语言、主题等资源限定符选择字符串。 */
@Composable
fun MarkdownResource(
    resource: StringResource,
    modifier: Modifier = Modifier,
    onError: @Composable (Throwable) -> Unit = { DocumentError() },
) {
    val environment = rememberResourceEnvironment()
    key(resource, environment) {
        Document(modifier, "", onError) { getString(environment, resource) }
    }
}

@Composable
private fun DocumentError() {
    Text("文档加载失败", color = MaterialTheme.colorScheme.error)
}

@Composable
private fun Document(
    modifier: Modifier,
    directory: String,
    onError: @Composable (Throwable) -> Unit,
    read: suspend () -> String,
) {
    // 外层 key 同时重置文档和图片，切换路径时旧任务随组合取消。
    val state by produceState<State>(State.Loading()) {
        value = try {
            withContext(Dispatchers.Default) { parseMarkdown(read()) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            State.Error(error)
        }
    }
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    Box(modifier) {
        when (val result = state) {
            is State.Loading -> CircularProgressIndicator(Modifier.size(24.dp))
            is State.Error -> onError(result.result)
            is State.Success -> Markdown(
                state = result,
                modifier = Modifier.fillMaxWidth(),
                imageTransformer = remember(directory) { ResourceImages(directory) },
                colors = markdownColor(
                    text = colors.onSurface,
                    codeBackground = colors.surfaceContainer,
                    inlineCodeBackground = colors.surfaceContainerHigh,
                ),
                typography = markdownTypography(
                    h1 = type.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    h2 = type.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    h3 = type.titleLarge,
                    h4 = type.titleMedium,
                    h5 = type.titleSmall,
                    h6 = type.labelLarge,
                    textLink = TextLinkStyles(
                        style = SpanStyle(
                            color = colors.primary,
                            textDecoration = TextDecoration.Underline,
                        ),
                    ),
                ),
                padding = markdownPadding(block = 6.dp, codeBlock = PaddingValues(14.dp)),
            )
        }
    }
}

private class ResourceImages(private val directory: String) : ImageTransformer {
    @Composable
    override fun transform(link: String): ImageData? {
        if (link.startsWith("drawable://")) {
            val drawable = Res.allDrawableResources[link.removePrefix("drawable://")] ?: return null
            return ImageData(painterResource(drawable))
        }
        val path = localFile(directory, link) ?: return null
        return key(path) {
            val image by produceState<ImageData?>(null) {
                value = try {
                    withContext(Dispatchers.Default) {
                        ImageData(BitmapPainter(Res.readBytes(path).decodeToImageBitmap()))
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null // 图片缺失时仍显示其余正文。
                }
            }
            image
        }
    }
}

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
