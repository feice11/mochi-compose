// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.utils.smoothstep

class TabDepthTest {
    @Test
    fun twoPagesKeepTheirOriginalDepthCurve() {
        for (i in 0..100) {
            val t = i / 100f
            assertEquals(smoothstep(0.35f, 1f, t), tabDepthAlpha(t, maxOf(t, 1f - t)), 0f)
        }
    }

    @Test
    fun thirdPageCanTakeOverMidFadeWithoutHidingEveryLayer() {
        val minimum = smoothstep(0.35f, 1f, 0.5f)
        for (i in 0..100) {
            val incoming = i / 100f
            val outgoing = (1f - incoming) * 0.5f
            val peak = maxOf(incoming, outgoing)
            assertTrue(maxOf(tabDepthAlpha(incoming, peak), tabDepthAlpha(outgoing, peak)) >= minimum)
            assertEquals(0f, tabDepthAlpha(0f, peak), 0f)
        }
        assertEquals(minimum, tabDepthAlpha(0.25f, 0.25f), 0f)
        assertEquals(0f, tabDepthAlpha(0f, 0f), 0f)
    }
}
