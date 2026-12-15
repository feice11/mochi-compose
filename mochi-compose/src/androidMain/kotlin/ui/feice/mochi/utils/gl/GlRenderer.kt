// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils.gl

import android.graphics.Bitmap
import android.opengl.GLES30 as Gl
import android.opengl.GLUtils
import android.os.Build
import android.util.Log
import androidx.compose.ui.graphics.layer.GraphicsLayer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import ui.feice.mochi.effect.glass.engine.LIQUID_COMBINED_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_DOWN_AGSL

/** 所有元素串行使用一组后台纹理。独立的返回位图可随 Compose 显示列表跨帧保留。 */
internal object GlRenderer {
    private var lifetime: GlLifetime? = null
    private var context: GlContext? = null
    private var resources: Resources? = null
    private var capability: Boolean? = null

    @Synchronized
    fun supported(): Boolean = capability ?: runCatching {
        current {
            val major = IntArray(1)
            Gl.glGetIntegerv(Gl.GL_MAJOR_VERSION, major, 0)
            check(major[0] >= 3)
            if (Build.VERSION.SDK_INT >= 29) {
                val extensions = Gl.glGetString(Gl.GL_EXTENSIONS).orEmpty().split(' ')
                check("GL_OES_EGL_image_external" in extensions)
            }
            true
        }
    }.getOrDefault(false).also { capability = it }

    @Synchronized
    fun release() {
        val owner = lifetime
        resources = null
        context = null
        lifetime = null
        owner?.close()
    }

    @Synchronized
    fun compile(source: String) {
        current { program(source) }
    }

    @Synchronized
    fun render(
        source: String,
        floats: Map<String, FloatArray>,
        ints: Map<String, Int>,
        width: Int,
        height: Int,
        left: Float,
        top: Float,
        input: Bitmap? = null,
        layer: GraphicsLayer? = null,
        secondFloats: Map<String, FloatArray>? = null,
        generation: Int = 0,
        preBlurRadius: Float = 0f,
    ): Bitmap? {
        if (width <= 0 || height <= 0 || width.toLong() * height > MaxPixels) return null
        if (layer != null && (layer.isReleased || layer.size.width < 1 || layer.size.height < 1)) return null
        val key = if (layer == null && input == null && secondFloats == null && width * height <= GlDirectCache.Limit / 4) {
            GlDirectKey(source, width, height, left, top, floats, ints)
        } else {
            null
        }
        if (key != null) resources?.direct?.get(key)?.let { return it }
        return try {
            current {
                val program = program(source)
                val texture = when {
                    layer != null && source == LIQUID_COMBINED_AGSL -> pyramid.prepare(layer, generation, floats, ::capture)
                    layer != null -> background(layer, preBlurRadius)
                    input != null -> upload(input)
                    else -> null
                }
                program.use()
                if (secondFloats == null) {
                    output.outputTarget(width, height)
                } else {
                    intermediate.allocate(width, height)
                    intermediate.target()
                }
                program.apply(floats, ints)
                program.draw(texture, left, top)
                if (secondFloats != null) {
                    output.outputTarget(width, height)
                    program.apply(secondFloats, ints)
                    program.draw(intermediate, left, top)
                }
                read(width, height).also { if (key != null) direct[key] = it }
            }
        } catch (e: RuntimeException) {
            Log.e("MochiGL", "Render ${source.hashCode()} ${width}x$height", e)
            null
        }
    }

    private fun <T> current(block: Resources.() -> T): T {
        try {
            val owner = lifetime ?: GlLifetime().also { lifetime = it }
            val egl = context ?: GlContext(owner).also { context = it }
            return egl.current {
                val active = resources ?: Resources(owner).also { resources = it }
                active.block()
            }
        } catch (failure: Throwable) {
            try {
                release()
            } catch (cleanup: Throwable) {
                failure.addSuppressed(cleanup)
            }
            throw failure
        }
    }

    private const val MaxPixels = 16L * 1024 * 1024
}

private class Resources(private val lifetime: GlLifetime) {
    private val programs = HashMap<String, GlProgram>()
    private var hardware: GlLayerCapture? = null
    private var pixels: ByteBuffer? = null
    private var imageId = 0
    private val image by lazy { GlTexture() }
    val direct = GlDirectCache()
    private val background by lazy { GlTexture() }
    val output by lazy { GlTexture() }
    val intermediate by lazy { GlTexture() }
    val pyramid by lazy { GlPyramid(program(LIQUID_DOWN_AGSL)) }

    fun program(source: String): GlProgram = programs.getOrPut(source) { GlProgram(glslFragment(source)) }

    fun background(layer: GraphicsLayer, preBlurRadius: Float): GlTexture {
        val width = layer.size.width
        val height = layer.size.height
        background.allocate(width, height)
        capture(layer, background)
        if (preBlurRadius > 0f) {
            // 毛玻璃的两遍镜像模糊和收尾着色器直接交接纹理。
            val blur = program(GAUSSIAN_BLUR_SOURCE)
            blur.use()
            intermediate.allocate(width, height)
            intermediate.target()
            val mirror = mapOf("uEdge" to 2)
            blur.apply(blurUniforms(preBlurRadius, horizontal = true, saturation = 1f), mirror)
            blur.draw(background, 0f, 0f)
            background.target()
            blur.apply(blurUniforms(preBlurRadius, horizontal = false, saturation = 1f), mirror)
            blur.draw(intermediate, 0f, 0f)
        }
        return background
    }

    fun capture(layer: GraphicsLayer, target: GlTexture) {
        if (Build.VERSION.SDK_INT >= 29) {
            val surface = hardware ?: GlLayerCapture(lifetime).also { hardware = it }
            surface.copy(layer, target)
        } else {
            val copy = layer.softwareCopy()
            try {
                target.bind()
                GLUtils.texSubImage2D(Gl.GL_TEXTURE_2D, 0, 0, 0, copy)
            } finally {
                copy.recycle()
            }
        }
    }

    fun upload(input: Bitmap): GlTexture {
        // 揭幕截图固定，遮罩动画每帧只更新半径。
        val id = input.generationId
        if (imageId != id || image.width != input.width || image.height != input.height) {
            image.upload(input)
            imageId = id
        }
        return image
    }

    fun read(w: Int, h: Int): Bitmap {
        val bytes = w * h * 4
        val buffer = pixels?.takeIf { it.capacity() >= bytes }
            ?: ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder()).also { pixels = it }
        buffer.clear()
        Gl.glReadPixels(0, 0, w, h, Gl.GL_RGBA, Gl.GL_UNSIGNED_BYTE, buffer)
        val error = Gl.glGetError()
        check(error == Gl.GL_NO_ERROR) { "GLES error 0x${error.toString(16)}" }
        buffer.rewind()
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(buffer) }
    }
}
