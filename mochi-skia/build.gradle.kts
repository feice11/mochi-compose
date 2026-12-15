// Copyright (c) 2026 EarzuChan
// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: MIT

import com.android.build.api.artifact.SingleArtifact
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// 只复用 Hiro 已裁剪的 CMP、生命周期适配层和资源库。宿主代码从本地源码构建。
val hiroCompose by configurations.creating {
    isCanBeConsumed = false
    isTransitive = false
}
val unpackHiroCompose by tasks.registering(Sync::class) {
    from(hiroCompose.elements.map { zipTree(it.single()) }) {
        include("libs/*.jar", "classes.jar")
    }
    into(layout.buildDirectory.dir("hiro-compose-aar"))
}

// AGP 将所有内嵌库的 Kotlin 模块索引合并到 classes.jar。将索引放回编译路径，
// 不引入上游宿主类及其索引，避免与本地源码冲突。
val hiroLibraries by tasks.registering(Jar::class) {
    archiveFileName.set("hiro-cmp.jar")
    from(unpackHiroCompose.map { zipTree(it.destinationDir.resolve("classes.jar")) }) {
        include("META-INF/*.kotlin_module", "META-INF/**/LICENSE.txt")
        exclude("META-INF/hiro-compose.kotlin_module")
    }
    for (name in listOf("compose", "architecture-compose-adapters", "compose-resources")) {
        from(unpackHiroCompose.map { zipTree(it.destinationDir.resolve("libs/$name.jar")) }) {
            exclude("META-INF/MANIFEST.MF")
        }
    }
}

android {
    namespace = "me.earzuchan.hiro.compose"
    compileSdk = 36
    defaultConfig {
        minSdk = 28
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// AGP 的项目依赖会把 AAR 拆成多个产物，插件需要包含内嵌 CMP 库的完整 AAR。
androidComponents.onVariants { variant ->
    val archive = configurations.create("${variant.name}SkiaArchive") {
        isCanBeResolved = false
    }
    artifacts.add(archive.name, variant.artifacts.get(SingleArtifact.AAR))
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    compilerOptions.moduleName.set("hiro-compose")
    compilerOptions.optIn.add("me.earzuchan.hiro.log.HiroInternalApi")
}

val excludePwned = Action<ExternalModuleDependency> {
    exclude(group = "androidx.compose.runtime")
    exclude(group = "androidx.compose.ui")
    exclude(group = "org.jetbrains.compose.runtime")

    exclude(group = "androidx.lifecycle", module = "lifecycle-runtime-compose")
    exclude(group = "androidx.lifecycle", module = "lifecycle-viewmodel-compose")
    exclude(group = "androidx.lifecycle", module = "lifecycle-viewmodel-navigation3")

    exclude(group = "androidx.savedstate", module = "savedstate-compose")
}

val excludePwnedAndJvm = Action<ExternalModuleDependency> {
    excludePwned(this)

    exclude(group = "androidx.annotation")
    exclude(group = "androidx.collection")
}

// 插件会把共享入口和应用 UI 的 desktop 产物一起重定位，不能重复打进运行时。
val hostJar = evaluationDependsOn(":mochi-skia:host").tasks.named("desktopJar")

dependencies {
    compileOnly(files(hostJar))
    hiroCompose("me.earzuchan.hiro:compose:${libs.versions.hiro.get()}@aar")
    api(project(":mochi-skia:skia"))

    implementation("androidx.core:core:1.17.0")
    implementation("androidx.activity:activity:1.12.4", dependencyConfiguration = excludePwned)

    // CMP 相关依赖，经处理进Jar。坐标和版本基本跟随上游 CMP 所使用的来
    api(files(hiroLibraries))

    // 下面这些，不需要处理进Jar，一般不会导致冲突，Gradle一般能智能合并
    api("androidx.navigationevent:navigationevent:1.1.2", dependencyConfiguration = excludePwnedAndJvm)
    api("androidx.navigationevent:navigationevent-compose:1.1.2", dependencyConfiguration = excludePwnedAndJvm)
    api("androidx.annotation:annotation-jvm:1.10.0")
    api("androidx.collection:collection-jvm:1.6.0")
    api("org.jetbrains.kotlinx:kotlinx-serialization-core:1.7.3")
    runtimeOnly("org.jetbrains.kotlinx:atomicfu-jvm:0.28.0")

    // 基础状态类型由 Android 与 Hiro 共用，不属于 Hiro 接管模块
    api("androidx.savedstate:savedstate:1.4.0", dependencyConfiguration = excludePwned)
    api("androidx.lifecycle:lifecycle-runtime:2.11.0", dependencyConfiguration = excludePwned)
    api("androidx.lifecycle:lifecycle-viewmodel:2.11.0", dependencyConfiguration = excludePwned)
    api("androidx.lifecycle:lifecycle-viewmodel-savedstate:2.11.0", dependencyConfiguration = excludePwned)

    testImplementation(kotlin("test-junit"))
}
