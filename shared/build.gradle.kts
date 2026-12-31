plugins {
    kotlin("multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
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
            implementation("com.mikepenz:multiplatform-markdown-renderer-m3:0.47.0")
        }
        jvmMain.dependencies {
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.11.0")
        }
        jvmTest.dependencies {
            implementation("junit:junit:4.13.2")
            implementation("org.jetbrains.compose.ui:ui-test:1.13.0")
        }
    }
}

compose.resources {
    packageOfResClass = "dev.example.markdown.resources"
}

compose.desktop {
    application {
        mainClass = "dev.example.markdown.MainKt"
    }
}
