// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.MochiTopBarStyle

class DemoSettingsTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private fun settings(name: String) = DemoSettings(name, temporaryFolder.root.toPath())

    @Test
    fun restartKeepsAppearanceAndRemovesLegacyKeys() {
        settings("appearance").edit().putBoolean("liquidGlass", true).putString("soundVolume", "1").apply()
        val first = DemoAppearance(settings("appearance"))
        assertTrue(first.glass)
        first.serif = true
        first.controller.colorSchemeMode = ColorSchemeMode.Dark
        first.controller.contrastLevel = 0.25
        first.tonalSurfaces = true
        first.segmentedLists = true
        first.materialControls = true
        first.finishOnboarding()
        first.markDirty()
        first.persist()
        val saved = settings("appearance")
        assertFalse(saved.contains("soundVolume"))
        val restored = DemoAppearance(saved)
        assertEquals(first.snapshot(), restored.snapshot())
        assertTrue(restored.tonalSurfaces && restored.controller.tonalSurfaces)
        assertTrue(restored.segmentedLists)
        assertTrue(restored.materialControls)
        assertFalse(restored.onboarding)
    }

    @Test
    fun choosingALookSetsEveryPartAndResets() {
        val appearance = DemoAppearance(settings("appearance"))
        for (look in DemoLook.entries) {
            appearance.select(look)
            assertFalse(look.name, appearance.customized)
            val text = demoTextStyles(false)
            val expected = look.look.customize {
                textStyles = text
                colors = appearance.look(text).colors
            }
            assertEquals(look.name, expected, appearance.look(text))
        }
        appearance.segmentedLists = true
        assertTrue(appearance.customized)
        appearance.resetPreset()
        assertFalse(appearance.customized)
    }

    /** 改动跟着各自的预设走：切走不丢，也不会带到别的预设上。 */
    @Test
    fun editsStayWithTheirLook() {
        val first = DemoAppearance(settings("appearance"))
        first.select(DemoLook.Ios)
        first.glass = false
        first.select(DemoLook.Material)
        assertFalse(first.customized)
        first.topBarStyle = MochiTopBarStyle.GradientBlur
        first.markDirty()
        first.persist()
        val restored = DemoAppearance(settings("appearance"))
        assertEquals(DemoLook.Material, restored.preset)
        assertEquals(MochiTopBarStyle.GradientBlur, restored.topBarStyle)
        restored.select(DemoLook.Ios)
        assertFalse(restored.glass)
        assertTrue(restored.customized)
        // 改回预设原来的值就等于没改
        restored.glass = true
        assertFalse(restored.customized)
        restored.select(DemoLook.Material)
        restored.resetPreset()
        assertEquals(DemoLook.Material.look.topBar, restored.topBarStyle)
    }

    /** 旧版本保存的设置算作对当前预设的改动，没保存过的项跟着预设走。 */
    @Test
    fun oldSettingsBecomeEditsOfTheCurrentLook() {
        settings("appearance").edit()
            .putString("look", "Material")
            .putBoolean("materialControls", false)
            .putBoolean("segmentedLists", true)
            .apply()
        val appearance = DemoAppearance(settings("appearance"))
        assertFalse(appearance.materialControls)
        assertTrue(appearance.segmentedLists)
        assertTrue(appearance.tonalSurfaces)
        assertFalse(settings("appearance").contains("materialControls"))
        assertFalse(DemoAppearance(settings("appearance")).materialControls)
        appearance.select(DemoLook.Mochi)
        assertFalse(appearance.customized)
    }

    @Test
    fun oldThemeChoicesBecomeLooks() {
        settings("appearance").edit().putString("style", "Ios").putString("nothingMode", "Dark").putBoolean("glass", true).apply()
        val ios = DemoAppearance(settings("appearance"))
        assertEquals(DemoLook.Ios, ios.preset)
        assertEquals(DemoShade.Dark, ios.controller.colorSchemeMode.shade)
        settings("old").edit().putString("style", "Mochi").putBoolean("nothingPalette", true).apply()
        assertEquals(DemoColors.Nothing, DemoAppearance(settings("old")).colors)
    }

    @Test
    fun unavailableWallpaperColorsPreserveShade() {
        for ((old, expected) in listOf(
            ColorSchemeMode.MonetLight to ColorSchemeMode.Light,
            ColorSchemeMode.MonetDark to ColorSchemeMode.Dark,
            ColorSchemeMode.MonetSystem to ColorSchemeMode.System,
        )) {
            settings("appearance").edit().putString("mochiMode", old.name).apply()
            assertEquals(expected, DemoAppearance(settings("appearance")).controller.colorSchemeMode)
        }
    }

    @Test
    fun invalidValuesFallBackWithoutChangingOtherPreferences() {
        settings("language").edit().putString("language", "es").apply()
        settings("appearance").edit().putString("mochiMode", "unknown").putString("mochiSeed", "NaN").apply()
        val appearance = DemoAppearance(settings("appearance"))
        assertEquals(ColorSchemeMode.System, appearance.controller.colorSchemeMode)
        assertEquals("es", settings("language").getString("language", null))
    }
}
