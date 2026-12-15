// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

pluginManagement {
    includeBuild("mochi-skia-gradle-plugin")
    repositories {
        maven("https://earzuchan.github.io/Maven/") {
            content { includeGroupByRegex("me[.]earzuchan[.]hiro([.].*)?") }
        }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven("https://earzuchan.github.io/Maven/") {
            content { includeGroupByRegex("me[.]earzuchan[.]hiro([.].*)?") }
        }
        google()
        mavenCentral()
    }
}
rootProject.name = "mochi"
include(":mochi-compose", ":example", ":example-hiro")
include(":mochi-skia", ":mochi-skia:skia", ":mochi-skia:host")
include(":example-auto", ":example-auto-ui")
include(":mochi-nothing")
include(":mochi-ios")
include(":mochi-material3")
include(":mochi-icons")
include(":mochi-lint")
// 键盘、独立输入法、扫描应用和人声分离转换器：按目录是否存在动态加入，公开仓库和 CI 无对应目录时不编译
listOf("mochi-keyboard", "mochi-ime", "mochi-scan", "mochi-vocal").filter {
    file("$it/build.gradle.kts").exists()
}.forEach { include(":$it") }
// 宣传片镜头渲染（只在本地用，-Ppromo 时才加入，CI 不编译）
if (providers.gradleProperty("promo").isPresent) {
    include(":promo-shots")
    project(":promo-shots").projectDir = file("promo/shots")
}
