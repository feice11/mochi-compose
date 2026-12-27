// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.ios

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.MochiControlPalette
import ui.feice.mochi.theme.MochiGlassDefaults
import ui.feice.mochi.theme.MochiLook
import ui.feice.mochi.theme.MochiLookColors
import ui.feice.mochi.theme.MochiLooks

/**
 * iOS 外观：系统颜色、分组卡片列表和液态玻璃。不想要玻璃时改掉这一项：
 *
 * ```kotlin
 * MochiTheme(look = MochiLooks.Ios.customize { glass = null }) { App() }
 * ```
 */
public val MochiLooks.Ios: MochiLook get() = IosLook

/** iOS 系统颜色。深色时背景默认是纯黑。 */
public val MochiLookColors.Companion.Ios: MochiLookColors get() = IosLookColors(highContrast = false)

/** 高对比度的 iOS 系统颜色，与系统设置里的「增强对比度」对应。 */
public val MochiLookColors.Companion.IosHighContrast: MochiLookColors get() = IosLookColors(highContrast = true)

private val IosLook: MochiLook = MochiLooks.Mochi.customize {
    colors = IosLookColors(highContrast = false)
    glass = MochiGlassDefaults.Regular
}

private data class IosLookColors(private val highContrast: Boolean) : MochiLookColors {
    @Composable
    override fun colorScheme(isDark: Boolean, pureBlackDark: Boolean?): MochiColorScheme =
        iosColorScheme(isDark, highContrast, pureBlackDark = pureBlackDark != false)

    override fun controlPalette(isDark: Boolean): MochiControlPalette = iosControlPalette(isDark, highContrast)

    override fun providedValues(isDark: Boolean, pureBlackDark: Boolean?): List<ProvidedValue<*>> =
        listOf(LocalIosPalette provides IosPalette.of(isDark, highContrast, pureBlackDark = pureBlackDark != false))
}
