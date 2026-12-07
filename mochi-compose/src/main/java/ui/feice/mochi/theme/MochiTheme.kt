// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package ui.feice.mochi.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import ui.feice.mochi.haptic.LocalMochiHapticSpec
import ui.feice.mochi.haptic.MochiFeedback
import ui.feice.mochi.haptic.MochiHaptic
import ui.feice.mochi.haptic.MochiHapticSpec
import ui.feice.mochi.haptic.currentMochiFeedback
import ui.feice.mochi.haptic.currentMochiHaptic
import ui.feice.mochi.sound.LocalMochiSoundSpec
import ui.feice.mochi.sound.MochiSound
import ui.feice.mochi.sound.MochiSoundSpec
import ui.feice.mochi.sound.currentMochiSound

/**
 * 组件库主题：MD3 Expressive 的配色 / 字阶 / 形状 / 动效 / 触感 / 音效。
 */
@Composable
public fun MochiTheme(
    controller: ThemeController = remember { ThemeController() },
    textStyles: MochiTextStyles = defaultTextStyles(),
    shapes: MochiShapes = defaultShapes(),
    motionScheme: MochiMotionScheme = defaultMotionScheme(),
    systemBarAppearance: Boolean = true,
    materials: MochiMaterials = LocalMochiMaterials.current,
    shadows: MochiShadows = LocalMochiShadows.current,
    hapticSpec: MochiHapticSpec = LocalMochiHapticSpec.current,
    soundSpec: MochiSoundSpec = LocalMochiSoundSpec.current,
    content: @Composable () -> Unit,
) {
    MochiTheme(
        colors = animateMochiColorScheme(controller.currentColorScheme()),
        textStyles = textStyles,
        shapes = shapes,
        motionScheme = motionScheme,
        systemBarAppearance = systemBarAppearance,
        materials = materials,
        shadows = shadows,
        hapticSpec = hapticSpec,
        soundSpec = soundSpec,
        content = content,
    )
}

/** 配色平滑过渡。 */
@Composable
public fun animateMochiColorScheme(target: MochiColorScheme, animate: Boolean = true): MochiColorScheme {
    val state = remember { SchemeTransition(target) }
    LaunchedEffect(target, animate) {
        if (target == state.to && (!animate || !state.progress.isRunning)) return@LaunchedEffect
        if (!animate) {
            state.from = target
            state.to = target
            state.progress.snapTo(1f)
            return@LaunchedEffect
        }
        state.from = state.current()
        state.to = target
        state.progress.snapTo(0f)
        state.progress.animateTo(1f, tween(ColorTransitionMillis, easing = FastOutSlowInEasing))
    }
    return if (animate) state.current() else target
}

@Stable
private class SchemeTransition(initial: MochiColorScheme) {
    var from by mutableStateOf(initial)
    var to by mutableStateOf(initial)
    val progress = Animatable(1f)
    private val interpolator = ColorSchemeInterpolator()

    fun current(): MochiColorScheme = interpolator.at(from, to, progress.value)
}

private const val ColorTransitionMillis = 420

/** 直接传入配色的 [MochiTheme] 重载。 */
@Composable
public fun MochiTheme(
    colors: MochiColorScheme,
    textStyles: MochiTextStyles = defaultTextStyles(),
    shapes: MochiShapes = defaultShapes(),
    motionScheme: MochiMotionScheme = defaultMotionScheme(),
    systemBarAppearance: Boolean = true,
    materials: MochiMaterials = LocalMochiMaterials.current,
    shadows: MochiShadows = LocalMochiShadows.current,
    hapticSpec: MochiHapticSpec = LocalMochiHapticSpec.current,
    soundSpec: MochiSoundSpec = LocalMochiSoundSpec.current,
    content: @Composable () -> Unit,
) {
    MochiWideGamutWindowEffect()
    MochiGraphicsWindowEffect()
    if (systemBarAppearance) MochiSystemBarsEffect(colors.isDark)
    CompositionLocalProvider(
        LocalMochiColorScheme provides colors,
        LocalMochiTextStyles provides textStyles,
        LocalMochiShapes provides shapes,
        LocalMochiMotionScheme provides motionScheme,
        LocalMochiMaterials provides materials,
        LocalMochiShadows provides shadows,
        LocalMochiHapticSpec provides hapticSpec,
        LocalMochiSoundSpec provides soundSpec,
        LocalContentColor provides colors.onSurface,
        LocalTextStyle provides textStyles.bodyLarge,
        content = content,
    )
}

/** 读取当前主题令牌与感官反馈句柄。 */
public object MochiTheme {
    public val colorScheme: MochiColorScheme
        @Composable @ReadOnlyComposable
        get() = LocalMochiColorScheme.current

    public val textStyles: MochiTextStyles
        @Composable @ReadOnlyComposable
        get() = LocalMochiTextStyles.current

    public val shapes: MochiShapes
        @Composable @ReadOnlyComposable
        get() = LocalMochiShapes.current

    public val motionScheme: MochiMotionScheme
        @Composable @ReadOnlyComposable
        get() = LocalMochiMotionScheme.current

    public val materials: MochiMaterials
        @Composable @ReadOnlyComposable
        get() = LocalMochiMaterials.current

    public val shadows: MochiShadows
        @Composable @ReadOnlyComposable
        get() = LocalMochiShadows.current

    public val hapticSpec: MochiHapticSpec
        @Composable @ReadOnlyComposable
        get() = LocalMochiHapticSpec.current

    public val soundSpec: MochiSoundSpec
        @Composable @ReadOnlyComposable
        get() = LocalMochiSoundSpec.current

    public val haptic: MochiHaptic
        @Composable @ReadOnlyComposable
        get() = currentMochiHaptic()

    public val sound: MochiSound
        @Composable @ReadOnlyComposable
        get() = currentMochiSound()

    /** 统一声震反馈入口：组件优先调用 `MochiTheme.feedback.perform(...)`。 */
    public val feedback: MochiFeedback
        @Composable @ReadOnlyComposable
        get() = currentMochiFeedback()
}

private val DefaultLightColorScheme by lazy(LazyThreadSafetyMode.PUBLICATION) { lightColorScheme() }

internal val LocalMochiColorScheme = compositionLocalOf { DefaultLightColorScheme }
internal val LocalMochiTextStyles = staticCompositionLocalOf { defaultTextStyles() }
internal val LocalMochiShapes = staticCompositionLocalOf { defaultShapes() }
internal val LocalMochiMotionScheme = staticCompositionLocalOf { defaultMotionScheme() }

public val LocalContentColor: ProvidableCompositionLocal<Color> = compositionLocalOf { Color.Black }
public val LocalTextStyle: ProvidableCompositionLocal<TextStyle> = compositionLocalOf { TextStyle.Default }
