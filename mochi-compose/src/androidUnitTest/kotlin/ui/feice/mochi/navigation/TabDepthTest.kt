// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import org.junit.Assert.assertEquals
import org.junit.Test
import ui.feice.mochi.basic.TabInlineFocus

class TabDepthTest {
    @Test
    fun switchingAndReversingKeepTheWholeImageCovered() {
        for (i in 0..100) {
            val t = i / 100f
            checkComposition(1f - t, t)
            checkComposition(t, (1f - t) * 0.5f, (1f - t) * 0.5f)
            checkComposition(t * 0.1f, 0f, t * 0.9f, 1f - t)
        }
        assertEquals(0f, tabDepthAlpha(0f, 0f), 0f)
        assertEquals(0.5f, tabDepthAlpha(0.5f, tabDepthWeight(0.5f)), 0f)
    }

    private fun checkComposition(vararg progress: Float) {
        var total = 0f
        val alpha = FloatArray(progress.size) { i ->
            tabDepthAlpha(progress[i], total).also { total += tabDepthWeight(progress[i]) }
        }
        var remaining = 1f
        for (i in progress.indices.reversed()) {
            assertEquals(tabDepthWeight(progress[i]) / total, alpha[i] * remaining, 0.00001f)
            remaining *= 1f - alpha[i]
        }
        assertEquals(0f, remaining, 0.00001f)
    }

    @Test
    fun intermediateLabelExpandsOnlyWhileDraggingAndStaysContinuousOnRelease() {
        val focus = TabInlineFocus(0)
        // 非相邻点选 0 -> 2（含按下停留与松手过渡全程）：中间项 1 始终为 0，两端之和恒为 1，松手时刻零回跳
        focus.retarget(target = 2, pos = 0f, count = 3)
        assertEquals(0f, focus.select(index = 1, pos = 1f, count = 3), 0f)
        assertEquals(0.5f, focus.select(index = 0, pos = 1f, count = 3), 0f)
        assertEquals(0.5f, focus.select(index = 2, pos = 1f, count = 3), 0f)
        focus.endGesture(target = 2, pos = 1.6f, count = 3)
        assertEquals(0f, focus.select(index = 1, pos = 1.6f, count = 3), 0f)
        assertEquals(0.2f, focus.select(index = 0, pos = 1.6f, count = 3), 0.0001f)
        assertEquals(0.8f, focus.select(index = 2, pos = 1.6f, count = 3), 0.0001f)

        // 停稳在 2 后开始越过阈值拖拽滑选或横滑页面：经过中间项 1 时正常展开
        assertEquals(1f, focus.select(index = 2, pos = 2f, count = 3), 0f)
        focus.beginScrub(pos = 2f, count = 3)
        assertEquals(1f, focus.select(index = 1, pos = 1f, count = 3), 0f)
        focus.endGesture(target = 0, pos = 0f, count = 3)
        assertEquals(1f, focus.select(index = 1, pos = 1f, count = 3, swiping = true), 0f)
    }
}
