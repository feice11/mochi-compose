// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.abs
import kotlin.random.Random

/** 噪点贴图的边长（px），平铺使用 */
private const val GrainTile = 64

/** 噪点最多把颜色改动几个 8 位色阶 */
private const val GrainLevels = 3

private val GrainBrush by lazy(LazyThreadSafetyMode.NONE) {
    ShaderBrush(ImageShader(grainTile(), TileMode.Repeated, TileMode.Repeated))
}

/**
 * 在模糊好的画面上盖一层很淡的细噪点，打散缩小计算留下的格子和 8 位颜色的色带。
 * 贴图只生成一次，每次绘制只多一个平铺矩形。
 */
internal fun DrawScope.drawBlurGrain(size: Size = this.size) {
    drawRect(GrainBrush, size = size)
}

/**
 * 每个点的明暗，范围 `-GrainLevels..GrainLevels`，明暗各半。
 * 白噪声减去四周的平均值，只留下细碎的起伏，平铺后看不出块状花纹；再按大小排名分级，各级数量相同。
 */
internal fun grainLevels(): IntArray {
    val random = Random(20)
    val n = GrainTile
    val white = FloatArray(n * n) { random.nextFloat() }
    val high = FloatArray(n * n) { i ->
        val x = i % n
        val y = i / n
        var sum = 0f
        for (dy in -1..1) for (dx in -1..1) sum += white[((y + dy + n) % n) * n + (x + dx + n) % n]
        white[i] - sum / 9f
    }
    val order = (0 until n * n).sortedBy { high[it] }
    val steps = GrainLevels * 2 + 1
    val out = IntArray(n * n)
    order.forEachIndexed { rank, i -> out[i] = rank * steps / (n * n) - GrainLevels }
    return out
}

private fun grainTile(): ImageBitmap {
    val levels = grainLevels()
    val image = ImageBitmap(GrainTile, GrainTile)
    val canvas = Canvas(image)
    val paint = Paint().apply {
        isAntiAlias = false
        strokeWidth = 1f
    }
    for (level in -GrainLevels..GrainLevels) {
        if (level == 0) continue
        val points = levels.indices.filter { levels[it] == level }.map { Offset(it % GrainTile + 0.5f, it / GrainTile + 0.5f) }
        paint.color = (if (level > 0) Color.White else Color.Black).copy(alpha = abs(level) / 255f)
        canvas.drawPoints(PointMode.Points, points, paint)
    }
    return image
}
