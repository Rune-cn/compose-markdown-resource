# Compose Markdown Resource

用一行 Kotlin 渲染 Compose Multiplatform Resources 里的 Markdown。支持文件、字符串资源、相对路径插图和 `Res.drawable`，提供 Android 与桌面 JVM 示例。

[渲染器源码](shared/src/commonMain/kotlin/dev/example/markdown/MarkdownResource.kt) · [示例页面](shared/src/commonMain/kotlin/dev/example/markdown/Example.kt) · [界面测试](shared/src/jvmTest/kotlin/dev/example/markdown/MarkdownResourceTest.kt) · [Apache-2.0](LICENSE)

## 快速开始

将 UTF-8 编码的 `README.md` 放入模块的 `src/commonMain/composeResources/files/` 目录，在 `@Composable` 中调用组件。

```kotlin
MarkdownResource("files/README.md")
```

也可以直接使用字符串资源，随当前语言和资源环境切换。

```kotlin
MarkdownResource(Res.string.guide)
```

![Android 模拟器上的正文、深色模式和用法页](docs/preview.png)

## 接入现有项目

1. 在已启用 Compose Multiplatform 和 Compose 编译器插件的模块中，参考 [shared/build.gradle.kts](shared/build.gradle.kts) 配置依赖。示例使用 Kotlin 2.5.0 和 Compose Multiplatform 1.13.0。
2. 复制 [MarkdownResource.kt](shared/src/commonMain/kotlin/dev/example/markdown/MarkdownResource.kt) 到该模块的 `commonMain`，调整包名，将 `Res` 与 `allDrawableResources` 两个导入指向该模块生成的资源包。
3. 参考 [手记](shared/src/commonMain/composeResources/files/README.md) 和 [字符串资源](shared/src/commonMain/composeResources/values/strings.xml) 添加内容。长文可用 `MarkdownResource("files/README.md", Modifier.verticalScroll(rememberScrollState()))`，已有滚动容器时直接调用即可。

```kotlin
kotlin.sourceSets.commonMain.dependencies {
    implementation("org.jetbrains.compose.ui:ui:1.13.0")
    implementation("org.jetbrains.compose.foundation:foundation:1.13.0")
    implementation("org.jetbrains.compose.components:components-resources:1.13.0")
    implementation("org.jetbrains.compose.material3:material3:1.13.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
    implementation("com.mikepenz:multiplatform-markdown-renderer-m3:0.47.0")
}
```

## 直接调用第三方库

如果文件固定且只需渲染正文，导入 `com.mikepenz.markdown.m3.Markdown`、`com.mikepenz.markdown.model.rememberMarkdownState` 和模块生成的 `Res` 后，可省去封装。

```kotlin
Markdown(rememberMarkdownState { Res.readBytes("files/README.md").decodeToString() })
```

这行代码假定文件存在。需要包内图片、切换文件或处理读取失败时，使用上面的 `MarkdownResource`。

## 图片和加载状态

- `![湖泊](images/lake.png)` 读取相对当前文档目录的位图，字符串资源以 `files/` 为基准。
- `![山峰](drawable://peak)` 引用 `Res.drawable.peak`，资源名省略扩展名。
- 组件只加载包内插图，跳过网络图片和缺失的本地位图。普通网页链接可点击。
- 文档在后台读取和解析，切换资源时取消旧任务。可用 `MarkdownResource("files/help.md") { Text("帮助文档暂不可用") }` 自定义错误提示。

## 运行和验证

本示例使用 JDK 25、Gradle 9.9.2 和 Android SDK 37.2 验证。请配置 `JAVA_HOME` 和 `ANDROID_HOME`。在 Windows PowerShell 中执行以下命令，macOS 和 Linux 可将 `.\gradlew.bat` 换成 `./gradlew`。

```powershell
git clone https://github.com/Rune-cn/compose-markdown-resource.git
cd compose-markdown-resource

# 启动桌面示例
.\gradlew.bat :shared:run

# 运行测试并生成 Android 调试包
.\gradlew.bat :shared:jvmTest :androidApp:assembleDebug
```

Android 调试包位于 `androidApp/build/outputs/apk/debug/androidApp-debug.apk`，包名为 `dev.example.markdown.demo`，最低支持 API 24。测试覆盖单行渲染、文件和字符串、插图、路径边界、缺失文件恢复及页面切换。

## 许可与致谢

本项目采用 [Apache License 2.0](LICENSE)。资源读取使用 [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform)，Markdown 解析和排版依赖 [JetBrains Markdown](https://github.com/JetBrains/markdown) 和 [Mike Penz 的 Multiplatform Markdown Renderer](https://github.com/mikepenz/multiplatform-markdown-renderer)。仓库包含 [Gradle Wrapper](https://github.com/gradle/gradle)。
