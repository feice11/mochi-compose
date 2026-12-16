// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm")
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

val shared = project(":example").layout.projectDirectory.dir("src/commonMain")
val demoVersion = "0.1." + (System.getenv("GOO_VERSION_CODE") ?: property("EXAMPLE_VERSION_CODE"))

kotlin {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    sourceSets.main { kotlin.srcDir(shared.dir("kotlin")) }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(project(":mochi-compose"))
    implementation(project(":mochi-nothing"))
    implementation(project(":mochi-ios"))
    implementation(project(":mochi-icons"))
    implementation(compose.desktop.currentOs)
    implementation("net.java.dev.jna:jna:5.14.0")
    implementation("org.jetbrains.compose.components:components-resources:${libs.versions.composeMultiplatform.get()}")
    implementation("org.jetbrains.compose.ui:ui-backhandler:${libs.versions.composeMultiplatform.get()}")
    testImplementation(libs.junit)
}

compose.resources {
    packageOfResClass = "ui.feice.mochi.demo.resources"
    customDirectory("main", provider { shared.dir("composeResources") })
    generateResClass = always
}

composeCompiler {
    stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("gradle/compose-stability.conf"))
}

tasks.jar {
    manifest.attributes["Implementation-Version"] = demoVersion
}

compose.desktop {
    application {
        mainClass = "ui.feice.mochi.demo.MainKt"
        jvmArgs += "-Dmochi.version=$demoVersion"
        nativeDistributions {
            targetFormats(TargetFormat.AppImage)
            packageName = "Mochi"
            windows {
                iconFile.set(project.file("mochi.ico"))
            }
            packageVersion = demoVersion
            modules("java.desktop", "jdk.unsupported", "jdk.localedata")
        }
    }
}
