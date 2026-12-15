// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

internal actual fun scaledThumbnail(source: ImageBitmap, width: Int, height: Int, blur: (IntArray) -> Unit): ImageBitmap {
    val result = ImageBitmap(width, height)
    val canvas = Canvas(result)
    val paint = Paint().apply {
        filterQuality = FilterQuality.Low
        blendMode = BlendMode.Src
        isAntiAlias = false
    }
    canvas.drawImageRect(source, IntOffset.Zero, IntSize(source.width, source.height), IntOffset.Zero, IntSize(width, height), paint)
    val pixels = IntArray(width * height)
    result.readPixels(pixels)
    blur(pixels)
    // ImageBitmap 只提供读像素接口，按行合并同色像素写回缩略图。
    for (y in 0 until height) {
        var x = 0
        while (x < width) {
            val start = x
            val color = pixels[y * width + x++]
            while (x < width && pixels[y * width + x] == color) x++
            paint.color = Color(color)
            canvas.drawRect(start.toFloat(), y.toFloat(), x.toFloat(), y + 1f, paint)
        }
    }
    return result
}
