// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

import org.gradle.api.tasks.Copy

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    mingwX64 {
        binaries {
            executable {
                baseName = "MochiNative"
                entryPoint = "ui.feice.mochi.demo.nativewin.main"
                linkerOpts("-Wl,--subsystem,windows")
            }
        }
    }

    sourceSets {
        all {
            languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
            languageSettings.optIn("androidx.compose.ui.ExperimentalComposeUiApi")
        }
        val mingwX64Main by getting {
            dependencies {
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
                implementation("org.jetbrains.compose.runtime:runtime:1.12.2")
                implementation(project(":native-win:compose-ui"))
                implementation(project(":native-win:compose-foundation"))
                implementation(project(":native-win:mochi-compose"))
            }
        }
    }
}

val skikoProject = project(":native-win:skiko")
val skikoDistDir = skikoProject.layout.buildDirectory.dir("native-dist")

listOf("Debug", "Release").forEach { buildVariant ->
    val lower = buildVariant.lowercase()
    val copyTask = tasks.register<Copy>("copySkikoRuntime${buildVariant}MingwX64") {
        dependsOn(":native-win:skiko:buildSkikoWindowsDll")
        from(skikoDistDir) {
            include("skiko-windows-x64.dll", "icudtl.dat")
        }
        into(layout.buildDirectory.dir("bin/mingwX64/${lower}Executable"))
    }
    tasks.matching { it.name == "link${buildVariant}ExecutableMingwX64" }.configureEach {
        finalizedBy(copyTask)
    }
    tasks.matching { it.name == "run${buildVariant}ExecutableMingwX64" }.configureEach {
        dependsOn(copyTask)
    }
}
