// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import kotlin.test.Test
import kotlin.test.assertTrue
import ui.feice.mochi.anim.LocalMochiReduceMotion

/** 从关闭端按住拖到打开端松手：形变跟随位移进度，结算全程不得重放「圆 → 胶囊 → 圆」。 */
@OptIn(ExperimentalComposeUiApi::class)
class M3SwitchDragSettleTest {
    @Test
    fun dragToCheckedSideAndReleaseSettlesWithoutReplayingMorph() {
        var checked by mutableStateOf(false)
        val scene = ImageComposeScene(width = 416, height = 256, density = Density(4f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MaterialTheme {
                    MochiMaterialTheme {
                        Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                            M3Switch(checked = checked, onCheckedChange = { checked = it })
                        }
                    }
                }
            }
        }
        try {
            var clock = 0L
            fun advance(frames: Int = 1) {
                repeat(frames) {
                    clock += FrameNanos
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                }
            }
            // 拇指中心在轨道左缘 104px + 16dp 处，垂直居中 128px；慢速拖到轨道右缘内
            advance(4)
            scene.sendPointerEvent(PointerEventType.Press, position = Offset(168f, 128f), timeMillis = clock / 1_000_000L)
            advance(2)
            for (i in 1..17) {
                scene.sendPointerEvent(
                    PointerEventType.Move,
                    position = Offset(168f + 8f * i, 128f),
                    timeMillis = clock / 1_000_000L,
                )
                advance(1)
            }
            scene.sendPointerEvent(PointerEventType.Release, position = Offset(304f, 128f), timeMillis = clock / 1_000_000L)
            advance(2)
            assertTrue(checked, "slow drag past midpoint should toggle the switch on")

            // 结算全程逐帧量拇指外接宽高：重放形变会冲过按压圆宽度（旧实现的回归点）
            repeat(45) {
                clock += FrameNanos
                Snapshot.sendApplyNotifications()
                val image = scene.render(clock)
                val pixels = try {
                    image.toComposeImageBitmap().toPixelMap()
                } finally {
                    image.close()
                }
                // 轨道内三通道都明显亮于轨道的连续段即拇指
                var width = 0
                var run = 0
                var centerX = 0
                for (x in TrackLeft until TrackRight) {
                    if (pixels[x, CenterY].isThumb()) {
                        run++
                        if (run > width) {
                            width = run
                            centerX = x - run / 2
                        }
                    } else {
                        run = 0
                    }
                }
                var height = 0
                run = 0
                for (y in TrackTop until TrackBottom) {
                    if (pixels[centerX, y].isThumb()) run++ else run = 0
                    if (run > height) height = run
                }
                assertTrue(
                    width in 1..MaxThumbWidthPx,
                    "thumb width replays the morph during settle: $width px exceeds the 28dp pressed circle",
                )
                assertTrue(
                    height >= MinThumbHeightPx,
                    "thumb height dips below the unchecked circle during settle: $height px",
                )
            }
        } finally {
            scene.close()
        }
    }

    private fun Color.isThumb(): Boolean = red > 0.5f && green > 0.5f && blue > 0.5f

    private companion object {
        const val FrameNanos = 16_000_000L

        // 轨道 52×32dp（density 4 → 208×128px）居中于 416×256：横向 [104, 312)，纵向 [64, 192)
        const val TrackLeft = 104
        const val TrackRight = 312
        const val TrackTop = 64
        const val TrackBottom = 192
        const val CenterY = 128

        // 按压圆 28dp 留抗锯齿余量；旧实现重放形变时宽度冲过 30dp
        const val MaxThumbWidthPx = 118

        // 松手点最低为 0.8 行程处的 23dp 胶囊高，再留余量；旧实现重放时跌破 22dp
        const val MinThumbHeightPx = 88
    }
}
