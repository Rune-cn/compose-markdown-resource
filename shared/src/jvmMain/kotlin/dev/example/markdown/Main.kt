package dev.example.markdown

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Markdown 预览",
        state = rememberWindowState(width = 640.dp, height = 800.dp),
    ) {
        Example(if (java.lang.Boolean.getBoolean("markdown.preview")) "files/local-preview.md" else null)
    }
}
