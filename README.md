# Compose Markdown Resource

在 Compose Multiplatform 中用一行 Kotlin 渲染包内 Markdown。示例工程包含 Android 和桌面 JVM 两个目标，使用 Material 3，跟随明暗主题。

```kotlin
MarkdownResource("files/README.md")
```

将 UTF-8 文件放到模块的 `src/commonMain/composeResources/files/README.md`。在 `@Composable` 中调用，文件路径也可以省略 `files/` 前缀。对于国际化的短文案，直接传入字符串资源。

```kotlin
MarkdownResource(Res.string.guide)
```

![演示应用的浅色手记、深色手记和用法页](docs/preview.png)

[入口](shared/src/commonMain/kotlin/dev/example/markdown/MarkdownResource.kt) · [示例](shared/src/commonMain/kotlin/dev/example/markdown/Example.kt) · [维护交接](docs/HANDOVER_CN.md) · [规范测试](docs/conformance.md) · [开源许可](LICENSE)

## 直接显示字符串

编辑器、笔记和从本地读取的文本都可以直接传入正文。内容变化时会取消旧的载入任务，先前的预览不会短暂出现在新文档里。读取包内文件仍可使用 `MarkdownResource`。

```kotlin
MarkdownText(source = noteBody, modifier = Modifier.fillMaxSize())
```

行内代码按可用宽度折行。围栏代码保留源行、中文注释与缩进，横向滑动查看长行，点击「复制」取得完整代码。常规表格按列中最宽的内容排版，表头随表体一起横向滑动。需要指定换行时可以在单元格中写 `<br>`。

## 选择语法

| 传入的模式 | 使用场景 |
|---|---|
| `MarkdownDialect.CommonMark` | 按 CommonMark 0.31.2 解析，保留普通文本中的裸网址和任务标记 |
| `MarkdownDialect.GFM` | 表格、任务列表、删除线、自动链接、受限 HTML 标签过滤 |
| `MarkdownDialect.Extended`（默认） | 在 GFM 功能上增加目录、脚注、定义列表、缩写、Emoji、上下标、数学公式和图表等，HTML 注释采用较新的 CommonMark 规则 |

```kotlin
MarkdownResource("files/help.md", MarkdownDialect.CommonMark)
MarkdownResource(Res.string.guide, MarkdownDialect.GFM)
MarkdownResource("files/guide.md", Modifier.fillMaxWidth()) { Text("文档读取失败") }
```

有高度约束时组件使用内部滚动，可直接点击目录、页内锚点和脚注。放在外部垂直滚动布局中会改用静态排版，文档跳转需要内部滚动。长文建议给组件有界高度。宽表、代码和块级公式支持横向滚动。

## 接入项目

1. 配置 Compose Multiplatform、Compose 编译器和资源插件。参照 [shared/build.gradle.kts](shared/build.gradle.kts) 的 `commonMain.dependencies` 与排除项，保留与当前 Compose 匹配的 Skiko。桌面 JVM 还需要 `kotlinx-coroutines-swing`。
2. 复制 [commonMain 中的组件文件](shared/src/commonMain/kotlin/dev/example/markdown/) 到自己的模块，包括 `MarkdownResource.kt`、`MarkdownDialect.kt`、`MarkdownRules.kt`、`GfmTables.kt`、`GfmAutolinks.kt`、`ResourcePresentation.kt`、`ReadingCode.kt` 和 `ReadingTable.kt`。`Example.kt` 只用于演示。
3. 将 `Res` 与 `allDrawableResources` 的导入改成该模块生成的资源包。样例在 `compose.resources` 中指定 `dev.example.markdown.resources`。资源目录见 [示例文档](shared/src/commonMain/composeResources/files/README.md) 和 [字符串资源](shared/src/commonMain/composeResources/values/strings.xml)。

### 图片、链接和扩展

- `![湖泊](images/lake.png)` 相对于当前文档目录，字符串资源以 `files/` 为根。可用 `../` 返回父目录，路径限于 `files/` 内。同一文档的重复位图共用解码结果。
- `![山峰](drawable://peak)` 使用 `Res.drawable.peak`。只有包内图片会加载。远程或缺失的图片显示替代文字，若没有替代文字则尝试标题。
- 允许点击 HTTP、HTTPS、邮件链接和文档内的 `#锚点`。相对文档链接未接入导航。包内 HTML 由 Compose 原生组件呈现，支持部分表格、行内样式和 `details/summary` 折叠等，不执行脚本。
- 默认模式识别已闭合且含键值的 YAML 或 TOML 文档头，以及 `[TOC]` 和 `[[toc]]`。`~word~` 表示删除线，`H~2~O` 表示下标。
- 公式和图表按底层库支持的语法绘制。Mermaid 流程图里，简单的同起点、同终点的多条带标签箭头通过中间节点分隔文字。该处理只影响显示，原始资源保持不变。
- 示例在后台读取并解析文档，切换资源时取消旧任务。图片预解码会占用内存，建议控制包内位图的分辨率和数量。

