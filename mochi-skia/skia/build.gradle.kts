// Copyright (c) 2026 EarzuChan
// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: MIT

import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

// Skiko 包装类、本机库和 ICU 数据须来自同一版 Hiro。EGL 和 View 宿主从源码编译。
val hiroSkia by configurations.creating {
    isCanBeConsumed = false
    isTransitive = false
}
val unpackHiroSkia by tasks.registering(Sync::class) {
    from(hiroSkia.elements.map { zipTree(it.single()) }) {
        include("classes.jar", "libs/skiko.jar", "assets/blackmamba.icu", "jni/**/*.so")
    }
    from(projectDir.parentFile) {
        include("LICENSE", "THIRD_PARTY_NOTICES.md", "licenses/**")
        into("resources/META-INF/hiro-skia")
    }
    into(layout.buildDirectory.dir("hiro-skia-aar"))
}

val skikoJar by tasks.registering(Jar::class) {
    archiveFileName.set("skiko.jar")
    from(unpackHiroSkia.map { zipTree(it.destinationDir.resolve("classes.jar")) }) {
        include("META-INF/skiko.kotlin_module")
    }
    from(unpackHiroSkia.map { zipTree(it.destinationDir.resolve("libs/skiko.jar")) }) {
        exclude("META-INF/MANIFEST.MF")
    }
}

android {
    namespace = "me.earzuchan.hiro.skia"
    compileSdk = 36
    defaultConfig {
        minSdk = 28
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    sourceSets.getByName("main") {
        jniLibs.srcDir(unpackHiroSkia.map { it.destinationDir.resolve("jni") })
        assets.srcDir(unpackHiroSkia.map { it.destinationDir.resolve("assets") })
        resources.srcDir(unpackHiroSkia.map { it.destinationDir.resolve("resources") })
    }
    packaging.jniLibs.keepDebugSymbols += "**/*.so"
}

// 旧版 Android sourceSets API 将生成目录转换为 File，需显式保留生产任务的依赖。
tasks.named("preBuild") { dependsOn(unpackHiroSkia) }

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    compilerOptions.moduleName.set("hiro-skia")
    compilerOptions.optIn.add("me.earzuchan.hiro.log.HiroInternalApi")
}

dependencies {
    hiroSkia("me.earzuchan.hiro:skia:${libs.versions.hiro.get()}@aar")
    api(files(skikoJar))
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
