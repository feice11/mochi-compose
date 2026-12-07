// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ButtonContrastOverrideTest {
    @get:Rule val ui = createComposeRule()

    @Test
    fun customColorsReachButtonsIconsGroupsAndConfirmationsUnmodified() {
        val ink = Color(0x99442288)
        val disabled = Color(0x55880077)
        val received = mutableMapOf<String, Color>()

        @Composable fun Capture(key: String) {
            val color = LocalContentColor.current
            SideEffect { received[key] = color }
        }

        ui.setContent {
            MochiTheme(colors = lightColorScheme(), materials = MochiMaterials(bar = MochiGlass()), systemBarAppearance = false) {
                Column {
                    for (style in MochiButtonStyle.entries) {
                        val colors = MochiButtonDefaults.colors(style).copy(content = ink, disabledContent = disabled)
                        MochiButtonGroup {
                            MochiButton({}, style = style, colors = colors) { Capture(style.name) }
                            MochiIconButton({}, enabled = false, style = style, colors = colors) { Capture("disabled-${style.name}") }
                        }
                    }
                    MochiHoldButton({}, colors = MochiHoldButtonDefaults.colors(content = ink)) { Capture("hold") }
                    MochiHoldButton({}, enabled = false) { Capture("disabled-hold") }
                    val dialog = MochiDialogDefaults.colors(buttonContent = ink, onPrimary = ink, destructive = ink)
                    SideEffect {
                        received["dialog"] = dialog.buttonContent
                        received["dialog-primary"] = dialog.onPrimary
                        received["dialog-destructive"] = dialog.destructive
                    }
                }
            }
        }
        ui.runOnIdle {
            for (style in MochiButtonStyle.entries) {
                assertEquals(ink, received[style.name])
                assertEquals(disabled, received["disabled-${style.name}"])
            }
            for (name in listOf("hold", "dialog", "dialog-primary", "dialog-destructive")) assertEquals(ink, received[name])
            assertEquals(lightColorScheme().error.copy(alpha = MochiDefaults.DisabledAlpha), received["disabled-hold"])
        }
    }
}
