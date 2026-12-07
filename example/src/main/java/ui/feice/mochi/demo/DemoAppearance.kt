// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import android.content.SharedPreferences
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.onEach
import ui.feice.mochi.effect.content.MochiThemeRevealState
import ui.feice.mochi.haptic.MochiHapticBackend
import ui.feice.mochi.haptic.MochiHapticSpec
import ui.feice.mochi.ios.iosColorScheme
import ui.feice.mochi.ios.iosControlPalette
import ui.feice.mochi.list.MochiListPickerRow
import ui.feice.mochi.navigation.LocalMochiFloatingTopBarControls
import ui.feice.mochi.nothing.nothingColorScheme
import ui.feice.mochi.nothing.nothingControlPalette
import ui.feice.mochi.sound.MochiSoundSpec
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.DefaultKeyColor
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.LocalMochiLiquidThumbs
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.MochiControlPalette
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassDefaults
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.theme.PaletteStyle
import ui.feice.mochi.theme.ThemeController
import ui.feice.mochi.theme.animateMochiColorScheme
import ui.feice.mochi.theme.defaultTextStyles
import ui.feice.mochi.theme.isDark
import ui.feice.mochi.theme.mochiGlassMaterials
import ui.feice.mochi.theme.withSerifDisplay
import ui.feice.mochi.utils.MochiHapticProfile

internal enum class DemoStyle { Mochi, Nothing, Ios }

private const val RemovedStudioStyle = "Studio"
private val topBarOptions get() = listOf(
    tr("毛玻璃") to MochiTopBarStyle.Frosted,
    tr("渐变模糊") to MochiTopBarStyle.GradientBlur,
    tr("实色渐隐") to MochiTopBarStyle.SolidFade,
    tr("半透明渐隐") to MochiTopBarStyle.TranslucentFade,
)

private val topBarLabels get() = topBarOptions.map { it.first }.toImmutableList()

@Composable
internal fun TopBarStyleRow(style: MochiTopBarStyle, enabled: Boolean = true, onSelect: (MochiTopBarStyle) -> Unit) {
    MochiListPickerRow(
        tr("顶栏样式"),
        topBarLabels,
        topBarOptions.indexOfFirst {
            it.second == style
        },
        { onSelect(topBarOptions[it].second) },
        enabled = enabled,
    )
}

internal enum class NothingMode { System, Light, Dark }

/** iOS 外观的「模式」此刻是不是深色 */
internal fun NothingMode.isDark(systemDark: Boolean): Boolean = when (this) {
    NothingMode.Light -> false
    NothingMode.Dark -> true
    NothingMode.System -> systemDark
}

@Stable
internal class DemoAppearance(private val prefs: SharedPreferences) {
    private val savedStyle = prefs.getString("style", null)
    private val savedMochiMode = enumValue(prefs.getString("mochiMode", null), ColorSchemeMode.MonetSystem)

    private val migrateNothingPalette = savedStyle == DemoStyle.Mochi.name && prefs.getBoolean("nothingPalette", false)

    // 已移除的 Studio 外观回到 Mochi
    var style by mutableStateOf(
        when {
            migrateNothingPalette -> DemoStyle.Nothing
            savedStyle == RemovedStudioStyle -> DemoStyle.Mochi
            else -> enumValue(savedStyle, DemoStyle.Nothing)
        },
    )
    var nothingMode by mutableStateOf(
        if (migrateNothingPalette) {
            when (savedMochiMode) {
                ColorSchemeMode.Light, ColorSchemeMode.MonetLight -> NothingMode.Light
                ColorSchemeMode.Dark, ColorSchemeMode.MonetDark -> NothingMode.Dark
                ColorSchemeMode.System, ColorSchemeMode.MonetSystem -> NothingMode.System
            }
        } else {
            enumValue(prefs.getString("nothingMode", null), NothingMode.System)
        },
    )

