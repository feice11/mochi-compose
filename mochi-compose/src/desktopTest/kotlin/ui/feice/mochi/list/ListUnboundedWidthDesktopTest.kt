// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.theme.MochiTheme

/** 宽度没有上限时，列表卡片和列表行按内容的宽度排，不会因为算出无限宽而崩溃。 */
class ListUnboundedWidthDesktopTest {
    private fun sizeOf(segmented: Boolean = false, content: @Composable (Modifier) -> Unit): IntSize {
        var size = IntSize.Zero
        val scene = ImageComposeScene(400, 600, Density(1f)) {
            MochiTheme {
                CompositionLocalProvider(LocalMochiSegmentedLists provides segmented) {
                    Box(Modifier.wrapContentSize()) { content(Modifier.onSizeChanged { size = it }) }
                }
            }
        }
        try {
            scene.render(0L).close()
        } finally {
            scene.close()
        }
        return size
    }

    @Test
    fun cardInMaxIntrinsicWidthFitsWidestRow() {
        for (segmented in listOf(false, true)) {
            val size = sizeOf(segmented) { modifier ->
                MochiListCard(modifier.width(IntrinsicSize.Max)) {
                    Box(Modifier.size(120.dp, 50.dp))
                    Box(Modifier.size(200.dp, 50.dp))
                }
            }
            assertEquals("segmented=$segmented", 200, size.width)
        }
    }

    @Test
    fun rowInMaxIntrinsicWidthFitsItsText() {
        val short = sizeOf { MochiListCard(it.width(IntrinsicSize.Max)) { MochiListRow("网络", value = "开") } }
        val long = sizeOf { MochiListCard(it.width(IntrinsicSize.Max)) { MochiListRow("网络和互联网", value = "已打开") } }
        assertTrue("$short", short.width in 33..399)
        assertTrue("$short $long", long.width > short.width)
    }

    @Test
    fun cardInHorizontalScrollFitsItsContent() {
        fun widthOf(title: String) = sizeOf { modifier ->
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                MochiListCard(modifier) { MochiListRow(title, value = "On") }
            }
        }.width
        val short = widthOf("Wi")
        val long = widthOf("Wi-Fi networks")
        assertTrue("$short $long", short > 32 && long < 400 && long > short + 40)
    }

    @Test
    fun boundedCardStillFillsWidth() {
        val size = sizeOf { MochiListCard(it) { MochiListRow("网络", value = "开") } }
        assertEquals(400, size.width)
    }
}
