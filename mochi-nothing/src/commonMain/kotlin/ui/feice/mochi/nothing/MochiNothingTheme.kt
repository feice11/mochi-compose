// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nothing

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiMotionScheme
import ui.feice.mochi.theme.MochiShapes
import ui.feice.mochi.theme.MochiTextStyles
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.animateMochiColorScheme
import ui.feice.mochi.theme.defaultMotionScheme
import ui.feice.mochi.theme.defaultShapes
import ui.feice.mochi.theme.defaultTextStyles

private val SolidNothingMaterials = MochiMaterials()

/**
 * Optional colors and control palette. Typography defaults to Mochi, with [nothingTextStyles] available as an opt-in.
 * Dark mode defaults to an MD3 neutral surface hierarchy; set [pureBlackDark] to true for a pure black canvas.
 * [materials] works like in every other theme: pass `mochiGlassMaterials()` or `iosMaterials(glass = …, blur = …)` from mochi-ios
 * to turn on liquid glass bars or scroll-edge blur; the default is solid bars.
 */
@Composable
public fun MochiNothingTheme(
    isDark: Boolean = isSystemInDarkTheme(),
    pureBlackDark: Boolean = false,
    textStyles: MochiTextStyles = defaultTextStyles(),
    shapes: MochiShapes = defaultShapes(),
    motionScheme: MochiMotionScheme = defaultMotionScheme(),
    materials: MochiMaterials = SolidNothingMaterials,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalMochiControlPalette provides nothingControlPalette(isDark)) {
        MochiTheme(
            colors = animateMochiColorScheme(nothingColorScheme(isDark, pureBlackDark = pureBlackDark)),
            textStyles = textStyles,
            shapes = shapes,
            motionScheme = motionScheme,
            materials = materials,
            content = content,
        )
    }
}

@Deprecated("Binary compatibility bridge", level = DeprecationLevel.HIDDEN)
@Composable
public fun MochiNothingTheme(
    isDark: Boolean = isSystemInDarkTheme(),
    textStyles: MochiTextStyles = defaultTextStyles(),
    shapes: MochiShapes = defaultShapes(),
    motionScheme: MochiMotionScheme = defaultMotionScheme(),
    materials: MochiMaterials = SolidNothingMaterials,
    content: @Composable () -> Unit,
) {
    MochiNothingTheme(
        isDark = isDark,
        pureBlackDark = false,
        textStyles = textStyles,
        shapes = shapes,
        motionScheme = motionScheme,
        materials = materials,
        content = content,
    )
}
