// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.VertexMode
import androidx.compose.ui.graphics.Vertices
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil
import kotlin.math.exp

internal actual class FlyTexture actual constructor(actual val image: ImageBitmap) {
    private val shader by lazy { ImageShader(image) }
    private val mesh by lazy {
        val count = (FlyMeshCols + 1) * (FlyMeshRows + 1)
        val uv = List(count) { i ->
            val x = i % (FlyMeshCols + 1)
            val y = i / (FlyMeshCols + 1)
            Offset(image.width.toFloat() * x / FlyMeshCols, image.height.toFloat() * y / FlyMeshRows)
        }
        Vertices(VertexMode.Triangles, uv, uv, List(count) { Color.White }, MeshIndices)
    }

    actual fun drawMesh(canvas: Canvas, verts: FloatArray, paint: Paint) {
        val vertices = mesh
        verts.copyInto(vertices.positions)
        paint.shader = shader
        canvas.drawVertices(vertices, BlendMode.Modulate, paint)
        paint.shader = null
    }
}

private val MeshIndices = buildList {
    for (y in 0 until FlyMeshRows) {
        for (x in 0 until FlyMeshCols) {
            val a = y * (FlyMeshCols + 1) + x
            val b = a + FlyMeshCols + 1
            add(a)
            add(b)
            add(b + 1)
            add(a)
            add(b + 1)
            add(a + 1)
        }
    }
}

internal actual fun blurFlyText(image: ImageBitmap, color: Color, sw: Int, sh: Int, radius: Float): ImageBitmap {
    // 只在字形首次入缓存时做两次一维高斯卷积，透明留边随字形一起参与采样。
    val sigma = radius * 0.57735f + 0.5f
    val reach = ceil(3f * sigma).toInt()
    val weights = FloatArray(reach * 2 + 1) { i ->
        val d = (i - reach) / sigma
        exp(-0.5f * d * d)
    }
    val sum = weights.sum()
    val paint = Paint().apply {
        filterQuality = FilterQuality.Low
        colorFilter = ColorFilter.tint(color.copy(alpha = 1f))
        blendMode = BlendMode.Plus
    }
    val tmp = ImageBitmap(sw, sh)
    val dst = ImageBitmap(sw, sh)
    val srcSize = IntSize(image.width, image.height)
    val size = IntSize(sw, sh)
    val horizontal = Canvas(tmp)
    for (i in weights.indices) {
        paint.alpha = weights[i] / sum
        horizontal.drawImageRect(image, IntOffset.Zero, srcSize, IntOffset(i - reach, 0), size, paint)
    }
    paint.colorFilter = null
    val vertical = Canvas(dst)
    for (i in weights.indices) {
        paint.alpha = weights[i] / sum
        vertical.drawImage(tmp, Offset(0f, (i - reach).toFloat()), paint)
    }
    return dst
}
