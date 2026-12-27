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
        first.controller.tonalSurfaces = true
        first.segmentedLists = true
        first.materialControls = true
        first.finishOnboarding()
        first.markDirty()
        first.persist()
        val saved = settings("appearance")
        assertFalse(saved.contains("soundVolume"))
        val restored = DemoAppearance(saved)
        assertEquals(first.snapshot(), restored.snapshot())
        assertTrue(restored.controller.tonalSurfaces)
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
        appearance.select(appearance.preset)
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
