// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "ui.feice.mochi.demo.effects"
    compileSdk = 36
    defaultConfig { minSdk = 23 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// 同一组页面也用于 example 的 AndroidX 对照入口和上游 example-hiro。
val sharedDemo by tasks.registering(Sync::class) {
    from(rootProject.file("example/src/main/java")) {
        include("**/demo/catalog/CatalogEntry.kt", "**/demo/common/DemoIcons.kt", "**/demo/common/DemoWidgets.kt")
        include(
            "**/demo/pages/MetaballPage.kt",
            "**/demo/pages/MaskPage.kt",
            "**/demo/pages/DropdownPage.kt",
            "**/demo/pages/SliderPage.kt",
        )
    }
    from(rootProject.file("example/src/debug/java")) { include("**/demo/Effects*.kt") }
    into(layout.buildDirectory.dir("generated/sharedDemo"))
}

kotlin {
    androidTarget { compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
    jvm("desktop") { compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
    sourceSets {
        commonMain {
            kotlin.srcDir(sharedDemo)
            dependencies {
                api(project(":mochi-skia:host"))
                implementation(project(":mochi-compose"))
                implementation(project(":mochi-icons"))
                implementation(project(":mochi-ios"))
                implementation(project(":mochi-nothing"))
            }
        }
    }
}
