// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nothing

import androidx.compose.runtime.Composable
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.MochiControlPalette
import ui.feice.mochi.theme.MochiLook
import ui.feice.mochi.theme.MochiLookColors
import ui.feice.mochi.theme.MochiLooks

/**
 * Nothing 外观：黑白灰配色，用红色表示选中。文字默认与 Mochi 相同，想要 Nothing 风格的标题：
 *
 * ```kotlin
 * val titles = nothingTextStyles()
 * val look = remember(titles) { MochiLooks.Nothing.customize { textStyles = titles } }
 * MochiTheme(look = look) { App() }
 * ```
 */
public val MochiLooks.Nothing: MochiLook get() = NothingLook

/** Nothing 的黑白灰配色，用红色表示选中。深色时背景默认是深灰。 */
public val MochiLookColors.Companion.Nothing: MochiLookColors get() = NothingLookColors

private val NothingLook: MochiLook = MochiLooks.Mochi.customize { colors = NothingLookColors }

private object NothingLookColors : MochiLookColors {
    @Composable
    override fun colorScheme(isDark: Boolean, pureBlackDark: Boolean?): MochiColorScheme =
        nothingColorScheme(isDark, pureBlackDark = pureBlackDark == true)

    override fun controlPalette(isDark: Boolean): MochiControlPalette = nothingControlPalette(isDark)
}
