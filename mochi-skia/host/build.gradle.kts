// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "ui.feice.mochi.skia.host"
    compileSdk = 36
    defaultConfig {
        minSdk = 23
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    explicitApi()
    androidTarget { compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
    jvm("desktop") { compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }

    sourceSets {
        androidMain.dependencies {
            api(project.dependencies.platform(libs.androidx.compose.bom))
            api(libs.androidx.activity.compose)
        }
        val desktopMain by getting {
            dependencies { api("androidx.compose.runtime:runtime:1.12.1") }
        }
        androidUnitTest.dependencies { implementation(libs.junit) }
    }
}
