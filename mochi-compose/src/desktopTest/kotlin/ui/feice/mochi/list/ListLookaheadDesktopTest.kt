// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiStatRow
import ui.feice.mochi.theme.MochiTheme

/** 宽屏页面和共享元素转场外面都有 LookaheadScope。列表里的内容临时加上图层、再摘掉，位置都不能变。 */
@OptIn(ExperimentalComposeUiApi::class)
class ListLookaheadDesktopTest {
    private var faded by mutableStateOf(false)

    @Test
    fun customContentInACard() = assertStaysInPlace { MochiListSection(header = "Header") { Marker() } }

    @Test
    fun customContentInASwipeRow() = assertStaysInPlace {
        MochiListSection { MochiSwipeRow(actions = persistentListOf(MochiSwipeAction("Delete", Color.Blue, onClick = {}))) { Marker() } }
    }

    @Test
    fun trailingContentInARow() = assertStaysInPlace { MochiListSection { MochiListRow("Title", trailing = { Marker() }) } }

    @Test
    fun customContentInAStatRow() = assertStaysInPlace { MochiStatRow { Marker() } }

    @Composable
    private fun Marker() = Box(Modifier.size(80.dp, 60.dp)) {
        Box((if (faded) Modifier.graphicsLayer { alpha = 0.8f } else Modifier).align(Alignment.Center)) {
            Spacer(Modifier.size(20.dp).background(Color.Red))
        }
    }

    private fun assertStaysInPlace(content: @Composable () -> Unit) {
        val plain = positions(lookahead = false, content)
        assertEquals("without lookahead: $plain", 1, plain.toSet().size)
        assertEquals("lookahead must not move the content", plain, positions(lookahead = true, content))
    }

    private fun positions(lookahead: Boolean, content: @Composable () -> Unit): List<IntOffset?> {
        faded = false
        val scene = ImageComposeScene(400, 300, Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme {
                    Box(Modifier.fillMaxSize().background(Color.White).padding(16.dp)) {
                        Box(Modifier.fillMaxWidth()) { if (lookahead) LookaheadScope { content() } else content() }
                    }
                }
            }
        }
        var time = 0L
        return scene.use {
            List(5) { step ->
                if (step > 0) faded = !faded
                repeat(4) {
                    Snapshot.sendApplyNotifications()
                    time += 16_666_667L
                    scene.render(time).close()
                }
                val pixels = scene.render(time).let { image -> image.toComposeImageBitmap().toPixelMap().also { image.close() } }
                var found: IntOffset? = null
                for (y in 0 until pixels.height) {
                    for (x in 0 until pixels.width) {
                        val color = pixels[x, y]
                        if (found == null && color.red - color.green > 0.5f && color.red - color.blue > 0.5f) found = IntOffset(x, y)
                    }
                }
                found
            }
        }
    }
}
