// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.skia

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MochiRendererTest {
    @Test
    fun autoSelectsSkiaOnlyOnPieThrough12L() {
        for (sdk in 23..36) {
            val expected = if (sdk in 28..32) MochiRenderer.Skia else MochiRenderer.AndroidX
            assertEquals("SDK $sdk", expected, MochiRenderer.Auto.resolve(sdk))
        }
    }

    @Test
    fun manualSelectionKeepsTheSkiaMinimum() {
        assertThrows(IllegalArgumentException::class.java) { MochiRenderer.Skia.resolve(27) }
        assertEquals(MochiRenderer.Skia, MochiRenderer.Skia.resolve(28))
        assertEquals(MochiRenderer.Skia, MochiRenderer.Skia.resolve(34))
        assertEquals(MochiRenderer.AndroidX, MochiRenderer.AndroidX.resolve(31))
    }
}
