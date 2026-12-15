// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass.engine

/** 仅用于 appear 显式请求的光学模糊，不控制任何位置或尺寸。 */
internal object LiquidTracks {
    /** 融合时内容的模糊（pt）：0 起，0.2s 约 3.8pt，0.45s 清楚 */
    val ContentBlur =
        floatArrayOf(
            0f,
            0f,
            0f,
            0.25f,
            0.8f,
            1.35f,
            1.75f,
            2.05f,
            2.4f,
            2.75f,
            3.15f,
            3.5f,
            3.75f,
            3.8f,
            3.75f,
            3.55f,
            3.3f,
            3.15f,
            3f,
            2.7f,
            2.4f,
            2.1f,
            1.85f,
            1.5f,
            1.15f,
            0.8f,
            0.47f,
            0.2f,
            0f,
        )
}

/** 按 60Hz 取样的数组在时刻 [t]（秒）的值，线性插值，超出两端取端点 */
internal fun FloatArray.at(t: Float): Float {
    val i = maxOf(0f, t * 60f)
    val j = minOf(size - 1, i.toInt())
    if (j >= size - 1) return this[size - 1]
    val f = i - j
    return this[j] + (this[j + 1] - this[j]) * f
}
