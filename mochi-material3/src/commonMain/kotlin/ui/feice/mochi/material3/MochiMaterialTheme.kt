// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.MochiControlPalette
import ui.feice.mochi.theme.MochiHostTheme
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiShadows

private val SolidMaterials = MochiMaterials(scrollEdge = null)
private val ControlShadows = MochiShadows()

/**
 * 将当前 Material 3 主题的配色复制为 Mochi 配色。按颜色角色逐项读取，保留局部覆盖。
 * [dark] 默认比较表面色与文字色的亮度，传入值只改变明暗标记。
 */
@Composable
public fun materialMochiColorScheme(dark: Boolean = MaterialTheme.colorScheme.isDarkScheme): MochiColorScheme {
    val scheme = MaterialTheme.colorScheme
    return remember(scheme, dark) { scheme.mochiColors(dark) }
}

/**
 * 在当前 Material 3 主题内使用 Mochi。可只包一个控件，也可包一个页面。
 * [dark] 默认按表面与文字的相对亮度判断。自定义配色可传宿主自己的深色状态。
 * [useMochiControls] 开启 Mochi 控件交互和阴影。玻璃材质单独由 [materials] 控制。
 */
@Composable
public fun MochiMaterialTheme(
    dark: Boolean = MaterialTheme.colorScheme.isDarkScheme,
    materials: MochiMaterials = SolidMaterials,
    useMochiControls: Boolean = false,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val shapes = MaterialTheme.shapes
    val palette = remember(scheme) {
        MochiControlPalette(
            thumb = scheme.onPrimary,
            inactiveTrack = scheme.surfaceContainerHighest,
            sliderThumb = scheme.primary,
            listChevron = scheme.onSurfaceVariant,
            switchTrack = scheme.primary,
            fill = scheme.surfaceContainerHighest,
            listDivider = scheme.outlineVariant,
            tabSelected = scheme.onSecondaryContainer,
        )
    }
    CompositionLocalProvider(
        LocalMochiControlPalette provides palette,
        LocalMochiReduceMotion provides if (useMochiControls) LocalMochiReduceMotion.current else true,
    ) {
        MochiHostTheme(
            colors = materialMochiColorScheme(dark),
            textStyles = remember(type) { type.mochiTextStyles() },
            shapes = remember(shapes) { shapes.mochiShapes() },
            materials = materials,
            shadows = if (useMochiControls) ControlShadows else MochiShadows.None,
            controls = if (useMochiControls) null else MaterialControls,
            contentColor = LocalContentColor.current,
            textStyle = LocalTextStyle.current,
            content = content,
        )
    }
}
