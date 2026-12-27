// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.basic.LocalMochiControlStyle
import ui.feice.mochi.list.LocalMochiSegmentedLists

/** 整套外观：逐项修改互不影响，切换后每一项都生效，页面状态保留。 */
@OptIn(InternalComposeUiApi::class)
class MochiLookDesktopTest {
    private class Seen {
        var segmented = false
        var tonal = false
        var materials: MochiMaterials? = null
        var background = Color.Unspecified
        var state = 0
    }

    @Composable
    private fun Probe(seen: Seen) {
        val count = remember { mutableIntStateOf(++created) }
        seen.segmented = LocalMochiSegmentedLists.current
        seen.tonal = LocalMochiTonalSurfaces.current
        seen.materials = MochiTheme.materials
        seen.background = MochiTheme.colorScheme.background
        seen.state = count.intValue
        assertNull(LocalMochiControlStyle.current)
    }

    private var created = 0

    @Test
    fun customizeOnlyChangesWhatIsWritten() {
        val look = MochiLooks.Mochi.customize { lists = MochiListStyle.Separate }
        assertEquals(MochiListStyle.Separate, look.lists)
        assertEquals(MochiLooks.Mochi, look.customize { lists = MochiListStyle.Grouped })
        assertNotEquals(MochiLooks.Mochi, look)
        assertEquals(MochiListStyle.Grouped, MochiLooks.Mochi.lists)
        assertEquals(MochiLookColors.seed(Color.Red), MochiLookColors.seed(Color.Red))
        assertEquals(mochiGlassMaterials(), look.customize { glass = MochiGlassDefaults.Regular }.materials)
    }

    @Test
    fun mochiLookMatchesTheDefaultTheme() {
        assertEquals(MochiMaterials(), MochiLooks.Mochi.materials)
        val plain = Seen()
        val look = Seen()
        ImageComposeScene(200, 200, Density(1f)) { MochiTheme { Probe(plain) } }.use { it.render() }
        ImageComposeScene(200, 200, Density(1f)) { MochiTheme(MochiLooks.Mochi) { Probe(look) } }.use { it.render() }
        assertEquals(plain.background, look.background)
        assertEquals(plain.materials, look.materials)
        assertEquals(plain.segmented, look.segmented)
    }

    @Test
    fun tonalSurfacesUseTheSameStepsInDarkAsInLight() {
        val look = MochiLooks.Mochi.customize { colors = MochiLookColors.seed(Color.Red, tonalSurfaces = true) }
        for (dark in listOf(false, true)) {
            ImageComposeScene(200, 200, Density(1f)) {
                MochiTheme(look, isDark = dark) {
                    val colors = MochiTheme.colorScheme
                    assertEquals(colors.surfaceContainer, MochiDefaults.groupedBackground())
                    assertEquals(colors.surfaceContainer, MochiDefaults.sheetBackground())
                    assertEquals(colors.surfaceBright, MochiDefaults.groupedContainer())
                    assertEquals(colors.primary, MochiDefaults.sectionHeader())
                    assertEquals(Color.Green, MochiDefaults.sectionHeader(Color.Green))
                }
            }.use { it.render() }
        }
        // 纯黑背景保持纯黑，只有标题变色
        ImageComposeScene(200, 200, Density(1f)) {
            MochiTheme(look.customize { pureBlackDark = true }, isDark = true) {
                assertEquals(Color.Black, MochiDefaults.groupedBackground())
                assertEquals(MochiTheme.colorScheme.surfaceContainer, MochiDefaults.groupedContainer())
                assertEquals(MochiTheme.colorScheme.primary, MochiDefaults.sectionHeader())
            }
        }.use { it.render() }
    }

    @Test
    fun switchingLooksAppliesEveryPartAndKeepsState() {
        val seen = Seen()
        var look by mutableStateOf(MochiLooks.Mochi)
        ImageComposeScene(200, 200, Density(1f)) { MochiTheme(look, isDark = false) { Probe(seen) } }.use { scene ->
            var time = 0L
            fun run(frames: Int) = repeat(frames) {
                scene.render(time)
                time += 16_000_000L
                Thread.sleep(2)
            }
            run(5)
            val before = seen.background
            look = MochiLooks.Mochi.customize {
                colors = MochiLookColors.seed(Color.Red, tonalSurfaces = true)
                lists = MochiListStyle.Separate
                glass = MochiGlassDefaults.Regular
            }
            run(90)
            assertTrue(seen.segmented)
            assertTrue(seen.tonal)
            assertEquals(mochiGlassMaterials(), seen.materials)
            assertNotEquals(before, seen.background)
            look = MochiLooks.Mochi
            run(90)
            assertFalse(seen.segmented)
            assertEquals(before, seen.background)
            assertEquals(1, seen.state)
        }
    }

    @Test
    fun rapidSwitchesEndOnTheLastLook() {
        val seen = Seen()
        var look by mutableStateOf(MochiLooks.Mochi)
        ImageComposeScene(200, 200, Density(1f)) { MochiTheme(look, isDark = false) { Probe(seen) } }.use { scene ->
            var time = 0L
            repeat(120) { frame ->
                if (frame in 3..14) look = MochiLooks.Mochi.customize { lists = MochiListStyle.entries[frame % 2] }
                if (frame == 15) look = MochiLooks.Mochi.customize { lists = MochiListStyle.Separate }
                scene.render(time)
                time += 16_000_000L
                Thread.sleep(2)
            }
            assertTrue(seen.segmented)
            assertEquals(1, seen.state)
        }
    }

    @Test
    fun scopeChangesOnlyItsContent() {
        val outer = Seen()
        val inner = Seen()
        ImageComposeScene(200, 200, Density(1f)) {
            MochiTheme(MochiLooks.Mochi, isDark = true) {
                Probe(outer)
                MochiLookScope(MochiLooks.Mochi.customize { lists = MochiListStyle.Separate }) { Probe(inner) }
            }
        }.use { it.render() }
        assertFalse(outer.segmented)
        assertTrue(inner.segmented)
        assertEquals(outer.background, inner.background)
    }
}
