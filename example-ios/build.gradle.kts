// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/**
 * iOS 示例。页面取自 `:example` 的 commonMain，图片等 Skia 实现取自 `:example-desktop`，
 * 这里只写依赖 iOS 系统接口的部分。Xcode 工程由 app/project.yml 生成。
 */
val repository = rootProject.layout.projectDirectory
val nativeImports =
    "; import ui.feice.mochi.nativecompat.*; import kotlin.jvm.*; import kotlin.concurrent.Volatile; import kotlinx.coroutines.IO"

val syncExampleSources by tasks.registering(Sync::class) {
    from(repository.dir("example/src/commonMain/kotlin"))
    from(repository.dir("example-desktop/src/main/kotlin")) {
        include(
            "ui/feice/mochi/demo/common/DemoEffects.desktop.kt",
            "ui/feice/mochi/demo/DemoLocale.desktop.kt",
            "ui/feice/mochi/demo/DemoPhotos.kt",
            "ui/feice/mochi/demo/pages/vibrancy/PhotoDecoder.desktop.kt",
        )
    }
    into(layout.buildDirectory.dir("shared/kotlin"))
    filteringCharset = "UTF-8"
    val imports = nativeImports
    inputs.property("nativeImports", imports)
    filter { line: String ->
        when {
            line.startsWith("package ") -> line + imports

            // Kotlin/Native 的 String 不实现 java.io.Serializable，泛型上界放宽
            "fun <T" in line -> line.replace("T : Serializable", "T : Any").replace("S : Serializable", "S : Any")

            else -> line
        }
    }
}

val demoVersion = "0.1." + (System.getenv("GOO_VERSION_CODE") ?: property("EXAMPLE_VERSION_CODE"))
val generateVersion by tasks.registering {
    val version = demoVersion
    val target = layout.buildDirectory.file("shared/version/DemoVersion.kt")
    inputs.property("version", version)
    outputs.file(target)
    doLast {
        target.get().asFile.apply { parentFile.mkdirs() }
            .writeText("package ui.feice.mochi.demo\n\ninternal const val DemoVersionName = \"$version\"\n")
    }
}

// 图标、图片与 Nothing 字体，作为文件夹放进应用包
val syncAppResources by tasks.registering(Sync::class) {
    from(repository.dir("example/src/commonMain/composeResources")) {
        // 桌面端打包的 Noto，iOS 用系统字体
        exclude("files/font/**")
    }
    from(repository.dir("mochi-icons/src/androidMain/assets"))
    from(repository.dir("mochi-nothing/src/androidMain/assets"))
    from(repository.dir("mochi-nothing/src/androidMain/res")) {
        include("font/**")
        exclude("font/nothing_inter.ttf")
    }
    from(repository.dir("example-native/resources"))
    into(layout.buildDirectory.dir("app/mochi-resources"))
}

kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.compilations.named("main") {
            compileTaskProvider.configure { dependsOn(syncExampleSources, generateVersion) }
        }
        target.binaries.framework {
            baseName = "MochiDemo"
            isStatic = true
            binaryOption("bundleId", "ui.feice.mochi.demo.shared")
            freeCompilerArgs += "-Xprofile-phases"
            providers.gradleProperty("kn.args").orNull?.split(";")?.let { freeCompilerArgs += it }
        }
    }
    sourceSets {
        all {
            languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
            languageSettings.optIn("androidx.compose.ui.ExperimentalComposeUiApi")
            languageSettings.optIn("androidx.compose.ui.InternalComposeUiApi")
            languageSettings.optIn("androidx.compose.foundation.ExperimentalFoundationApi")
        }
        iosMain {
            kotlin.srcDir(syncExampleSources)
            kotlin.srcDir(layout.buildDirectory.dir("shared/version"))
            dependencies {
                implementation(project(":native-apple:mochi-compose"))
                implementation("org.jetbrains.androidx.navigationevent:navigationevent-compose:1.1.0")
                implementation("org.jetbrains.compose.ui:ui-backhandler:${libs.versions.composeMultiplatform.get()}")
            }
        }
    }
}

tasks.matching { it.name == "embedAndSignAppleFrameworkForXcode" }.configureEach { dependsOn(syncAppResources) }
