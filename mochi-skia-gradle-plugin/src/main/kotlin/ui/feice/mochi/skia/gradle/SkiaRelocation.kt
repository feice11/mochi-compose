// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.skia.gradle

import java.io.File
import java.io.InputStream
import java.time.LocalDateTime
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.objectweb.asm.AnnotationVisitor
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import org.objectweb.asm.commons.ClassRemapper
import org.objectweb.asm.commons.Remapper
import ui.feice.mochi.skia.gradle.linking.HiroPlatformLinker

private const val PREFIX = "ui/feice/mochi/skia/shaded/"
private const val SERVICES = "META-INF/services/"

// 先读齐所有定义再改写跨 JAR 引用。按包名匹配会误改共享的 Lifecycle、SavedState 及应用宿主接口。
internal fun relocateSkia(inputs: List<File>, output: File) {
    val archive = SkiaArchive()
    inputs.forEach(archive::read)
    output.parentFile?.mkdirs()
    ZipOutputStream(output.outputStream().buffered()).use(archive::write)
}

private data class Source(val origin: String, val bytes: ByteArray)

private class SkiaArchive {
    private val classes = sortedMapOf<String, Source>()
    private val resources = sortedMapOf<String, Source>()
    private val services = sortedMapOf<String, MutableSet<String>>()

    fun read(file: File) {
        if (file.extension == "aar") {
            ZipFile(file).use { aar ->
                for (entry in aar.entries()) {
                    val path = entry.name
                    if (path == "classes.jar" || (path.startsWith("libs/") && path.endsWith(".jar"))) {
                        readJar("$file!$path", aar.getInputStream(entry))
                    }
                }
            }
        } else {
            readJar(file.path, file.inputStream().buffered())
        }
    }

    private fun readJar(origin: String, stream: InputStream) {
        ZipInputStream(stream).use { jar ->
            while (true) {
                val entry = jar.nextEntry ?: break
                val path = entry.name
                if (entry.isDirectory || path == "module-info.class" || path.startsWith("META-INF/versions/")) continue
                when {
                    path.endsWith(".class") -> classes.add(path.removeSuffix(".class"), Source(origin, jar.readBytes()))

                    path.startsWith(SERVICES) -> {
                        val providers = services.getOrPut(path.removePrefix(SERVICES)) { linkedSetOf() }
                        jar.readBytes().toString(Charsets.UTF_8).lineSequence()
                            .map { it.substringBefore('#').trim() }
                            .filter { it.isNotEmpty() }
                            .forEach(providers::add)
                    }

                    // 不带入原 JAR 的签名、模块索引和 AndroidX 版本标记。保留上游许可证。
                    path.startsWith("META-INF/") -> {
                        if (path.contains("license", true) || path.contains("notice", true)) {
                            val name = "META-INF/mochi-skia/${path.removePrefix("META-INF/")}"
                            resources.add(name, Source(origin, jar.readBytes()))
                        }
                    }

                    else -> resources.add(path, Source(origin, jar.readBytes()))
                }
            }
        }
    }

    private fun MutableMap<String, Source>.add(name: String, source: Source) {
        val previous = putIfAbsent(name, source) ?: return
        check(previous.bytes.contentEquals(source.bytes)) {
            "Mochi Skia 中的 $name 有两个不同的定义，分别来自 ${previous.origin} 和 ${source.origin}"
        }
    }

    fun write(output: ZipOutputStream) {
        val remapper = SkiaRemapper(classes.keys, resources.keys)
        for ((name, source) in classes) {
            val mapped = remapper.map(name)
            val bytes = if (mapped == name) source.bytes else remapper.rewrite(name, source)
            output.add("$mapped.class", bytes)
        }
        for ((name, source) in resources) output.add(remapper.resource(name), source.bytes)
        for ((name, providers) in services) {
            val content = providers.joinToString("\n", postfix = "\n", transform = remapper::binaryName)
            output.add(SERVICES + remapper.binaryName(name), content.toByteArray())
        }
    }

    private fun ZipOutputStream.add(path: String, bytes: ByteArray) {
        putNextEntry(ZipEntry(path).apply { setTimeLocal(LocalDateTime.of(1980, 1, 1, 0, 0, 2)) })
        write(bytes)
        closeEntry()
    }
}

@Suppress("DEPRECATION") // 与 AGP 自带的 ASM 9 兼容。
private class SkiaRemapper(classes: Set<String>, resources: Set<String>) : Remapper() {
    private val names = classes.filterNotTo(hashSetOf()) {
        it.startsWith("org/jetbrains/skia/") || it.startsWith("org/jetbrains/skiko/")
    }

    // Class.getResource("file") 按类的包名查询。图标和字体等根目录资源仍按原路径加载。
    private val movedResources = names.mapTo(hashSetOf()) { it.substringBeforeLast('/', "") }.let { packages ->
        resources.filterTo(hashSetOf()) { '/' in it && it.substringBeforeLast('/') in packages }
    }

    override fun map(internalName: String): String = if (internalName in names) PREFIX + internalName else internalName

    fun binaryName(name: String): String = if (name.replace('.', '/') in names) PREFIX.replace('/', '.') + name else name

    fun resource(path: String): String = if (path in movedResources) PREFIX + path else path

    // ASM 负责类型、签名、方法句柄和 invokedynamic。额外处理反射及按绝对路径读取的资源。
    override fun mapValue(value: Any?): Any? {
        if (value !is String) return super.mapValue(value)
        return when {
            value in names -> map(value)
            value in movedResources -> resource(value)
            value.startsWith('/') -> "/" + resource(value.substring(1))
            value.startsWith('L') && value.endsWith(';') -> "L" + map(value.substring(1, value.lastIndex)) + ";"
            '.' in value -> binaryName(value)
            else -> value
        }
    }

    fun rewrite(name: String, source: Source): ByteArray {
        // 必须先链接 SavedState，才能让新插入的 HiroSavedStateBridge 调用也指向隔离后的运行时。
        val bytes = if (HiroPlatformLinker.needsLinking(source.bytes)) {
            HiroPlatformLinker.link(source.bytes, "${source.origin}!$name")
        } else {
            source.bytes
        }
        val writer = ClassWriter(0)
        // 仅供 D8/R8 打包的私有运行时。旧 Kotlin 类型表仍指向原包，不能交给 D8 按新类名解析。
        val visitor = object : ClassVisitor(Opcodes.ASM9, ClassRemapper(writer, this)) {
            override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor? =
                if (descriptor == "Lkotlin/Metadata;") null else super.visitAnnotation(descriptor, visible)
        }
        ClassReader(bytes).accept(visitor, 0)
        return writer.toByteArray()
    }
}
