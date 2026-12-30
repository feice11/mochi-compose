// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import ui.feice.mochi.basic.LocalMochiControlStyle
import ui.feice.mochi.effect.content.MochiThemeRevealState
import ui.feice.mochi.effect.content.ThemeRevealBox
import ui.feice.mochi.effect.content.rememberMochiThemeRevealState
import ui.feice.mochi.list.LocalMochiSegmentedLists

/**
 * 使用一整套外观的主题，放在应用根部。换一套外观只需要改 [look]，页面代码不用动：
 *
 * ```kotlin
 * var look by remember { mutableStateOf(MochiLooks.Mochi) }
 *
 * MochiTheme(look = look) {
 *     MochiButton(onClick = { look = MochiLooks.Ios }) { Text("换成 iOS") }
 * }
 * ```
 *
 * 应用开着时更换 [look]，整个画面会从旧外观淡入新外观，页面和滚动位置保持不变。只换颜色时，颜色逐渐变化。
 * 想让新外观从手指处展开，把 [transition] 保存下来，在 `transition.reveal { look = … }` 里修改。
 *
 * 只给一部分界面换外观时用 [MochiLookScope]。
 *
 * @param look 使用哪套外观，现成的在 [MochiLooks]。
 * @param isDark 是否为深色，默认跟随系统。
 * @param shapes 圆角规格。
 * @param motionScheme 动画。
 * @param systemBarAppearance 是否根据深浅色调整系统状态栏和导航栏的图标颜色。
 * @param materials 栏、菜单和面板的材质，默认由 [look] 决定。需要给菜单、面板分别指定玻璃时才传。
 * @param shadows 各种浮层的阴影。
 * @param transition 更换外观时的过渡。
 * @param content 应用内容。
 */
@Composable
public fun MochiTheme(
    look: MochiLook,
    isDark: Boolean = isSystemInDarkTheme(),
    shapes: MochiShapes = defaultShapes(),
    motionScheme: MochiMotionScheme = defaultMotionScheme(),
    systemBarAppearance: Boolean = true,
    materials: MochiMaterials = look.materials,
    shadows: MochiShadows = LocalMochiShadows.current,
    transition: MochiThemeRevealState = rememberMochiThemeRevealState(),
    content: @Composable () -> Unit,
) {
    val target = AppliedLook(look, materials)
    var shown by remember { mutableStateOf(target) }
    // 已经要求过渡、还在截旧画面。截好以后由过渡来换，这之前一直显示旧的
    var waiting by remember { mutableStateOf(false) }
    val latest by rememberUpdatedState(target)
    val immediate = target.differsOnlyInColors(shown) || (transition.isRevealing && !waiting)
    val applied = if (immediate) target else shown
    SideEffect { if (immediate && shown != target) shown = target }
    LaunchedEffect(target) {
        if (target.differsOnlyInColors(shown)) return@LaunchedEffect
        waiting = true
        transition.crossfade {
            waiting = false
            shown = latest
        }
    }

    ThemeRevealBox(transition, propagateMinConstraints = true) {
        val current = applied.look
        val colors = animateMochiColorScheme(
            current.colors.colorScheme(isDark, current.pureBlackDark),
            animate = !transition.isRevealing,
        )
        ProvideLook(current, isDark) {
            MochiTheme(
                colors = colors,
                textStyles = current.textStyles ?: defaultTextStyles(),
                shapes = shapes,
                motionScheme = motionScheme,
                systemBarAppearance = systemBarAppearance,
                materials = applied.materials,
                shadows = shadows,
                content = content,
            )
        }
    }
}

/**
 * 只给一部分界面换外观，例如在设置页里预览另一套外观，或者让某一块固定使用一种样式。
 * 圆角、动画和阴影沿用外面的主题。
 *
 * ```kotlin
 * MochiLookScope(MochiLooks.Ios) { SettingsPreview() }
 * ```
 *
 * @param look 这部分界面使用的外观。
 * @param isDark 是否为深色，默认与外面的主题相同。
 * @param content 界面内容。
 */
@Composable
public fun MochiLookScope(look: MochiLook, isDark: Boolean = MochiTheme.colorScheme.isDark, content: @Composable () -> Unit) {
    val colors = look.colors.colorScheme(isDark, look.pureBlackDark)
    ProvideLook(look, isDark) {
        MochiHostTheme(
            colors = colors,
            textStyles = look.textStyles ?: defaultTextStyles(),
            shapes = MochiTheme.shapes,
            motionScheme = MochiTheme.motionScheme,
            materials = look.materials,
            shadows = MochiTheme.shadows,
            content = content,
        )
    }
}

/** 正在使用的外观，和 `MochiTheme` 单独指定的材质。 */
private data class AppliedLook(val look: MochiLook, val materials: MochiMaterials) {
    fun differsOnlyInColors(other: AppliedLook): Boolean = materials == other.materials && look.differsOnlyInColors(other.look)
}

/** 提供外观里不属于 [MochiTheme] 参数的部分。 */
@Composable
private fun ProvideLook(look: MochiLook, isDark: Boolean, content: @Composable () -> Unit) {
    val colors = look.colors
    val values = remember(look, isDark) {
        listOf(
            LocalMochiControlPalette provides colors.controlPalette(isDark),
            LocalMochiTonalSurfaces provides colors.tonalSurfaces,
            LocalMochiSegmentedLists provides (look.lists == MochiListStyle.Separate),
            LocalMochiControlStyle provides look.controls,
        ) + colors.providedValues(isDark, look.pureBlackDark)
    }
    CompositionLocalProvider(*values.toTypedArray(), content = content)
}
