// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass.engine

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix as ComposeMatrix
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.core.graphics.ColorUtils
import kotlinx.coroutines.CoroutineScope

internal actual val combineLiquidPasses: Boolean = false

private val accentHslScratch = object : ThreadLocal<FloatArray>() {
    override fun initialValue(): FloatArray = FloatArray(3)
}

internal actual fun glassAccentArgb(argb: Int, lift: Float): Int {
    val hsl = accentHslScratch.get()!!
    ColorUtils.colorToHSL(argb, hsl)
    hsl[1] = 1f
    hsl[2] = (hsl[2] + lift).coerceAtMost(0.72f)
    return ColorUtils.HSLToColor(hsl)
}

internal actual fun createGlassFilter(matrix: FloatArray): GraphicsLayerScope.() -> Unit {
    if (Build.VERSION.SDK_INT < 31) {
        val filter = ColorFilter.colorMatrix(ComposeMatrix(matrix))
        return { colorFilter = filter }
    }
    val effect = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(ColorMatrix(matrix))).asComposeRenderEffect()
    return { renderEffect = effect }
}

internal actual fun createLayerRetirement(scope: CoroutineScope?, step: () -> Unit): LayerRetirement = object : LayerRetirement {
    private val handler = Looper.getMainLooper()?.let { Handler(it) }
    private val callback = Runnable { step() }

    override fun post(): Boolean = handler?.post(callback) == true

    override fun cancel() {
        handler?.removeCallbacks(callback)
    }
}
