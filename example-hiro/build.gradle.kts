// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

plugins {
    alias(libs.plugins.hiro)
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "ui.feice.mochi.demo.hiro"
    compileSdk = 36
    defaultConfig {
        applicationId = "ui.feice.mochi.demo.hiro"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        ndk.abiFilters += setOf("arm64-v8a", "x86_64")
    }
    packaging.jniLibs.useLegacyPackaging = true
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

val sharedDemo by tasks.registering(Sync::class) {
    from(rootProject.file("example/src/main/java")) {
        include("**/demo/DemoLanguage.kt", "**/demo/DemoSpanish*.kt", "**/demo/DemoStrings*.kt")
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
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    sourceSets.getByName("main").kotlin.srcDir(sharedDemo)
}

// 同仓库的 Android 项目依赖会优先匹配 AAR。这里直接用 desktopJar，避免带入 AndroidX Compose。
val mochiJars = listOf("mochi-compose", "mochi-icons", "mochi-ios", "mochi-nothing").map {
    evaluationDependsOn(":$it").tasks.named("desktopJar")
}

dependencies {
    implementation(files(mochiJars))
    implementation(libs.hiro.compose)
    implementation(libs.androidx.activity.core)
    implementation(libs.kyant.backdropCmp)
    implementation(libs.androidx.graphics.shapes)
    implementation(libs.kotlinx.collections.immutable)
    implementation(libs.materialkolor.utilities)
}