    // 旧版本其他键里的玻璃开关（或用的是 iOS 外观）沿用为打开
    private val wasIos = savedStyle == DemoStyle.Ios.name
    private var standardGlass by mutableStateOf(
        prefs.getBoolean("glass", prefs.getBoolean("mochiGlass", prefs.getBoolean("liquidGlass", wasIos))),
    )
    private var standardFrosted by mutableStateOf(prefs.getBoolean("frostedGlass", false))
    private var iosGlass by mutableStateOf(prefs.getBoolean("iosGlass", if (wasIos) standardGlass else true))
    private var iosFrosted by mutableStateOf(prefs.getBoolean("iosFrostedGlass", wasIos && standardFrosted))

    var glass: Boolean
        get() = if (style == DemoStyle.Ios) iosGlass else standardGlass
        set(value) {
            if (style == DemoStyle.Ios) iosGlass = value else standardGlass = value
        }

    var frosted: Boolean
        get() = if (style == DemoStyle.Ios) iosFrosted else standardFrosted
        set(value) {
            if (style == DemoStyle.Ios) iosFrosted = value else standardFrosted = value
        }

    /** 栏和控件的玻璃；选择列表、警告框用库默认的厚实玻璃（见 mochiGlassMaterials） */
    val glassMaterial: MochiGlass get() = if (frosted) FrostedBarGlass else MochiGlassDefaults.Regular
    var predictiveBack by mutableStateOf(prefs.getBoolean("predictiveBack", true))
    var floatingControlsOnly by mutableStateOf(prefs.getBoolean("floatingControlsOnly", false))

    var blurEffects by mutableStateOf(
        prefs.getBoolean("scrollEdgeEnabled", prefs.contains("topBarStyle") || prefs.getBoolean("topBarBlur", true)),
    )
    var topBarStyle by mutableStateOf(enumValue(prefs.getString("topBarStyle", null), MochiTopBarStyle.Frosted))

    var serif by mutableStateOf(prefs.getBoolean("mochiSerif", false))

    var hapticProfile by mutableStateOf(
        enumValue(prefs.getString("hapticProfile", null), MochiHapticProfile.IosLike).let {
            if (it == MochiHapticProfile.Inherit) MochiHapticProfile.IosLike else it
        },
    )
    var hapticIntensity by mutableFloatStateOf(prefs.getFloat("hapticIntensity", 1.0f).coerceIn(0.2f, 1.5f))
    var hapticLiquidTension by mutableStateOf(prefs.getBoolean("hapticLiquidTension", true))
    var hapticContinuousTexture by mutableStateOf(prefs.getBoolean("hapticContinuousTexture", false))
    var hapticBackend by mutableStateOf(enumValue(prefs.getString("hapticBackend", null), MochiHapticBackend.Auto))
    var soundEnabled by mutableStateOf(prefs.getBoolean("soundEnabled", true))
    var soundVolume by mutableFloatStateOf(prefs.getFloat("soundVolume", 1.0f).coerceIn(0f, 1f))

    // 走完或跳过引导才记下；没走完下次启动还会弹出
    var onboarded by mutableStateOf(prefs.getBoolean("onboarded", false))

    /** 引导现在是否盖在 App 上面（不持久化） */
    var onboarding by mutableStateOf(!onboarded)

    var hideNotice by mutableStateOf(prefs.getBoolean("hideNotice", false))

    /** 整套换装（主题、明暗）的揭开转场，MainActivity 在最外层接上 */
    var reveal: MochiThemeRevealState? = null

    fun finishOnboarding() {
        onboarded = true
        onboarding = false
    }
    val controller = ThemeController(
        savedMochiMode,
        Color(prefs.getInt("mochiSeed", DefaultKeyColor.toArgb())),
        enumValue(prefs.getString("mochiPalette", null), PaletteStyle.TonalSpot),
        Double.fromBits(prefs.getLong("mochiContrastBits", 0L)),
    )

