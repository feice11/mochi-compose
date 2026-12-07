// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.ui.graphics.Color
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.PaletteStyle
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme

private val MarqueeGold = Color(0xFFEAC379)
private val StudioAmber = Color(0xFF71480D)

private val StudioLight by lazy {
    lightColorScheme(MarqueeGold, PaletteStyle.Fidelity).copy(
        primary = StudioAmber,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFF8E2B6),
        onPrimaryContainer = Color(0xFF342105),
        background = Color(0xFFF5EFE3),
        onBackground = Color(0xFF261F18),
        surface = Color(0xFFFAF6EE),
        onSurface = Color(0xFF261F18),
        surfaceVariant = Color(0xFFE8E0D2),
        onSurfaceVariant = Color(0xFF544A3D),
        surfaceTint = StudioAmber,
        surfaceBright = Color(0xFFFFFBF4),
        surfaceDim = Color(0xFFE4DCCD),
        surfaceContainerLowest = Color(0xFFFFFCF6),
        surfaceContainerLow = Color(0xFFFBF7EF),
        surfaceContainer = Color(0xFFF4EDE0),
        surfaceContainerHigh = Color(0xFFEDE5D8),
        surfaceContainerHighest = Color(0xFFE6DDCF),
    )
}

private val StudioDark by lazy {
    darkColorScheme(MarqueeGold, PaletteStyle.Fidelity).copy(
        primary = MarqueeGold,
        onPrimary = Color(0xFF352300),
        primaryContainer = Color(0xFF524023),
        onPrimaryContainer = Color(0xFFF8E2B6),
        background = Color(0xFF141315),
        onBackground = Color(0xFFF4EEE6),
        surface = Color(0xFF1C1A1C),
        onSurface = Color(0xFFF4EEE6),
        surfaceVariant = Color(0xFF453F3D),
        onSurfaceVariant = Color(0xFFCFC3B6),
        surfaceTint = MarqueeGold,
        surfaceBright = Color(0xFF3D393B),
        surfaceDim = Color(0xFF141315),
        surfaceContainerLowest = Color(0xFF100F11),
        surfaceContainerLow = Color(0xFF211F21),
        surfaceContainer = Color(0xFF272426),
        surfaceContainerHigh = Color(0xFF302C2E),
        surfaceContainerHighest = Color(0xFF393537),
    )
}

internal fun studioColorScheme(dark: Boolean): MochiColorScheme = if (dark) StudioDark else StudioLight
