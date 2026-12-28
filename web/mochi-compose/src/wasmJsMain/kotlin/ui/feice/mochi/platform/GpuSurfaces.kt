// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.platform

import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.DirectContext
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Surface
import ui.feice.mochi.utils.OffscreenSurfaces

/**
 * 让玻璃背后的画面留在显存里取样。自带的 Skia 运行时让同一块画布共用一个显卡上下文，这里才能建出能互相使用的画布。
 * 官方运行时每次都新建上下文，这时关掉离屏取样，改用图层滤镜，免得每帧都把画面从内存传到显卡。
 */
internal fun sampleGlassOnGpu() {
    if (OffscreenSurfaces.gpu != null) return
    val shared = runCatching {
        val first = DirectContext.makeGL()
        val second = DirectContext.makeGL()
        // 两次拿到同一个指针，说明上下文是共用的
        (first.toString() == second.toString()).also {
            first.close()
            second.close()
        }
    }.getOrDefault(false)
    OffscreenSurfaces.enabled = shared
    if (shared) OffscreenSurfaces.gpu = ::makeGpuSurface
}

private fun makeGpuSurface(width: Int, height: Int): Surface? {
    val context = DirectContext.makeGL()
    return try {
        Surface.makeRenderTarget(context, true, ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL, ColorSpace.sRGB))
    } catch (_: IllegalArgumentException) {
        null
    } finally {
        context.close()
    }
}