    /** 当前主题在指定明暗下的配色，供预览使用 */
    @Composable
    fun colorScheme(dark: Boolean, preview: DemoStyle = style): MochiColorScheme = when (preview) {
        DemoStyle.Ios -> iosColorScheme(dark)
        DemoStyle.Nothing -> nothingColorScheme(dark)
        DemoStyle.Mochi -> controller.colorScheme(dark)
    }

    /** 当前主题的控件配色；Mochi 用组件默认 */
    fun controlPalette(dark: Boolean, preview: DemoStyle = style): MochiControlPalette? = when (preview) {
        DemoStyle.Ios -> if (dark) IosDarkControlPalette else IosLightControlPalette
        DemoStyle.Nothing -> if (dark) NothingDarkControlPalette else NothingLightControlPalette
        DemoStyle.Mochi -> null
    }

    fun hapticSpec(): MochiHapticSpec = MochiHapticSpec(
        profile = hapticProfile,
        intensityScale = hapticIntensity,
        sharpnessBias = if (style == DemoStyle.Nothing) 0.18f else 0f,
        liquidTension = hapticLiquidTension,
        continuousTexture = hapticContinuousTexture,
        backendPolicy = hapticBackend,
    )

    fun soundSpec(): MochiSoundSpec = MochiSoundSpec(
        enabled = soundEnabled,
        volumeScale = soundVolume,
    )

    fun snapshot(): List<Any> = listOf(
        style,
        nothingMode,
        standardGlass,
        standardFrosted,
        iosGlass,
        iosFrosted,
        predictiveBack,
        floatingControlsOnly,
        blurEffects,
        topBarStyle,
        serif,
        hapticProfile,
        hapticIntensity,
        hapticLiquidTension,
        hapticContinuousTexture,
        hapticBackend,
        soundEnabled,
        soundVolume,
        onboarded,
        hideNotice,
        controller.colorSchemeMode,
        controller.keyColor,
        controller.paletteStyle,
        controller.contrastLevel,
    )

    private var dirty = false

    init {
        if (LegacyPrefKeys.any { prefs.contains(it) }) {
            val editor = prefs.edit()
            for (k in LegacyPrefKeys) editor.remove(k)
            editor.apply()
        }
    }

    fun markDirty() {
        dirty = true
    }

    fun persist() {
        if (!dirty) return
        dirty = false
        prefs.edit().putString("style", style.name).putString("nothingMode", nothingMode.name)
            .putBoolean("predictiveBack", predictiveBack).putBoolean("floatingControlsOnly", floatingControlsOnly)
            .putBoolean("glass", standardGlass).putBoolean("frostedGlass", standardFrosted)
            .putBoolean("iosGlass", iosGlass).putBoolean("iosFrostedGlass", iosFrosted)
            .remove("nothingPalette").putBoolean("scrollEdgeEnabled", blurEffects)
            .putString("topBarStyle", topBarStyle.name).putBoolean("onboarded", onboarded).putBoolean("hideNotice", hideNotice)
            .putBoolean("mochiSerif", serif)
            .putString("hapticProfile", hapticProfile.name)
            .putFloat("hapticIntensity", hapticIntensity)
            .putBoolean("hapticLiquidTension", hapticLiquidTension)
            .putBoolean("hapticContinuousTexture", hapticContinuousTexture)
            .putString("hapticBackend", hapticBackend.name)
            .putBoolean("soundEnabled", soundEnabled)
            .putFloat("soundVolume", soundVolume)
            .putString("mochiMode", controller.colorSchemeMode.name).putInt("mochiSeed", controller.keyColor.toArgb())
            .putString("mochiPalette", controller.paletteStyle.name).putLong("mochiContrastBits", controller.contrastLevel.toBits()).apply()
    }
}

