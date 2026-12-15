// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

import ui.feice.mochi.skia.gradle.MochiSkiaExtension

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    id("ui.feice.mochi.skia") apply false
}

// 同一 Activity、UI 和打包选项，只切换 Skia 依赖，便于测量增量。
val androidXOnly = providers.gradleProperty("androidXOnly").isPresent
if (androidXOnly) {
    dependencies { implementation(project(":example-auto-ui")) }
} else {
    apply(plugin = "ui.feice.mochi.skia")
    configure<MochiSkiaExtension> { uiProject.set(":example-auto-ui") }
}

android {
    namespace = "ui.feice.mochi.demo.auto"
    compileSdk = 36
    defaultConfig {
        applicationId = "ui.feice.mochi.demo.auto"
        minSdk = 23
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        ndk.abiFilters += setOf("arm64-v8a", "x86_64")
        buildConfigField("boolean", "ANDROIDX_ONLY", androidXOnly.toString())
    }
    buildFeatures { buildConfig = true }
    packaging.jniLibs.useLegacyPackaging = true
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
}

kotlin {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
}
