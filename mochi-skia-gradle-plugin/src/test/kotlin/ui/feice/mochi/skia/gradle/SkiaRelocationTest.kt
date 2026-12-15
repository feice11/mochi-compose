// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.skia.gradle

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.objectweb.asm.AnnotationVisitor
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes

private const val SHADED = "ui/feice/mochi/skia/shaded/"
private const val BRIDGE = "me/earzuchan/hiro/compose/internal/compat/HiroSavedStateBridge"
private const val STATE = "androidx/savedstate/SavedState"

class SkiaRelocationTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun mapsCrossJarReferencesAndServicesWithoutMovingSharedClassesOrJni() {
        val service = "META-INF/services/demo.Content"
        val skia = newClass("org/jetbrains/skia/Canvas")
        val skiko = newClass("org/jetbrains/skiko/Library")
        val app = newClass("demo/App") {
            visitField(Opcodes.ACC_PUBLIC, "composer", "Landroidx/compose/runtime/Composer;", null, null).visitEnd()
            visitField(Opcodes.ACC_PUBLIC, "lifecycle", "Landroidx/lifecycle/Lifecycle;", null, null).visitEnd()
            visitField(Opcodes.ACC_PUBLIC, "host", "Ldemo/Host;", null, null).visitEnd()
            constant("reflect", "demo.Content")
            constant("asset", "/demo/page.txt")
            constant("url", "https://demo.example/page.txt")
        }
        val ui = folder.newFile("ui.jar").apply {
            writeBytes(
                zip(
                    "demo/App.class" to app,
                    "demo/page.txt" to "abc".toByteArray(),
                    "font/test.ttf" to byteArrayOf(1),
                    service to "demo.App # entry\n".toByteArray(),
                    "META-INF/TEST.SF" to byteArrayOf(2),
                    "META-INF/LICENSE" to "license".toByteArray(),
                ),
            )
        }
        val runtime = folder.newFile("runtime.aar").apply {
            writeBytes(
                zip(
                    "classes.jar" to zip(
                        "demo/Content.class" to newClass("demo/Content"),
                        service to "demo.App\nshared.Provider\n".toByteArray(),
                    ),
                    "libs/cmp.jar" to zip(
                        "androidx/compose/runtime/Composer.class" to newClass("androidx/compose/runtime/Composer"),
                        "org/jetbrains/skia/Canvas.class" to skia,
                        "org/jetbrains/skiko/Library.class" to skiko,
                    ),
                ),
            )
        }
        val output = folder.newFile("shaded.jar")
        relocateSkia(listOf(ui, runtime), output)
        ZipFile(output).use { jar ->
            val fields = mutableMapOf<String, String>()
            val visitor = object : ClassVisitor(Opcodes.ASM9) {
                override fun visitField(access: Int, name: String, descriptor: String, signature: String?, value: Any?): FieldVisitor? {
                    fields[name] = value?.toString() ?: descriptor
                    return null
                }
            }
            val reader = ClassReader(jar.bytes("${SHADED}demo/App.class"))
            reader.accept(visitor, 0)
            assertEquals("${SHADED}demo/App", reader.className)
            assertEquals("L${SHADED}androidx/compose/runtime/Composer;", fields["composer"])
            assertEquals("Landroidx/lifecycle/Lifecycle;", fields["lifecycle"])
            assertEquals("Ldemo/Host;", fields["host"])
            assertEquals("ui.feice.mochi.skia.shaded.demo.Content", fields["reflect"])
            assertEquals("/${SHADED}demo/page.txt", fields["asset"])
            assertEquals("https://demo.example/page.txt", fields["url"])
            assertArrayEquals(skia, jar.bytes("org/jetbrains/skia/Canvas.class"))
            assertArrayEquals(skiko, jar.bytes("org/jetbrains/skiko/Library.class"))
            assertArrayEquals(byteArrayOf(1), jar.bytes("font/test.ttf"))
            assertEquals("abc", jar.bytes("${SHADED}demo/page.txt").decodeToString())
            assertEquals("license", jar.bytes("META-INF/mochi-skia/LICENSE").decodeToString())
            assertNull(jar.getEntry("META-INF/TEST.SF"))
            assertEquals(
                "ui.feice.mochi.skia.shaded.demo.App\nshared.Provider\n",
                jar.bytes("META-INF/services/ui.feice.mochi.skia.shaded.demo.Content").decodeToString(),
            )
        }
    }

    @Test
    fun stripsStaleKotlinTypeTablesButPreservesRuntimeAnnotations() {
        val annotated = newClass("demo/App") {
            visitAnnotation("Lkotlin/Metadata;", true).visitEnd()
            visitAnnotation("Ldemo/Marker;", true).visitEnd()
        }
        val input = folder.newFile("metadata.jar").apply {
            writeBytes(zip("demo/App.class" to annotated, "demo/Marker.class" to newClass("demo/Marker")))
        }
        val output = folder.newFile("output.jar")
        relocateSkia(listOf(input), output)
        val annotations = mutableListOf<String>()
        val visitor = object : ClassVisitor(Opcodes.ASM9) {
            override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor? {
                if (visible) annotations += descriptor
                return null
            }
        }
        ZipFile(output).use { ClassReader(it.bytes("${SHADED}demo/App.class")).accept(visitor, 0) }
        assertEquals(listOf("L${SHADED}demo/Marker;"), annotations)
    }

    @Test
    fun linksDesktopSavedStateBeforeMovingTheBridge() {
        val caller = newClass("demo/Caller") {
            visitMethod(Opcodes.ACC_STATIC, "read", "()Ljava/util/Map;", null, null).apply {
                visitCode()
                visitTypeInsn(Opcodes.NEW, STATE)
                visitInsn(Opcodes.DUP)
                visitMethodInsn(Opcodes.INVOKESPECIAL, STATE, "<init>", "()V", false)
                visitMethodInsn(Opcodes.INVOKEVIRTUAL, STATE, "getMap", "()Ljava/util/Map;", false)
                visitInsn(Opcodes.ARETURN)
                visitMaxs(2, 0)
                visitEnd()
            }
        }
        val input = folder.newFile("app.jar").apply {
            writeBytes(zip("demo/Caller.class" to caller, "$BRIDGE.class" to newClass(BRIDGE)))
        }
        val output = folder.newFile("output.jar")
        relocateSkia(listOf(input), output)
        val calls = mutableListOf<String>()
        val visitor = object : ClassVisitor(Opcodes.ASM9) {
            override fun visitMethod(
                access: Int,
                name: String,
                descriptor: String,
                signature: String?,
                exceptions: Array<out String>?,
            ): MethodVisitor = object : MethodVisitor(Opcodes.ASM9) {
                override fun visitMethodInsn(opcode: Int, owner: String, name: String, descriptor: String, isInterface: Boolean) {
                    calls += "$owner.$name$descriptor"
                }
            }
        }
        ZipFile(output).use { ClassReader(it.bytes("${SHADED}demo/Caller.class")).accept(visitor, 0) }
        assertEquals(
            listOf(
                "$SHADED$BRIDGE.<init>()V",
                "$SHADED$BRIDGE.toSavedState()Landroid/os/Bundle;",
                "$SHADED$BRIDGE.readMap(Landroid/os/Bundle;)Ljava/util/Map;",
            ),
            calls,
        )
    }

    @Test
    fun namesBothInputsWhenClassDefinitionsDiffer() {
        val inputs = listOf("first.jar", "second.jar").map { name ->
            val definition = newClass("demo/App") { constant("from", name) }
            folder.newFile(name).apply { writeBytes(zip("demo/App.class" to definition)) }
        }
        val failure = assertThrows(IllegalStateException::class.java) {
            relocateSkia(inputs, folder.newFile("out.jar"))
        }
        for (part in listOf("first.jar", "second.jar", "demo/App")) assertTrue(part in failure.message.orEmpty())
    }

    private fun newClass(name: String, body: ClassWriter.() -> Unit = {}): ByteArray = ClassWriter(0).apply {
        visit(Opcodes.V11, Opcodes.ACC_PUBLIC, name, null, "java/lang/Object", null)
        body()
        visitEnd()
    }.toByteArray()

    private fun ClassWriter.constant(name: String, value: String) {
        visitField(Opcodes.ACC_STATIC or Opcodes.ACC_FINAL, name, "Ljava/lang/String;", null, value).visitEnd()
    }

    private fun zip(vararg files: Pair<String, ByteArray>): ByteArray {
        val buffer = ByteArrayOutputStream()
        ZipOutputStream(buffer).use { zip ->
            for ((path, bytes) in files) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return buffer.toByteArray()
    }

    private fun ZipFile.bytes(name: String): ByteArray = getInputStream(checkNotNull(getEntry(name)) { name }).use { it.readBytes() }
}