## 本地运行

示例使用 JDK 25、Gradle 9.9.2、Kotlin 2.5.0、Compose Multiplatform 1.13.0、Android SDK 37.2 和 Build Tools 37.0.0。设置 `JAVA_HOME`、`ANDROID_HOME` 后，在项目根目录执行。macOS 或 Linux 可将 `.\gradlew.bat` 换成 `./gradlew`。

```powershell
.\gradlew.bat :shared:run
.\gradlew.bat :shared:jvmTest :androidApp:assembleDebug :androidApp:lintDebug
```

Android 最低支持 API 24。普通版包名为 `dev.example.markdown.demo`，APK 在 `androidApp/build/outputs/apk/debug/androidApp-debug.apk`。

### 用自己的 Markdown 测试

```powershell
.\gradlew.bat :shared:jvmTest :androidApp:assembleDebug "-PmarkdownFile=D:/docs/sample.md"
.\gradlew.bat :shared:run "-PmarkdownFile=D:/docs/sample.md"
```

参数可以是绝对路径或相对工程根目录的路径。只打包该文件，旁边的图片需要另行放进资源目录。压测版多一个“压测”页，启动时直接打开。测试会核对文件内容并绘制 320 dp 视口。如需补充私有断言，可放入已被 Git 忽略的 `shared/src/localPreviewTest/kotlin/`，只有传入 `-PmarkdownFile` 时会编译它们。

**压测 APK 包含所选文档的完整明文。** 它的包名为 `dev.example.markdown.demo.preview`，可与普通版并存。压测构建的中间文件和产物都放在各模块的 `build-preview/` 下，压测 APK 在 `androidApp/build-preview/export/markdown-preview-debug.apk`。去掉参数后构建普通版。

## 如何复核规范结果

使用 Python 3.10+。首次运行下载两套公开规范并校验 SHA-256 和用例编号。测试路径经由组件的同一语法解析器。HTML 序列化用于与规范比较，界面仍由 Compose 排版。

```powershell
python scripts/specs.py
python scripts/verify_builds.py
```

- `scripts/specs.py` 的报告在 `build/specs/report.md`，逐例输入、期望、实际结果和视口尺寸在 `build/specs/results.json`。`--report` 只重新比对已有结果。`--strict-fixed` 在固定模式存在差异时也返回非零退出码。
- `scripts/verify_builds.py` 顺序构建普通版、临时压测版、普通版，逐次解包验证资源隔离。可加 `--file` 指定 UTF-8 文档。依赖和规范缓存齐备后，两个脚本都可传 `--offline`。
- 可选的 [独立对照脚本](scripts/compare_cmark.py) 使用 `cmarkgfm==2025.10.22`，执行 `python scripts/compare_cmark.py` 后查看 `build/specs/reference.json`。

| 官方用例集 | 数量 | 按章节 HTML 等价 | 固定对应模式 HTML 等价 | 默认 Extended HTML 等价 |
|---|---:|---:|---:|---:|
| [CommonMark 0.31.2](https://spec.commonmark.org/0.31.2/) | 652 | 652 | 652 | 643 |
| [GFM 0.29-gfm](https://github.github.com/gfm/) | 677 | 677 | 669 | 667 |

CommonMark 模式逐字一致 652 例。按章节测试 GFM 时，仅在扩展章节启用扩展，675 例逐字一致，另 2 例为复选框属性顺序和空元素写法差异。固定 GFM 模式始终开启扩展，受限标签过滤与裸链接识别使 8 个基础章节示例有差异。默认模式另有两例使用不同版本的 HTML 注释规则。28 个 GFM 扩展示例在 GFM 与默认模式下均等价。

每个示例分别在对应固定模式和默认模式进行 320 dp 排版，非空视口抓图检查。抓图验证绘制过程，未做跨浏览器像素对比。详见[分章节统计和差异编号](docs/conformance.md)。

## 许可证

本项目采用 [Apache License 2.0](LICENSE)。依赖 [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform) 和 [huarangmeng/Markdown](https://github.com/huarangmeng/Markdown)（`markdown-renderer:1.8.1`，[MIT 许可](shared/src/commonMain/composeResources/files/licenses/huarangmeng-MIT.txt)）。构建使用 [Gradle Wrapper](https://github.com/gradle/gradle)。
