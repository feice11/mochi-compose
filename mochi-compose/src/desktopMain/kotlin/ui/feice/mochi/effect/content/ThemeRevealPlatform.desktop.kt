// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import kotlinx.coroutines.CancellationException
import ui.feice.mochi.utils.HostView
import ui.feice.mochi.utils.MochiRuntimeShader

@Composable
internal actual fun rememberRevealLayer(): GraphicsLayer? = rememberGraphicsLayer()

internal actual fun Modifier.recordRevealLayer(layer: GraphicsLayer?): Modifier {
    if (layer == null) return this
    return drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        drawLayer(layer)
    }
}

internal actual fun HostView.canCaptureReveal(): Boolean = true

internal actual suspend fun captureWindow(view: HostView, bounds: Rect, layer: GraphicsLayer?): ImageBitmap? = try {
    layer?.toImageBitmap()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

// 已显示的图层可能仍引用快照，交给 Compose 管理生命周期。
internal actual fun ImageBitmap.recycleSafely() = Unit

// SkSL 接入前由公共 G2 遮罩绘制洞口。
internal actual fun MochiRuntimeShader.bindRevealShot(shot: ImageBitmap?): Boolean = false

internal actual fun applyRevealFeather(hole: Paint, glow: Paint, radius: Float): Boolean = false
