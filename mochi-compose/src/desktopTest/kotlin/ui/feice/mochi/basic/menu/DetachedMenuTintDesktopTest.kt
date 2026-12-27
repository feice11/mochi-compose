// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.list.MochiListPickerRow
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

/** 选择列表从灰色按钮里长出来，离开按钮以后应是菜单自己的白色，中途和收起时都不能是一大片灰。 */
class DetachedMenuTintDesktopTest {
    private var clock = 0L

    @Test
    fun panelIsNeverGreyAwayFromTheButton() {
        ImageComposeScene(720, 760, Density(2f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(lightColorScheme()) {
                    Box(Modifier.fillMaxSize().background(Color.White).padding(16.dp)) {
                        MochiListPickerRow("排序", persistentListOf("名称", "大小", "类型", "最近修改"), -1, {})
                    }
                }
            }
        }.use { scene ->
            repeat(30) { scene.frame() }
            scene.tap(BUTTON)
            val opening = List(40) { scene.frame().panelTone() }
            scene.tap(Offset(80f, 740f))
            val closing = List(40) { scene.frame().panelTone() }
            assertTrue("展开途中发灰：$opening", opening.all { it > 0.975f })
            assertTrue("收起途中发灰：$closing", closing.all { it > 0.975f })
        }
    }

    /** 面板经过的一块区域里最常见的亮度，文字和阴影占得少，不影响结果。 */
    private fun PixelMap.panelTone(): Float {
        val tones = HashMap<Int, Int>()
        for (y in 170 until 330 step 3) {
            for (x in 380 until 470 step 3) {
                val tone = (this[x, y].green * 255f).toInt()
                tones[tone] = (tones[tone] ?: 0) + 1
            }
        }
        return tones.maxBy { it.value }.key / 255f
    }

    private fun ImageComposeScene.frame(): PixelMap {
        Snapshot.sendApplyNotifications()
        clock += 16_666_667L
        return render(clock).use { it.toComposeImageBitmap().toPixelMap() }
    }

    private fun ImageComposeScene.tap(at: Offset) {
        sendPointerEvent(PointerEventType.Press, at, timeMillis = clock / 1_000_000, type = PointerType.Touch)
        frame()
        sendPointerEvent(PointerEventType.Release, at, timeMillis = clock / 1_000_000, type = PointerType.Touch)
    }

    private companion object {
        val BUTTON = Offset(640f, 84f)
    }
}
