plugins {
    kotlin("multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

val markdownFile = providers.gradleProperty("markdownFile")
if (markdownFile.isPresent) {
    // Compose's Android asset copy keeps files deleted from the source directory.
    // Keep every preview intermediate, including the AAR, out of normal builds.
    layout.buildDirectory.set(layout.projectDirectory.dir("build-preview"))
}

kotlin {
    android {
        namespace = "dev.example.markdown"
        compileSdk {
            version = release(37) { minorApiLevel = 2 }
        }
        minSdk = 24
        androidResources.enable = true
    }
    jvm()

    sourceSets {
        commonMain.dependencies {
            implementation("org.jetbrains.compose.ui:ui:1.13.0")
            implementation("org.jetbrains.compose.foundation:foundation:1.13.0")
            implementation("org.jetbrains.compose.components:components-resources:1.13.0")
            implementation("org.jetbrains.compose.material3:material3:1.13.0")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
            implementation("io.github.huarangmeng:markdown-renderer:1.8.1") {
                // Images come exclusively from Compose Resources.
                exclude(group = "io.coil-kt.coil3", module = "coil-network-ktor3")
                exclude(group = "io.ktor")
                // Compose UI already supplies its matching Skiko runtime.
                exclude(group = "org.jetbrains.skiko", module = "skiko")
            }
        }
        jvmMain.dependencies {
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.11.0")
        }
        jvmTest.dependencies {
            implementation("junit:junit:4.13.2")
            implementation("org.jetbrains.compose.ui:ui-test:1.13.0")
        }
        if (markdownFile.isPresent) {
            // Optional assertions for private documents stay outside version control.
            jvmTest.get().kotlin.srcDir("src/localPreviewTest/kotlin")
        }
    }
}

compose.resources {
    packageOfResClass = "dev.example.markdown.resources"
    markdownFile.orNull?.let { path ->
        val document = rootProject.file(path)
        require(document.isFile) { "Expected -PmarkdownFile to point to a Markdown file" }
        val stage = tasks.register<Sync>("stageLocalMarkdown") {
            from("src/commonMain/composeResources")
            from(document) {
                into("files")
                rename { "local-preview.md" }
            }
            into(layout.buildDirectory.dir("localPreview"))
        }
        customDirectory("commonMain", layout.dir(stage.map { it.destinationDir }))
    }
}

tasks.named<Test>("jvmTest") {
    if (markdownFile.isPresent) {
        val file = rootProject.file(markdownFile.get())
        inputs.file(file)
        systemProperty("markdownFile", file.absolutePath)
    } else {
        exclude("**/LocalPreviewTest.class")
    }
    if (providers.gradleProperty("markdownSpecs").isPresent) {
        val specs = rootProject.layout.buildDirectory.dir("specs").get().asFile
        inputs.file(specs.resolve("input.tsv"))
        outputs.file(specs.resolve("actual.tsv"))
        systemProperty("markdownSpecs", specs.absolutePath)
    } else {
        exclude("**/SpecTest.class")
    }
}

compose.desktop {
    application {
        mainClass = "dev.example.markdown.MainKt"
        if (markdownFile.isPresent) jvmArgs += listOf("-Dmarkdown.preview=true")
    }
}
