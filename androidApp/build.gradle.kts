import com.android.build.api.artifact.SingleArtifact

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val localPreview = providers.gradleProperty("markdownFile").isPresent
if (localPreview) {
    layout.buildDirectory.set(layout.projectDirectory.dir("build-preview"))
}

android {
    namespace = "dev.example.markdown.demo"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "dev.example.markdown.demo"
        minSdk = 24
        targetSdk = 37
        versionCode = 3
        versionName = "1.2"
        if (localPreview) applicationIdSuffix = ".preview"
        manifestPlaceholders["appLabel"] = if (localPreview) "Markdown 压测" else "Markdown 预览"
        buildConfigField("boolean", "LOCAL_PREVIEW", localPreview.toString())
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":shared"))
    implementation("androidx.activity:activity-compose:1.13.0")
}

// AGP can remove the previous packageDebug output when changing build directories.
// Keep the requested preview available even after returning to the demo build.
if (localPreview) {
    androidComponents.onVariants(androidComponents.selector().withBuildType("debug")) { variant ->
        val apk = variant.artifacts.get(SingleArtifact.APK)
        val export = tasks.register<Copy>("exportMarkdownPreview") {
            from(apk) {
                include("*.apk")
                rename { "markdown-preview-debug.apk" }
            }
            into(layout.buildDirectory.dir("export"))
        }
        tasks.matching { it.name == "assembleDebug" }.configureEach { dependsOn(export) }
    }
}
