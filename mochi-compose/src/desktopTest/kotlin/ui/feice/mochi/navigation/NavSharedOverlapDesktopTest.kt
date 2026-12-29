// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

/** 收回一张卡片的途中打开另一张：旧卡片的封面不能浮在新页面上面。 */
@OptIn(ExperimentalComposeUiApi::class)
class NavSharedOverlapDesktopTest {
    private val cover = MochiRoundedRectangle(12.dp)
    private lateinit var nav: MochiNavigator

    @Test
    fun aClosingCardStaysBelowThePageOpenedAfterIt() {
        var time = 0L
        val scene = ImageComposeScene(400, 800, Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(systemBarAppearance = false) {
                    nav = rememberMochiNavigator("home")
                    MochiNavHost(nav) { route -> if (route == "home") Home() else Detail(route) }
                }
            }
        }
        fun frame() = run {
            Snapshot.sendApplyNotifications()
            time += 16
            scene.render(time * 1_000_000).use { it.toComposeImageBitmap().toPixelMap() }
        }
        try {
            repeat(20) { frame() }
            nav.push("b", from = "card-b")
            repeat(120) { frame() }
            nav.pop()
            repeat(6) { frame() }
            val closing = nav.entries.last()
            assertTrue(closing.closing)
            nav.push("a", from = "card-a")

            var covered = 0
            var sawClosingCover = false
            for (i in 0 until 80) {
                val px = frame()
                if (closing !in nav.entries) break
                val green = (0 until 800).filter { y -> px[200, y].isGreen() }
                var red = 0
                for (y in 0 until 800) for (x in 0 until 400 step 4) if (px[x, y].isRed()) red++
                if (red > 0) sawClosingCover = true
                // 新页面铺开到足够大以后，它的中间一列往下连续是绿色，不能夹着旧卡片的红色封面
                if (green.size < 300) continue
                covered++
                val inside = (green.first()..green.last()).count { y -> (60..340 step 20).any { x -> px[x, y].isRed() } }
                assertEquals("第 $i 帧旧封面盖在新页面上", 0, inside)
            }
            assertTrue("没有拍到旧卡片正在收回的画面", sawClosingCover)
            assertTrue("没有拍到新页面盖住旧卡片的画面", covered > 0)
        } finally {
            scene.close()
        }
    }

    @Composable
    private fun Home() {
        Box(Modifier.fillMaxSize().background(Color.White)) {
            Card("a", 240, Color.Blue)
            Card("b", 400, Color.Red)
        }
    }

    @Composable
    private fun Card(id: String, top: Int, color: Color) {
        Box(
            Modifier
                .offset(20.dp, top.dp)
                .size(360.dp, 120.dp)
                .mochiNavSource("card-$id", 20.dp, Color.LightGray)
                .background(Color.LightGray, MochiRoundedRectangle(20.dp)),
        ) {
            Box(
                Modifier
                    .offset(20.dp, 20.dp)
                    .size(120.dp, 80.dp)
                    .mochiNavSharedElement("cover-$id", shape = cover)
                    .background(color, cover),
            )
        }
    }

    @Composable
    private fun Detail(id: String) {
        Box(Modifier.fillMaxSize().background(Color.Green)) {
            Box(
                Modifier
                    .offset(20.dp, 40.dp)
                    .size(360.dp, 200.dp)
                    .mochiNavSharedElement("cover-$id", shape = cover)
                    .background(if (id == "a") Color.Blue else Color.Red, cover),
            )
        }
    }

    private fun Color.isGreen() = green > 0.8f && red < 0.3f && blue < 0.3f

    private fun Color.isRed() = red > 0.7f && green < 0.3f && blue < 0.3f
}
