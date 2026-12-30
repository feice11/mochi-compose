// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass.engine

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.floor
import kotlin.math.max
import ui.feice.mochi.utils.recordClipped

/** 第 [level] 级在横排里的左边缘：每级宽 `bw shr i`，级间隔 2px */
internal fun mipStripX(bw: Int, level: Int): Int {
    var x = 0
    for (i in 1 until level) x += (bw shr i) + 2
    return x
}

/**
 * 背景模糊的第 1 级到最后一级，横排在同一条画布上。
 *
 * 每一层只引用上一层一次：保留已经算好的几级，再补上新的一级。系统每帧都会沿着引用把整棵内容走一遍，
 * 引用几次就走几次，玻璃叠玻璃时次数还会相乘，所以不能让每一级单独引用第 0 级。
 */
internal class MipStrip {
    private val layers = arrayOfNulls<GraphicsLayer>(LiquidMaxLod + 1)
    private val keys = Array(LiquidMaxLod + 1) { FloatArray(4) { Float.NaN } }
    private var builtW = 0
    private var builtH = 0

    /** 已经建好的级数，0 表示还没有内容 */
    var levels: Int = 0
        private set

    /** 含全部级别的那一层 */
    val layer: GraphicsLayer? get() = if (levels > 0) layers[levels] else null

    fun matches(bw: Int, bh: Int, maxLod: Int): Boolean = levels == maxLod && builtW == bw && builtH == bh

    fun record(
        context: GraphicsContext,
        density: Density,
        layoutDirection: LayoutDirection,
        l0: GraphicsLayer,
        bw: Int,
        bh: Int,
        validW: Float,
        validH: Float,
        maxLod: Int,
    ) {
        var x = 0
        var prevX = 0
        for (i in 1..maxLod) {
            val lw = bw shr i
            val lh = bh shr i
            val layer = layers[i] ?: context.createGraphicsLayer().also {
                it.clip = true
                it.compositingStrategy = CompositingStrategy.Offscreen
                layers[i] = it
            }
            val vx = if (i == 1 && validW < bw) max(0.5f, floor(validW * 0.5f) - 0.5f) else max(0.5f, lw - 0.5f)
            val vy = if (i == 1 && validH < bh) max(0.5f, floor(validH * 0.5f) - 0.5f) else max(0.5f, lh - 0.5f)
            val key = keys[i]
            if (layer.renderEffect == null || key[0] != vx || key[1] != vy || key[2] != bw.toFloat() || key[3] != bh.toFloat()) {
                val shader = SharedLiquidShaders.strip()
                shader.setFloatUniform("uValid", vx, vy)
                shader.setFloatUniform("uAt", x.toFloat(), lw.toFloat(), lh.toFloat())
                // 第 1 级的内容录制时已经缩小一半；其余各级直接从上一级的位置按两倍步长取
                shader.setFloatUniform("uFrom", prevX.toFloat(), if (i == 1) 1f else 2f)
                layer.renderEffect = shader.renderEffect("content")
                key[0] = vx
                key[1] = vy
                key[2] = bw.toFloat()
                key[3] = bh.toFloat()
            }
            val previous = layers[i - 1]
            layer.recordClipped(density, layoutDirection, IntSize(x + lw, bh shr 1)) {
                if (previous == null) {
                    clipRect(0f, 0f, lw.toFloat(), lh.toFloat()) {
                        scale(0.5f, 0.5f, Offset.Zero) { drawLayer(l0) }
                    }
                } else {
                    drawLayer(previous)
                }
            }
            prevX = x
            x += lw + 2
        }
        for (i in maxLod + 1..LiquidMaxLod) {
            layers[i]?.let { context.releaseGraphicsLayer(it) }
            layers[i] = null
        }
        levels = maxLod
        builtW = bw
        builtH = bh
    }

    /** 交出全部图层并清空，由 [take] 决定何时释放 */
    fun clear(take: (GraphicsLayer) -> Unit) {
        for (i in layers.indices) {
            layers[i]?.let(take)
            layers[i] = null
        }
        levels = 0
        builtW = 0
        builtH = 0
    }
}
