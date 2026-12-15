// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.OffsetEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import java.util.WeakHashMap
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.utils.gl.GlRenderer
import ui.feice.mochi.utils.gl.renderGlBlur

internal fun selectGl(sdk: Int, enabled: Boolean, force: Boolean, es3: Boolean): Boolean = enabled && es3 && (sdk < 33 || force)

private val es3Available by lazy { GlRenderer.supported() }

internal actual val usesDirectGl: Boolean
    get() = selectGl(Build.VERSION.SDK_INT, MochiGraphics.glslEnabled, MochiGraphics.forceGlsl, es3 = true) && es3Available

internal actual val usesGlsl: Boolean
    get() = Build.VERSION.SDK_INT >= 29 && usesDirectGl

internal actual val needsGlBlur: Boolean
    get() = Build.VERSION.SDK_INT < 31 && usesGlsl

private typealias Filter = (GraphicsLayer) -> Bitmap?

// Compose 的 RenderEffect 是密封类。用唯一的键让原有动画缓存携带一次参数快照，键不能挂到 RenderNode。
private val filters = WeakHashMap<RenderEffect, Filter>()
private var nextKey = 0

internal fun glFilter(filter: Filter): RenderEffect = synchronized(filters) {
    val id = ++nextKey
    OffsetEffect((id and 65535).toFloat(), (id ushr 16).toFloat()).also { filters[it] = filter }
}

internal actual fun glBlurEffect(radiusX: Float, radiusY: Float, tileMode: TileMode, saturation: Float): RenderEffect =
    glFilter { renderGlBlur(it, radiusX, radiusY, saturation, tileMode) }

internal actual fun snapshotBlurSource(layer: GraphicsLayer): ImageBitmap? =
    renderGlBlur(layer, 0f, 0f, 1f, TileMode.Clamp)?.asImageBitmap()

internal actual fun DrawScope.drawFilteredLayer(layer: GraphicsLayer, effect: RenderEffect?) {
    val filter = if (effect == null) null else synchronized(filters) { filters[effect] }
    if (filter == null) {
        layer.renderEffect = effect
        drawLayer(layer)
        return
    }
    layer.renderEffect = null
    val result = filter(layer)
    if (result != null) drawImage(result.asImageBitmap()) else drawLayer(layer)
}

internal actual fun DrawScope.drawGlGlass(
    layer: GraphicsLayer,
    shader: MochiRuntimeShader,
    width: Int,
    height: Int,
    generation: Int,
    blurRadius: Float,
) {
    shader.glass(layer, width, height, generation, blurRadius)?.let { drawImage(it.asImageBitmap()) }
}
