// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme

class ButtonContrastTest {
    @Test
    fun allStylesKeepThemeColorsAndPreserveDisabledColors() {
        for (original in listOf(lightColorScheme(), darkColorScheme())) {
            val cs = original.copy(
                primary = if (original.isDark) Color(0xFF0091FF) else Color(0xFF0088FF),
                onPrimary = Color.White,
                secondaryContainer = Color(0x50468BD4),
                onSecondaryContainer = Color(0x88AAAAAA),
            )
            for (style in MochiButtonStyle.entries) {
                for (sheet in listOf(false, true)) {
                    val colors = defaultButtonColors(style, cs, sheet, null, supportsTint = true)
                    val face = colors.container.compositeOver(cs.surface)
                    assertTrue("$style on $face", contrastRatio(colors.content.compositeOver(face), face) >= MinButtonContentContrast)
                    assertEquals(cs.onSurface.copy(alpha = 0.38f), colors.disabledContent)
                    if (style.solid == MochiButtonStyle.Filled) {
                        assertEquals(cs.primary, colors.container)
                        assertEquals(cs.onPrimary, colors.content)
                    }
                    if (style == MochiButtonStyle.Text || style == MochiButtonStyle.Outlined) {
                        assertEquals(Color.Transparent, colors.container)
                        assertTrue(colors.content.blue > colors.content.red)
                    }
                }
            }
        }
    }

    @Test
    fun glassUsesItsTintOrFallbackAndLegacyProminentUsesTheSurface() {
        val cs = lightColorScheme().copy(
            surface = Color.White,
            primary = Color(0xFF15152A),
            onPrimary = Color.White,
            secondaryContainer = Color.White,
            onSecondaryContainer = Color.Black,
        )
        val material = MochiGlass(tint = Color.Yellow, fallback = Color.Black)
        val tinted = defaultButtonColors(MochiButtonStyle.Glass, cs, false, material, supportsTint = true)
        val untinted = defaultButtonColors(MochiButtonStyle.Glass, cs, false, material.copy(tint = null), supportsTint = true)
        val legacy = defaultButtonColors(MochiButtonStyle.ProminentGlass, cs, false, material, supportsTint = false)
        assertEquals(Color.Black, tinted.content)
        assertTrue(contrastRatio(untinted.content, Color.Black) >= 4.5f)
        assertTrue(contrastRatio(legacy.content, cs.surface) >= 4.5f)
        assertEquals(Color.White, defaultButtonColors(MochiButtonStyle.ProminentGlass, cs, false, null, false).content)
    }

    @Test
    fun iosSemanticColorsStayOnLightButtonFaces() {
        val gray = Color(0xFFE9E9EB)
        for (accent in listOf(Color(0xFFFF3B30), Color(0xFF007AFF))) {
            assertEquals(accent, buttonContentColor(Color.White, accent))
            assertEquals(accent, buttonContentColor(gray, accent))
            assertEquals(Color.White, buttonContentColor(accent, Color.White))
        }
    }

    @Test
    fun readableDefaultForegroundRetainsHueAndAlpha() {
        val preferred = Color(0xDB0C3462)
        assertEquals(preferred, buttonContentColor(Color.White, preferred))
        val translucent = Color.Black.copy(alpha = 0.12f)
        val corrected = buttonContentColor(Color.White, translucent)
        assertTrue(contrastRatio(corrected.compositeOver(Color.White), Color.White) >= MinButtonContentContrast)
    }

    @Test
    fun destructiveConfirmationRemainsReadableAcrossTheMovingProgressFill() {
        for (surface in listOf(Color.White, Color.Black)) {
            val red = Color(0xFFFF3B30)
            val fill = red.copy(alpha = 0.18f)
            val progress = red.copy(alpha = 0.3f)
            val rest = fill.compositeOver(surface)
            val held = progress.compositeOver(rest)
            val ink = holdButtonContentColor(fill, progress, surface, red)
            assertTrue(contrastRatio(ink, rest) >= MinButtonContentContrast)
            assertTrue(contrastRatio(ink, held) >= MinButtonContentContrast)
            assertTrue(ink.red > ink.blue)
        }
    }
}
