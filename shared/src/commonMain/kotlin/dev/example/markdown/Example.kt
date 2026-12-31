package dev.example.markdown

import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.example.markdown.resources.Res
import dev.example.markdown.resources.peak
import dev.example.markdown.resources.guide
import org.jetbrains.compose.resources.painterResource

@Composable
fun Example() {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(
            primary = Color(0xFF8CD7C8), onPrimary = Color(0xFF003B34),
            surface = Color(0xFF131C1C), onSurface = Color(0xFFE6EFEC),
            surfaceContainer = Color(0xFF213030), surfaceContainerHigh = Color(0xFF2A3B39),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF11695E), surface = Color(0xFFFAFCFA), onSurface = Color(0xFF1B302F),
            surfaceContainer = Color(0xFFE8F1EE), surfaceContainerHigh = Color(0xFFD9EBE5),
        )
    }
    MaterialTheme(colorScheme = colors) {
        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
                var page by rememberSaveable { mutableIntStateOf(0) }
                Column(Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(painterResource(Res.drawable.peak), null, Modifier.width(32.dp))
                        Text("Markdown", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        listOf("手记", "用法").forEachIndexed { index, label ->
                            Tab(
                                selected = page == index,
                                onClick = { page = index },
                                modifier = Modifier.width(68.dp),
                                selectedContentColor = colors.primary,
                                unselectedContentColor = colors.onSurface.copy(alpha = 0.65f),
                                text = {
                                    Text(label, fontWeight = if (index == page) FontWeight.Bold else FontWeight.Normal)
                                },
                            )
                        }
                    }
                    HorizontalDivider(color = colors.onSurface.copy(alpha = 0.12f))
                    key(page) {
                        Column(Modifier.verticalScroll(rememberScrollState()).padding(22.dp)) {
                            if (page == 0) {
                                MarkdownResource("files/README.md")
                            } else {
                                MarkdownResource(Res.string.guide)
                            }
                        }
                    }
                }
            }
        }
    }
}
