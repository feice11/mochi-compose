// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils.gl

import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.HardwareBuffer
import android.media.ImageReader
import android.opengl.EGL14 as Egl
import android.opengl.EGLSurface
import androidx.annotation.RequiresApi
import java.io.Closeable

/** 最后一遍直接输出到硬件位图。只有尺寸变化时才需要重新创建 EGL 窗口。 */
@RequiresApi(29)
internal class GlWindow private constructor(private val egl: GlContext, private val reader: ImageReader, val surface: EGLSurface) :
    Closeable {
    val pixels = reader.width * reader.height

    fun present(): Bitmap {
        check(Egl.eglSwapBuffers(egl.display, surface)) { "eglSwapBuffers: ${Egl.eglGetError()}" }
        val bitmap = checkNotNull(reader.acquireNextImage()).use { image ->
            checkNotNull(image.hardwareBuffer).use { checkNotNull(Bitmap.wrapHardwareBuffer(it, null)) }
        }
        // 位图在 Compose 显示列表的存活时间没有上限。归还图像之后、下次绘制之前，
        // 让队列丢弃这个槽中的缓冲区，防止生产者重用并覆写已经交出的像素。
        reader.discardFreeBuffers()
        return bitmap
    }

    override fun close() {
        try {
            Egl.eglDestroySurface(egl.display, surface)
        } finally {
            reader.close()
        }
    }

    companion object {
        fun create(egl: GlContext, width: Int, height: Int): GlWindow {
            val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 1, HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE)
            try {
                val surface = Egl.eglCreateWindowSurface(egl.display, egl.config, reader.surface, intArrayOf(Egl.EGL_NONE), 0)
                check(surface != Egl.EGL_NO_SURFACE) { "eglCreateWindowSurface: ${Egl.eglGetError()}" }
                return GlWindow(egl, reader, surface)
            } catch (e: Throwable) {
                reader.close()
                throw e
            }
        }
    }
}

/** 同屏多块玻璃按尺寸复用队列。菜单缩放期间淘汰旧尺寸，避免一直保留到切后台。 */
@RequiresApi(29)
internal class GlWindows(private val egl: GlContext, lifetime: GlLifetime) {
    private val windows = LinkedHashMap<Long, GlWindow>(8, 0.75f, true)
    private var pixels = 0

    init {
        lifetime.onClose {
            val pending = GlLifetime()
            for (window in windows.values) pending.onClose(window::close)
            windows.clear()
            pending.close()
        }
    }

    fun target(width: Int, height: Int): GlWindow {
        val key = (width.toLong() shl 32) or height.toLong()
        windows[key]?.let { return it }
        val oldest = windows.values.iterator()
        while (oldest.hasNext() && (windows.size >= 6 || pixels + width * height > 2 * 1024 * 1024)) {
            val old = oldest.next()
            oldest.remove()
            pixels -= old.pixels
            old.close()
        }
        return GlWindow.create(egl, width, height).also {
            windows[key] = it
            pixels += it.pixels
        }
    }
}