private val IosLightControlPalette by lazy { iosControlPalette(isDark = false) }
private val IosDarkControlPalette by lazy { iosControlPalette(isDark = true) }
private val NothingLightControlPalette by lazy { nothingControlPalette(isDark = false) }
private val NothingDarkControlPalette by lazy { nothingControlPalette(isDark = true) }

private val FrostedBarGlass = MochiGlass(style = MochiGlassStyle.Frosted)

private val LegacyPrefKeys = arrayOf(
    "liquidStyle",
    "liquidTint",
    "liquidAdaptive",
    "mochiGlassPresets",
    "glassBlurOnly",
    "glassTint",
    "glass27Tint",
    "glassStyle",
    "glass27LightBrightness",
    "glass27DarkBrightness",
    "hdrMode",
    "hdrStrength",
)

private inline fun <reified T : Enum<T>> enumValue(value: String?, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == value } ?: fallback

internal val LocalDemoAppearance = staticCompositionLocalOf<DemoAppearance?> { null }

@OptIn(FlowPreview::class)
@Composable
internal fun rememberDemoAppearance(): DemoAppearance {
    val context = LocalContext.current
    val appearance = remember(context) { DemoAppearance(context.getSharedPreferences("appearance", 0)) }
    LaunchedEffect(appearance) {
        snapshotFlow { appearance.snapshot() }
            .drop(1)
            .onEach { appearance.markDirty() }
            .debounce(200)
            .collect { appearance.persist() }
    }
    DisposableEffect(appearance) {
        onDispose { appearance.persist() }
    }
    return appearance
}

@Composable
internal fun DemoTheme(appearance: DemoAppearance, content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val dark = if (appearance.style == DemoStyle.Mochi) {
        appearance.controller.colorSchemeMode.isDark(systemDark)
    } else {
        appearance.nothingMode.isDark(systemDark)
    }
    // 揭开转场进行中一步到位：洞里露出来的必须已经是最终颜色
    val revealing = appearance.reveal?.isRevealing == true
    val colors = animateMochiColorScheme(appearance.colorScheme(dark), animate = !revealing)
    val serif = appearance.serif
    val textStyles = remember(serif) {
        defaultTextStyles().let { if (serif) it.withSerifDisplay() else it }
    }
    val controlPalette = remember(appearance.style, dark) { appearance.controlPalette(dark) }
    val hapticSpec = remember(
        appearance.style,
        appearance.hapticProfile,
        appearance.hapticIntensity,
        appearance.hapticLiquidTension,
        appearance.hapticContinuousTexture,
        appearance.hapticBackend,
    ) {
        appearance.hapticSpec()
    }
    val soundSpec = remember(
        appearance.soundEnabled,
        appearance.soundVolume,
    ) {
        appearance.soundSpec()
    }
    CompositionLocalProvider(
        LocalDemoAppearance provides appearance,
        LocalMochiFloatingTopBarControls provides appearance.floatingControlsOnly,
        LocalMochiLiquidThumbs provides (appearance.style == DemoStyle.Ios),
        LocalMochiControlPalette provides controlPalette,
    ) {
        // 内容只在一处调用，切换外观时保留导航和滚动状态
        val glass = appearance.glassMaterial
        val materials = remember(appearance.glass, appearance.blurEffects, appearance.topBarStyle, glass) { demoMaterials(appearance) }
        MochiTheme(
            colors = colors,
            textStyles = textStyles,
            materials = materials,
            hapticSpec = hapticSpec,
            soundSpec = soundSpec,
            content = content,
        )
    }
}

/** 演示当前的材质 */
internal fun demoMaterials(appearance: DemoAppearance): MochiMaterials {
    val edge = if (appearance.blurEffects) MochiScrollEdge.of(appearance.topBarStyle) else null
    if (!appearance.glass) return MochiMaterials(scrollEdge = edge)
    return mochiGlassMaterials(appearance.glassMaterial, scrollEdge = edge)
}
