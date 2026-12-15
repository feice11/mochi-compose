// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

plugins {
    kotlin("jvm") version "2.3.21"
    `java-gradle-plugin`
}

group = "ui.feice.mochi.skia"

kotlin {
    compilerOptions {
        languageVersion.set(org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_2_2)
        apiVersion.set(org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_2_2)
    }
}

dependencies {
    compileOnly("org.jetbrains.kotlin:kotlin-gradle-plugin-api:2.3.21")
    implementation("org.ow2.asm:asm:9.8")
    implementation("org.ow2.asm:asm-commons:9.8")
    testImplementation("junit:junit:4.13.2")
}

gradlePlugin {
    plugins {
        create("mochiSkia") {
            id = "ui.feice.mochi.skia"
            implementationClass = "ui.feice.mochi.skia.gradle.MochiSkiaPlugin"
        }
    }
}
