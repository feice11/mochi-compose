// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import org.junit.Assert.assertEquals
import org.junit.Test
import ui.feice.mochi.basic.TabBarLink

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
    fun intermediateLabelExpandsOnlyWhileDragging() {
        val link = TabBarLink(0)
        link.pageFocus = { if (it == 1) 0f else 0.5f }
        assertEquals(0f, link.inlineFocus(1, false, 1f), 0f)
        assertEquals(0.5f, link.inlineFocus(2, false, 0f), 0f)
        assertEquals(1f, link.inlineFocus(1, true, 1f), 0f)
        link.swipe = 1f
        assertEquals(1f, link.inlineFocus(1, false, 1f), 0f)
    }
}
