# Compose Markdown Resource 维护交接

更新于 2027-01-01，适用于 `main` 的 Android 演示版 1.2（versionCode 3）和桌面 JVM 示例。项目按[源码接入](../README.md#接入项目)，两个入口共用 `shared` 模块。Android 最低 API 24，目标 API 37。当前工程只配置了 Android 和桌面 JVM。

## 从干净检出开始

在 Windows PowerShell 中执行。准备 JDK 25、Android SDK Platform 37.2 和 Build Tools 37.0.0，将 `JAVA_HOME` 与 `ANDROID_HOME` 指向对应安装目录。规范脚本需要 Python 3.10 以上版本。首次构建需要联网。已有工作区可以直接从 `git status` 开始。

```powershell
git clone https://github.com/Rune-cn/compose-markdown-resource.git
Set-Location .\compose-markdown-resource
git status --short --branch
.\gradlew.bat --version
.\gradlew.bat :shared:jvmTest :androidApp:assembleDebug :androidApp:lintDebug
```

检查 Gradle 输出中的 JVM 版本。普通构建基线为 29 项 JVM 回归测试通过、Lint 无问题。测试结果在 `shared/build/reports/tests/jvmTest/index.html`，Android 报告在 `androidApp/build/reports/lint-results-debug.html`。macOS 和 Linux 用 `./gradlew`。

| 要检查的内容 | 操作与预期 |
|---|---|
| 桌面 | 执行 `.\gradlew.bat :shared:run`。在「手记」与「用法」之间切换，检查湖泊位图和山峰矢量图，调整窗口宽度后复查。 |
| Android 普通版 | 安装 `androidApp/build/outputs/apk/debug/androidApp-debug.apk`。包名 `dev.example.markdown.demo`，仅有「手记」和「用法」。切换系统明暗主题后检查正文和代码块。 |
| Android 压测版 | 用下文的 `-PmarkdownFile` 构建。包名带 `.preview`，首次打开进入「压测」。两个应用可以同时安装。 |

## 改动入口

```kotlin
MarkdownResource("files/README.md")
MarkdownResource(Res.string.guide, MarkdownDialect.GFM)
MarkdownText(source = noteBody)
```

`files/` 下的文件按 UTF-8 读取。短文案使用字符串资源以跟随语言切换。默认方言为 `Extended`，严格校对 CommonMark 文档时显式传 `MarkdownDialect.CommonMark`。

| 维护任务 | 首先查看 |
|---|---|
| 加载、取消、资源路径、点击和滚动 | [MarkdownResource.kt](../shared/src/commonMain/kotlin/dev/example/markdown/MarkdownResource.kt) 的 `ResourceDocument`、`DocumentContent` 和 `localFile` |
| 方言、元数据、标题锚点 | [MarkdownDialect.kt](../shared/src/commonMain/kotlin/dev/example/markdown/MarkdownDialect.kt) 的 `parseDocument`、`headingTargets` |
| 修改语法树或处理行内边界 | [MarkdownRules.kt](../shared/src/commonMain/kotlin/dev/example/markdown/MarkdownRules.kt)、[GfmTables.kt](../shared/src/commonMain/kotlin/dev/example/markdown/GfmTables.kt)、[GfmAutolinks.kt](../shared/src/commonMain/kotlin/dev/example/markdown/GfmAutolinks.kt) |
| 位图尺寸、替代文字、Mermaid 标签 | [ResourcePresentation.kt](../shared/src/commonMain/kotlin/dev/example/markdown/ResourcePresentation.kt) 的 `preparePage` 和 `routeParallelLabels` |
| 演示界面与资源 | [Example.kt](../shared/src/commonMain/kotlin/dev/example/markdown/Example.kt)、[资源目录](../shared/src/commonMain/composeResources/) |
| 切换预览构建、升级依赖 | [shared 配置](../shared/build.gradle.kts)、[Android 配置](../androidApp/build.gradle.kts)、[插件版本](../build.gradle.kts) |

`parseDocument` 是界面和规范测试共用的解析入口。`preparePage` 另做显示处理，先收集图片引用，成功解码位图后再按可用宽度计算尺寸。把纯显示调整留在显示层，避免改变语法测试的结果。升级 `markdown-renderer` 时同时检查 Skiko 与网络依赖排除项及 [MIT 许可](../shared/src/commonMain/composeResources/files/licenses/huarangmeng-MIT.txt)。

## 中文代码与表格

- `MarkdownText(source)` 为内存字符串入口。和两个资源入口一样，通过 `ResourceDocument` 在后台解析，使用同一套离线图片和链接规则。内容切换用 `key` 隔离。只在显示阶段去掉开头的一个 BOM。
- [ReadingCode.kt](../shared/src/commonMain/kotlin/dev/example/markdown/ReadingCode.kt) 注册 `InlineCode` 与 `CodeBlock` 替换项。行内代码按当前密度、实际字体与左右内边距测量。围栏代码按真实字形排版，显示时只移走末尾一个换行，复制使用完整代码。高亮文本与输入不一致时回退到等宽原文。超过 32,768 个 UTF-16 单元的块跳过高亮。
- 超过 200 行的代码、超过 32,768 个单元的代码或尺寸特别大的代码使用有界列表，可在代码区内上下滑动。常规源行保持横向滚动。为避开 Compose 测量上限，超过 16,000 像素的超长源行和单元格可折行。超长行内代码在 12,000 像素高度后内部滚动。
- [ReadingTable.kt](../shared/src/commonMain/kotlin/dev/example/markdown/ReadingTable.kt) 在 `ResourcePresentation` 中读取处理过的 GFM 行和单元格。常规表格占用原位置的一个显示块，按同一列最长的排版结果定宽，窄表均分剩余空间。显式 `<br>` 保留换行，转义竖线、链接、对齐、粗斜体、删除线、高亮和行内代码保留。含公式、脚注、图片等特殊控件的表格继续交给原生表格组件，仍可能自动折行。
- 这些布局规则只应用于显示。`parseDocument` 的 HTML、代码原文及规范对比不读取显示替换项。不要把用于排版的文档拿来导出 HTML。`ResourcePage.tables` 和 `document` 必须来自同一次解析，读完位图后的第二次解析会重建表格集合。
- [ReadingLayoutTest](../shared/src/jvmTest/kotlin/dev/example/markdown/ReadingLayoutTest.kt) 在 220 dp 宽度下检查中文末字、自然列宽、复制入口和第 351 行。另测文本切换、BOM、转义、内联样式和标题位置。Android 上用「手记」末尾的路线记录与示例检查横向滑动，点击复制后核对剪贴板。

## 复核规范与回归

在工程根目录执行以下命令。第一条会校验规范文件的 SHA-256 和编号，再由 [SpecTest.kt](../shared/src/jvmTest/kotlin/dev/example/markdown/SpecTest.kt) 运行全部示例。第二条用临时文档连续构建普通版、压测版、普通版并解包核对。

```powershell
python scripts/specs.py
python scripts/verify_builds.py
```

| HTML 等价检查 | 固定对应方言 | 默认 Extended | 按章节启用扩展 |
|---|---:|---:|---:|
| CommonMark 0.31.2 | 652/652 | 643/652 | 652/652 |
| GFM 0.29-gfm | 669/677 | 667/677 | 677/677 |

- 固定 GFM 对全部章节应用扩展。第 140、141、142、145、147 例有标签过滤差异，第 617、620、621 例有裸链接差异。28 个扩展示例全部等价。默认模式另有第 649、650 例的 HTML 注释差异。按章节统计只在扩展章节打开扩展。
- `scripts/specs.py` 默认在按章节检查失败时返回非零值。`--strict-fixed` 还会检查固定模式，按当前基线会返回非零值。日常回归应对比[分章节基线](conformance.md)和新生成的 `build/specs/report.md`，核对差异编号，避免只看总数。
- 在 `build/specs/results.json` 按 `suite` 和 `example` 定位输入。`html` 是预期值，`actual`、`fixed_actual` 和 `extended_actual` 分别为三种结果。`--report` 复用上次输出，改动代码后要重跑完整脚本。
- 1,329 个示例分别在固定和默认两种模式以 320 dp 排版，共 2,658 次。每轮 1,318 个非空视口完成抓图，11 个零高度。HTML 等价和绘制成功各自验证不同环节，像素、点击和滚动仍需人工复核。

## 用本地文档排查

将第一行路径换成自己的 UTF-8 文档，保留引号以兼容空格。文件可以放在仓库外。

```powershell
$document = (Resolve-Path -LiteralPath 'D:\docs\sample.md').Path
.\gradlew.bat :shared:jvmTest :androidApp:assembleDebug "-PmarkdownFile=$document"
.\gradlew.bat :shared:run "-PmarkdownFile=$document"
```

`LocalPreviewTest` 校验包内文档与原文件逐字节相同，并绘制 320 dp 视口。专用断言可放在 `shared/src/localPreviewTest/kotlin/`，只有指定文档时才会编译。只复制所选文档，旁边的图片不会自动复制。

**压测 APK 含全文。** 输出在 `androidApp/build-preview/export/markdown-preview-debug.apk`。两个模块分别用 `build/` 和 `build-preview/` 隔离普通版与压测版，保留这项隔离以防旧资源残留。去掉 `-PmarkdownFile` 后再构建普通版。提交前用 `git diff --cached --name-only` 检查清单，保留本地原文、专用断言、截图报告、构建产物和签名文件在仓库之外。

## 常见问题与下一步

- **目录点击后没有跳转**。检查父布局的高度。给组件有界高度，让它管理滚动。外层纵向滚动容器会使文档采用静态排版。
- **图片仅显示文字**。先核对文档所在目录、文件名大小写和 `drawable://` 名称。资源路径必须留在 `files/` 内。远程图片只显示替代文字或标题。相对路径文档链接尚未接入路由。
- **规范源校验失败**。先核查 [specs.py](../scripts/specs.py) 中的版本、下载内容和 GFM 提取结果，确认编号连续后再评估是否更新校验值。缓存齐备后可加 `--offline`，它只控制 Gradle 的联网行为。
- **准备下次改动**。先在 [JVM 测试目录](../shared/src/jvmTest/kotlin/dev/example/markdown/) 补最小复现，再跑回归和规范检查。涉及资源或打包时加跑隔离脚本。优先补充真机长文滚动、宽表和大图内存测试，现有 Android 验证环境为 API 35、37 模拟器。
