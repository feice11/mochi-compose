// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

import java.io.File
import java.io.RandomAccessFile
import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm")
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

val shared = project(":example").layout.projectDirectory.dir("src/commonMain")
val demoVersion = "0.1." + (System.getenv("GOO_VERSION_CODE") ?: property("EXAMPLE_VERSION_CODE"))

fun isExecutableInUse(file: File): Boolean {
    if (!file.exists()) return false
    return try {
        RandomAccessFile(file, "rw").use { raf ->
            val lock = raf.channel.tryLock()
            if (lock == null) {
                true
            } else {
                lock.release()
                false
            }
        }
    } catch (_: Throwable) {
        true
    }
}

val defaultBinariesDir = layout.buildDirectory.dir("compose/binaries")
val fallbackBinariesDir = layout.buildDirectory.dir("compose/binaries-next")
val customPackageOut = providers.gradleProperty("mochi.packageOutputDir").orNull
val selectedBinariesDir = when {
    !customPackageOut.isNullOrBlank() -> layout.projectDirectory.dir(customPackageOut)
    isExecutableInUse(defaultBinariesDir.get().file("main/app/Mochi/Mochi.exe").asFile) -> fallbackBinariesDir.get()
    else -> defaultBinariesDir.get()
}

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

val commonGcAndHeapArgs = listOf(
    "-Xms32m",
    "-Xmx192m",
    "-XX:+UseG1GC",
    "-XX:MaxGCPauseMillis=8",
    "-XX:G1PeriodicGCInterval=10000",
    "-XX:MinHeapFreeRatio=15",
    "-XX:MaxHeapFreeRatio=35",
    "-XX:+UseStringDeduplication",
)

compose.desktop {
    application {
        mainClass = "ui.feice.mochi.demo.MainKt"
        jvmArgs += commonGcAndHeapArgs
        jvmArgs += listOf(
            "-Xshare:auto",
            "-XX:SharedArchiveFile=\$APPDIR/mochi-app.jsa",
            "-Dskiko.renderApi=DIRECT3D",
            "-Dskiko.gpu.resourceCacheLimit=67108864",
            "-Dmochi.version=$demoVersion",
        )
        nativeDistributions {
            outputBaseDir.set(selectedBinariesDir)
            targetFormats(TargetFormat.AppImage)
            packageName = "Mochi"
            includeAllModules = false
            windows {
                iconFile.set(project.file("mochi.ico"))
            }
            packageVersion = demoVersion
            modules("java.desktop", "java.instrument", "java.logging", "jdk.unsupported", "jdk.localedata")
        }
    }
}

tasks.matching { it.name == "packageAppImage" || it.name == "createDistributable" }.configureEach {
    doLast {
        val appRoot = selectedBinariesDir.asFile.walkTopDown()
            .firstOrNull { it.isDirectory && it.name == "Mochi" && File(it, "Mochi.exe").isFile && File(it, "runtime").isDirectory }
            ?: return@doLast
        val javaHome = File(System.getProperty("java.home"))
        val isWin = System.getProperty("os.name").lowercase().contains("win")
        val exeSuffix = if (isWin) ".exe" else ""
        val jlinkExe = File(javaHome, "bin/jlink$exeSuffix")
        if (!jlinkExe.isFile) return@doLast

        val runtimeDir = File(appRoot, "runtime")
        val slimRuntimeDir = File(appRoot, "runtime-slim")
        slimRuntimeDir.deleteRecursively()

        // 1. 使用 jlink 仅保留 jdeps 扫描出的最小必需模块并裁剪为中/英/西三语区域数据、剥离调试符号并启用 zip-6 压缩
        val jlinkProc = ProcessBuilder(
            jlinkExe.absolutePath,
            "--module-path",
            File(javaHome, "jmods").absolutePath,
            "--add-modules",
            "java.base,java.desktop,java.instrument,java.logging,jdk.unsupported,jdk.localedata",
            "--include-locales=en,zh,es",
            "--strip-debug",
            "--no-man-pages",
            "--no-header-files",
            "--compress=zip-6",
            "--output",
            slimRuntimeDir.absolutePath,
        ).inheritIO().start()
        check(jlinkProc.waitFor() == 0) { "jlink slim runtime failed" }

        runtimeDir.deleteRecursively()
        check(slimRuntimeDir.renameTo(runtimeDir)) { "Failed to replace runtime with slim jlink image" }

        // 2. 按 Mochi.cfg 中完全一致的 classpath 顺序离屏预热首帧类列表，并合并生成单文件静态 AppCDS 归档 (mochi-app.jsa)
        val bundledJava = File(runtimeDir, "bin/java$exeSuffix")
        val appDir = File(appRoot, "app")
        val cfgFile = File(appDir, "Mochi.cfg")
        val appJsa = File(appDir, "mochi-app.jsa")
        appJsa.delete()
        if (cfgFile.isFile) {
            val cpEntries = cfgFile.readLines()
                .filter { it.startsWith("app.classpath=") }
                .map { line ->
                    line.removePrefix("app.classpath=")
                        .replace("\$APPDIR\\", "")
                        .replace("\$APPDIR/", "")
                        .let { File(appDir, it).absolutePath }
                }
            val mainClass = cfgFile.readLines()
                .firstOrNull { it.startsWith("app.mainclass=") }
                ?.removePrefix("app.mainclass=")
                ?.trim()
                ?: "ui.feice.mochi.demo.MainKt"
            if (cpEntries.isNotEmpty()) {
                val cdsWorkDir = layout.buildDirectory.dir("tmp/cds-warmup").get().asFile.apply {
                    deleteRecursively()
                    mkdirs()
                }
                val warmupSettings = File(cdsWorkDir, "prefs").apply { mkdirs() }
                val classListFile = File(cdsWorkDir, "mochi-classes.lst")
                val cpArg = cpEntries.joinToString(File.pathSeparator)

                val traceCmd = buildList {
                    add(bundledJava.absolutePath)
                    addAll(commonGcAndHeapArgs)
                    add("-Xshare:off")
                    add("-XX:DumpLoadedClassList=${classListFile.absolutePath}")
                    add("-Djava.awt.headless=true")
                    add("-Dcompose.application.resources.dir=${File(appDir, "resources").absolutePath}")
                    add("-Dskiko.library.path=${appDir.absolutePath}")
                    add("-Dmochi.demo.settingsDir=${warmupSettings.absolutePath}")
                    add("-Dmochi.version=$demoVersion")
                    add("-cp")
                    add(cpArg)
                    add(mainClass)
                    add("--cds-warmup")
                }
                val traceRc = ProcessBuilder(traceCmd).directory(appRoot).inheritIO().start().waitFor()
                check(traceRc == 0 && classListFile.isFile) { "CDS classlist trace failed (exit=$traceRc)" }

                val dumpCmd = buildList {
                    add(bundledJava.absolutePath)
                    addAll(commonGcAndHeapArgs)
                    add("-Xshare:dump")
                    add("-XX:SharedClassListFile=${classListFile.absolutePath}")
                    add("-XX:SharedArchiveFile=${appJsa.absolutePath}")
                    add("-cp")
                    add(cpArg)
                }
                val dumpRc = ProcessBuilder(dumpCmd).directory(appRoot).inheritIO().start().waitFor()
                cdsWorkDir.deleteRecursively()
                check(dumpRc == 0 && appJsa.isFile) { "Static AppCDS archive dump failed (exit=$dumpRc)" }
            }
        }
    }
}
