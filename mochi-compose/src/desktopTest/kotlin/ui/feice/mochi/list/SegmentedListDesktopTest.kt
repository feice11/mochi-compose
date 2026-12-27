// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

/** 每行单独成块：页面红色、卡片绿色，沿一条竖线数出每一块和缝的高度（dp）。 */
class SegmentedListDesktopTest {
    @Test
    fun rowsAreSeparatedByAThinGap() {
        val rows = blocks(segmented = true) { Card() }
        assertEquals(listOf(56, 2, 72, 2, 72), rows)
    }

    @Test
    fun lazySectionMatchesTheCard() {
        val rows = blocks(segmented = true) {
            val green = colors()
            LazyColumn {
                mochiListSection("s", colors = green) {
                    row { MochiListRow("一", colors = green) }
                    row { MochiListRow("二", value = "值", colors = green) }
                    row { MochiListRow("三", subtitle = "说明", colors = green) }
                }
            }
        }
        assertEquals(listOf(56, 2, 72, 2, 72), rows)
    }

    @Test
    fun offByDefaultKeepsOneCard() {
        val rows = blocks(segmented = false) { Card() }
        assertEquals("默认应是一整张卡片，实际 $rows", 1, rows.size)
    }

    @Test
    fun outerCornersAreLargeAndInnerCornersAreSmall() {
        val map = render(segmented = true) { Card() }

        // 离左上角 3dp 的对角点：外角（20dp）在圆角外，行间小圆角（4dp）在圆角内
        fun isPage(xDp: Int, yDp: Int) = map[xDp * SCALE, yDp * SCALE].let { it.red > 0.9f && it.green < 0.1f }
        assertTrue("首行外角应露出页面", isPage(3, 3))
        assertTrue("行间圆角不该这么大", !isPage(3, 56 + 2 + 3))
        assertTrue("行间也应有小圆角", isPage(0, 56 + 2))
    }

    /** iOS 配色的次要文字是半透明的，不能画成不透明。 */
    @Test
    fun supportingTextKeepsItsOwnAlpha() {
        val map = render(segmented = false) {
            val colors = MochiListDefaults.colors(container = Color.White, content = Color.White, secondary = Color.Blue.copy(alpha = 0.3f))
            MochiListCard(colors = colors, animateHeight = false) {
                MochiListRow("一", subtitle = "说明", colors = colors)
                MochiListRow("二", value = "数值", colors = colors)
            }
        }
        var lowest = 1f
        for (y in 0 until map.height) for (x in 0 until map.width) map[x, y].let { if (it.blue > 0.9f) lowest = minOf(lowest, it.red) }
        assertTrue("应当能看到文字：$lowest", lowest < 0.9f)
        assertTrue("次要文字被画成了不透明：$lowest", lowest > 0.6f)
    }

    @Composable
    private fun colors() = MochiListDefaults.colors(container = Color.Green)

    @Composable
    private fun Card() = MochiListCard(colors = colors(), animateHeight = false) {
        MochiListRow("一", colors = colors())
        MochiListRow("二", value = "值", colors = colors())
        MochiListRow("三", subtitle = "说明", colors = colors())
    }

    private fun render(segmented: Boolean, content: @Composable () -> Unit): PixelMap =
        ImageComposeScene(width = 300 * SCALE, height = 260 * SCALE, density = Density(SCALE.toFloat())) {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiSegmentedLists provides segmented) {
                    Box(Modifier.fillMaxSize().background(Color.Red)) { content() }
                }
            }
        }.use { scene ->
            repeat(3) { scene.render(it * 16_000_000L).close() }
            scene.render(64_000_000L).toComposeImageBitmap().toPixelMap()
        }

    /** 沿靠右的竖线读：依次是行高、缝高、行高……末尾的页面不算 */
    private fun blocks(segmented: Boolean, content: @Composable () -> Unit): List<Int> {
        val map = render(segmented, content)
        val x = map.width - 30 * SCALE
        val runs = ArrayList<Pair<Boolean, Int>>()
        for (y in 0 until map.height) {
            val c = map[x, y]
            val page = c.red > 0.9f && c.green < 0.1f
            val previous = runs.lastOrNull()
            if (previous?.first == page) runs[runs.lastIndex] = page to previous.second + 1 else runs += page to 1
        }
        if (runs.last().first) runs.removeAt(runs.lastIndex)
        return runs.map { it.second / SCALE }
    }

    private companion object {
        const val SCALE = 2
    }
}
