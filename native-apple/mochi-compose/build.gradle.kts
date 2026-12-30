// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

/**
 * mochi-compose 的 iOS 版。源码直接取自各个库模块：commonMain 全部使用，desktopMain 只取依赖 Skia 的绘制实现，
 * JVM 接口由 Windows 原生版的兼容代码代替，这里只补 iOS 部分。原模块的构建与发布产物不受影响。
 */
val repository = rootProject.layout.projectDirectory
val nativeImports =
    "; import ui.feice.mochi.nativecompat.*; import kotlin.jvm.*; import kotlin.concurrent.Volatile; import kotlinx.coroutines.IO"

// 依赖 AWT、JVM 资源或桌面窗口的实现，由 src/iosMain 提供
val desktopOnlySources = listOf(
    "ui/feice/mochi/window/**",
    "ui/feice/mochi/nothing/**",
    "ui/feice/mochi/icons/IconPlatform.desktop.kt",
    "ui/feice/mochi/shape/FocusModality.desktop.kt",
    "ui/feice/mochi/effect/overscroll/WheelScrollInput.desktop.kt",
    "ui/feice/mochi/effect/overscroll/cresto/OverscrollRefreshRate.desktop.kt",
    "ui/feice/mochi/anim/**",
    "ui/feice/mochi/basic/SheetPlatform.desktop.kt",
    "ui/feice/mochi/basic/platform/SystemMenu.desktop.kt",
    "ui/feice/mochi/navigation/NavPlatform.desktop.kt",
    "ui/feice/mochi/theme/MochiWindowEffects.desktop.kt",
    "ui/feice/mochi/utils/OffscreenBackdrop.desktop.kt",
    "ui/feice/mochi/utils/OffscreenSurface.desktop.kt",
)

val libraryModules = listOf(
    "mochi-compose",
    "mochi-icons",
    "mochi-nothing",
    "mochi-ios",
    "mochi-m3",
    "mochi-nav-typed",
    "mochi-markdown",
    "mochi-navigation3",
)

fun Sync.mirror(sourceSet: String, target: String) {
    libraryModules.forEach { from(repository.dir("$it/src/$sourceSet/kotlin")) }
    include("**/*.kt")
    into(layout.buildDirectory.dir("library/$target"))
    filteringCharset = "UTF-8"
    val imports = nativeImports
    inputs.property("nativeImports", imports)
    // 接在 package 同一行，行号与原文件保持一致。文件自己导入过的留空行，否则重名报错
    filter { line: String ->
        when {
            line.startsWith("package ") -> line + imports
            line == "import kotlin.concurrent.Volatile" -> ""
            else -> line
        }
    }
}

val syncLibraryCommon by tasks.registering(Sync::class) { mirror("commonMain", "common") }
val syncLibrarySkia by tasks.registering(Sync::class) {
    mirror("desktopMain", "skia")
    exclude(desktopOnlySources)
}

// 这两个库的 iOS 版由更新的 Kotlin 编译，当前编译器读不了，用它们公开的源码包一起编译
val thirdPartySources: Configuration by configurations.creating { isTransitive = false }
dependencies {
    thirdPartySources("io.github.kyant0:backdrop:${libs.versions.backdropCmp.get()}:sources@jar")
    thirdPartySources("io.github.kyant0:shapes:1.2.1:sources@jar")
}
val syncThirdParty by tasks.registering(Sync::class) {
    from(provider { thirdPartySources.files.map { zipTree(it) } })
    include("commonMain/**/*.kt", "skikoMain/**/*.kt")
    into(layout.buildDirectory.dir("thirdParty"))
}

kotlin {
    compilerOptions.freeCompilerArgs.add("-Xcontext-parameters")
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.compilations.named("main") {
            compileTaskProvider.configure {
                dependsOn(syncLibraryCommon, syncLibrarySkia, syncThirdParty, ":mochi-compose:desktopCapsule")
            }
        }
    }
    sourceSets {
        all {
            languageSettings.optIn("androidx.compose.ui.ExperimentalComposeUiApi")
            languageSettings.optIn("androidx.compose.ui.InternalComposeUiApi")
            languageSettings.optIn("androidx.compose.foundation.ExperimentalFoundationApi")
            languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
            languageSettings.optIn("kotlin.experimental.ExperimentalNativeApi")
        }
        commonMain {
            kotlin.srcDir(syncLibraryCommon)
            kotlin.srcDir(layout.buildDirectory.dir("thirdParty/commonMain"))
            kotlin.srcDir(repository.dir("mochi-compose/build/generated/desktopCapsule"))
            kotlin.srcDir(repository.dir("native-win/mochi-compose/src/commonMain/kotlin"))
            dependencies {
                api(libs.kotlinx.collections.immutable)
                api(libs.kotlinx.serialization.core)
                implementation(libs.kotlinx.serialization.json)
                api(libs.cmp.ui)
                api(libs.cmp.foundation)
                api(libs.androidx.navigation3.runtime)
                implementation(libs.jetbrains.markdown)
                implementation(libs.androidx.graphics.shapes)
                implementation(libs.materialkolor.utilities)
                implementation("org.jetbrains.androidx.navigationevent:navigationevent-compose:1.1.0")
                implementation("org.jetbrains.compose.ui:ui-backhandler:${libs.versions.composeMultiplatform.get()}")
                implementation("org.jetbrains.kotlinx:atomicfu:0.28.0")
            }
        }
        iosMain {
            kotlin.srcDir(syncLibrarySkia)
            kotlin.srcDir(layout.buildDirectory.dir("thirdParty/skikoMain"))
        }
    }
}

composeCompiler {
    stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("gradle/compose-stability.conf"))
}
