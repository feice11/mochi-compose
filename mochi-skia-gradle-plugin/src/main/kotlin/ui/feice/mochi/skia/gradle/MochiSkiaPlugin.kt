// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.skia.gradle

import org.gradle.api.DefaultTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.type.ArtifactTypeDefinition
import org.gradle.api.attributes.Category
import org.gradle.api.attributes.LibraryElements
import org.gradle.api.attributes.Usage
import org.gradle.api.attributes.java.TargetJvmEnvironment
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

/** The application and its desktop counterpart share this KMP project. */
public abstract class MochiSkiaExtension {
    /** Absolute Gradle project path, for example :shared-ui. */
    public abstract val uiProject: Property<String>
}

/** Only the private desktop graph is rewritten. AndroidX still resolves through AGP. */
public class MochiSkiaPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create("mochiSkia", MochiSkiaExtension::class.java)
        project.pluginManager.withPlugin("com.android.application") {
            configureApp(project, extension)
        }
    }

    private fun configureApp(project: Project, extension: MochiSkiaExtension) = with(project) {
        val desktop = configurations.create("mochiSkiaDesktop") {
            it.isCanBeConsumed = false
            it.attributes { attrs ->
                attrs.attribute(KotlinPlatformType.attribute, KotlinPlatformType.jvm)
                attrs.attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage::class.java, Usage.JAVA_RUNTIME))
                attrs.attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category::class.java, Category.LIBRARY))
                attrs.attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements::class.java, LibraryElements.JAR))
                attrs.attribute(
                    TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE,
                    objects.named(TargetJvmEnvironment::class.java, TargetJvmEnvironment.STANDARD_JVM),
                )
            }
        }
        val ui = extension.uiProject.map { dependencies.project(mapOf("path" to it)) }
        dependencies.addProvider("implementation", ui)
        dependencies.addProvider(desktop.name, ui)

        // Hiro 的定制 CMP 已包含 Runtime、UI 和架构适配层。基础 Lifecycle、Bundle、协程与宿主共用。
        val jars = desktop.incoming.artifactView { view ->
            view.componentFilter { id -> id !is ModuleComponentIdentifier || !isPlatformLibrary(id.group) }
        }.files.filter { it.extension == "jar" }
        dependencies.add("runtimeOnly", dependencies.project(mapOf("path" to ":mochi-skia:skia")))
        for (module in listOf(
            "androidx.activity:activity:1.12.4",
            "androidx.core:core:1.17.0",
            "androidx.collection:collection:1.6.0",
            // 2.11.0 会将 AndroidX 的 lifecycle-runtime-compose 升到要求 AGP 9.1 和 SDK 37 的版本。
            "androidx.lifecycle:lifecycle-runtime:2.10.0",
            "androidx.lifecycle:lifecycle-viewmodel:2.10.0",
            "androidx.lifecycle:lifecycle-viewmodel-savedstate:2.10.0",
            "androidx.savedstate:savedstate:1.4.0",
            "androidx.navigationevent:navigationevent:1.1.2",
            "org.jetbrains.kotlinx:kotlinx-serialization-core:1.7.3",
            "org.jetbrains.kotlinx:atomicfu-jvm:0.28.0",
        )) {
            dependencies.add("runtimeOnly", module)
        }

        // 每个构建类型只取本地宿主 AAR。它的传递依赖绝不能把第二套 Compose 带到 Android 编译路径。
        for (buildType in listOf("debug", "release")) {
            val suffix = buildType.replaceFirstChar { it.uppercase() }
            val runtime = configurations.create("mochiSkiaRuntime$suffix") {
                it.isCanBeConsumed = false
                it.isTransitive = false
                it.attributes.attribute(ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE, "aar")
                it.attributes.attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage::class.java, Usage.JAVA_RUNTIME))
            }
            dependencies.add(
                runtime.name,
                dependencies.project(mapOf("path" to ":mochi-skia", "configuration" to "${buildType}SkiaArchive")),
            )
            dependencies.add(runtime.name, "androidx.navigationevent:navigationevent-compose-android:1.1.2")
            val shaded = tasks.register("relocateMochiSkia$suffix", RelocateSkiaTask::class.java) {
                it.inputsToShade.from(runtime, jars)
                it.outputJar.set(layout.buildDirectory.file("mochiSkia/$buildType/mochi-skia.jar"))
            }
            dependencies.add("${buildType}RuntimeOnly", files(shaded.flatMap { it.outputJar }))
        }
    }
}

private fun isPlatformLibrary(group: String): Boolean = group.startsWith("androidx.") || group.startsWith("org.jetbrains.androidx.") ||
    group.startsWith("org.jetbrains.compose") || group == "org.jetbrains.skiko" ||
    group == "org.jetbrains.kotlin" || group == "org.jetbrains.kotlinx" ||
    group == "org.jetbrains" || group == "org.jetbrains.runtime"

/** Produces an ordinary program JAR for D8 or R8. */
@CacheableTask
public abstract class RelocateSkiaTask : DefaultTask() {
    @get:Classpath
    public abstract val inputsToShade: ConfigurableFileCollection

    @get:OutputFile
    public abstract val outputJar: RegularFileProperty

    @TaskAction
    public fun relocate() {
        val inputs = inputsToShade.files.toList()
        logger.info("Mochi Skia inputs: {}", inputs)
        relocateSkia(inputs, outputJar.get().asFile)
    }
}
