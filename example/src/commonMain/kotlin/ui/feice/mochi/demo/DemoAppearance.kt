// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.onEach
import ui.feice.mochi.effect.content.MochiThemeRevealState
import ui.feice.mochi.effect.content.rememberMochiThemeRevealState
import ui.feice.mochi.ios.Ios
import ui.feice.mochi.list.MochiListPickerRow
import ui.feice.mochi.m3.M3ControlStyle
import ui.feice.mochi.m3.Material
import ui.feice.mochi.navigation.MochiNavigationPlacement
import ui.feice.mochi.nothing.Nothing
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.DefaultKeyColor
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassDefaults
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiListStyle
import ui.feice.mochi.theme.MochiLook
import ui.feice.mochi.theme.MochiLookColors
import ui.feice.mochi.theme.MochiLooks
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiTextStyles
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.theme.PaletteStyle
import ui.feice.mochi.theme.ThemeController
import ui.feice.mochi.theme.isDark
import ui.feice.mochi.theme.mochiGlassMaterials

/** 整套外观。选中后把下面各项一次设好，之后仍可单独修改。 */
internal enum class DemoLook(val label: String, val colors: DemoColors) {
    Mochi("Mochi", DemoColors.Theme),
    Material("Material", DemoColors.Theme),
    Ios("iOS", DemoColors.Ios),
    Nothing("Nothing", DemoColors.Nothing),
    ;

    /** 库里现成的这一套。示例的顶栏统一用实色渐隐，只有 iOS 保留毛玻璃。 */
    val look: MochiLook
        get() = when (this) {
            Mochi -> MochiLooks.Mochi.customize { topBar = MochiTopBarStyle.SolidFade }
            Material -> MochiLooks.Material
            Ios -> MochiLooks.Ios
            Nothing -> MochiLooks.Nothing.customize { topBar = MochiTopBarStyle.SolidFade }
        }
}

/** 配色来源：壁纸或主题色，或者固定的 iOS、Nothing 配色。 */
internal enum class DemoColors { Theme, Ios, Nothing }

/** 跟随系统、浅色或深色。 */
internal enum class DemoShade { System, Light, Dark }

internal fun DemoShade.isDark(systemDark: Boolean): Boolean = when (this) {
    DemoShade.Light -> false
    DemoShade.Dark -> true
    DemoShade.System -> systemDark
}

internal val ColorSchemeMode.shade: DemoShade
    get() = when (this) {
        ColorSchemeMode.Light, ColorSchemeMode.MonetLight -> DemoShade.Light
        ColorSchemeMode.Dark, ColorSchemeMode.MonetDark -> DemoShade.Dark
        else -> DemoShade.System
    }

internal val ColorSchemeMode.usesWallpaper: Boolean
    get() = this == ColorSchemeMode.MonetSystem || this == ColorSchemeMode.MonetLight || this == ColorSchemeMode.MonetDark

internal fun colorSchemeMode(shade: DemoShade, wallpaper: Boolean): ColorSchemeMode = when (shade) {
    DemoShade.Light -> if (wallpaper) ColorSchemeMode.MonetLight else ColorSchemeMode.Light
    DemoShade.Dark -> if (wallpaper) ColorSchemeMode.MonetDark else ColorSchemeMode.Dark
    DemoShade.System -> if (wallpaper) ColorSchemeMode.MonetSystem else ColorSchemeMode.System
}

internal val SmallestWidthRange = 320..1920

internal enum class DemoLayout {
    Phone,
    Tablet,
    ;

    val title: String
        get() = when (this) {
            Phone -> tr("手机", "Phone", "Teléfono")
            Tablet -> tr("平板", "Tablet", "Tableta")
        }
}

private val topBarOptions
    get() = listOf(
        tr("毛玻璃") to MochiTopBarStyle.Frosted,
        tr("渐变模糊") to MochiTopBarStyle.GradientBlur,
        tr("实色渐隐") to MochiTopBarStyle.SolidFade,
        tr("半透明渐隐") to MochiTopBarStyle.TranslucentFade,
    )

private val topBarLabels get() = topBarOptions.map { it.first }.toImmutableList()

@Composable
internal fun TopBarStyleRow(style: MochiTopBarStyle, onSelect: (MochiTopBarStyle) -> Unit) {
    MochiListPickerRow(
        tr("顶栏样式"),
        topBarLabels,
        topBarOptions.indexOfFirst { it.second == style },
        { onSelect(topBarOptions[it].second) },
    )
}

@Stable
internal class DemoAppearance(private val prefs: DemoSettings) {
    // null 表示跟随实际窗口，首次启动和旧版升级均自动识别。
    var layoutOverride by mutableStateOf(DemoLayout.entries.firstOrNull { it.name == prefs.getString("layoutOverride", null) })
        private set

    var widthOverride by mutableStateOf(prefs.getInt("smallestWidthDp", 0).takeIf { it in SmallestWidthRange })
        private set

    fun selectWidth(width: Int?) {
        if (width == widthOverride || (width != null && width !in SmallestWidthRange)) return
        layoutChanged = true
        widthOverride = width
        prefs.edit().putInt("smallestWidthDp", width ?: 0).apply()
    }

    /** null 表示按窗口宽度自动选 */
    var navigationPlacement by mutableStateOf(
        MochiNavigationPlacement.entries.firstOrNull { it.name == prefs.getString("navigationPlacement", null) },
    )
        private set

    fun selectNavigation(placement: MochiNavigationPlacement?) {
        navigationPlacement = placement
        prefs.edit().putString("navigationPlacement", placement?.name.orEmpty()).apply()
    }

    var layoutChanged = false
        private set

    /** 窗口跨过手机与平板的分界时，换上来的那套导航从这里接着显示 */
    var lastRoute: String? = null

    fun selectLayout(layout: DemoLayout?) {
        if (layoutOverride == layout) return
        layoutChanged = true
        layoutOverride = layout
        prefs.edit().putString("layoutOverride", layout?.name.orEmpty()).apply()
    }

    private val legacyStyle = prefs.getString("style", null)

    /** 最近选的整套外观。单独改过某些项以后仍记着它，用来恢复原样。 */
    var preset by mutableStateOf(
        enumValue(
            prefs.getString("look", null),
            when {
                legacyStyle == "Ios" -> DemoLook.Ios
                legacyStyle == "Nothing" || prefs.getBoolean("nothingPalette", false) -> DemoLook.Nothing
                else -> DemoLook.Mochi
            },
        ),
    )
        private set

    var colors by mutableStateOf(enumValue(prefs.getString("colors", null), preset.colors))
    var frosted by mutableStateOf(prefs.getBoolean("frostedGlass", false))

    // 没有设置过时由配色决定（iOS 默认纯黑，其余默认深灰）；拨动开关后以选择为准
    private var pureBlackOverride by mutableStateOf<Boolean?>(
        if (prefs.contains("pureBlackDark")) prefs.getBoolean("pureBlackDark", false) else null,
    )
    val pureBlackDark: Boolean
        get() = pureBlackOverride ?: (colors == DemoColors.Ios)

    fun setPureBlackDark(enabled: Boolean) {
        pureBlackOverride = enabled
        controller.pureBlackDark = enabled
    }

    // 旧版本其他键里的玻璃开关（或用的是 iOS 外观）沿用为打开
    private val wasIos = legacyStyle == "Ios"
    var glass by mutableStateOf(prefs.getBoolean("glass", prefs.getBoolean("mochiGlass", prefs.getBoolean("liquidGlass", wasIos))))

    /** 栏和控件的玻璃；选择列表、警告框用库默认的厚实玻璃（见 mochiGlassMaterials） */
    val glassMaterial: MochiGlass get() = if (frosted) FrostedBarGlass else MochiGlassDefaults.Regular

    /** 列表每行单独成块，与配色互不影响 */
    var segmentedLists by mutableStateOf(prefs.getBoolean("segmentedLists", false))

    /** 开关和滑块使用 Material 3 样式 */
    var materialControls by mutableStateOf(prefs.getBoolean("materialControls", false))
    var predictiveBack by mutableStateOf(prefs.getBoolean("predictiveBack", true))

    var topBarStyle by mutableStateOf(
        enumValue(
            prefs.getString("topBarStyle", null),
            if (prefs.getBoolean("topBarBlur", false)) MochiTopBarStyle.Frosted else MochiTopBarStyle.SolidFade,
        ),
    )

    var serif by mutableStateOf(prefs.getBoolean("mochiSerif", false))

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

    private val initialMode = enumValue(prefs.getString("mochiMode", null), ColorSchemeMode.MonetSystem).let {
        // 旧版本的 iOS 外观单独保存明暗
        val shade = if (wasIos) enumValue(prefs.getString("nothingMode", null), it.shade) else it.shade
        colorSchemeMode(shade, wallpaper = supportsWallpaperColors && it.usesWallpaper)
    }

    val controller = ThemeController(
        initialMode,
        Color(prefs.getInt("mochiSeed", DefaultKeyColor.toArgb())),
        enumValue(prefs.getString("mochiPalette", null), PaletteStyle.TonalSpot),
        Double.fromBits(prefs.getLong("mochiContrastBits", 0L)),
        pureBlackDark = pureBlackDark,
    ).apply { tonalSurfaces = prefs.getBoolean("tonalSurfaces", false) }

    /** 换成一整套外观。明暗、主题色和字体保持不变。 */
    fun select(choice: DemoLook) {
        val look = choice.look
        preset = choice
        colors = choice.colors
        controller.tonalSurfaces = look.colors.tonalSurfaces
        segmentedLists = look.lists == MochiListStyle.Separate
        materialControls = look.controls != null
        glass = look.glass != null
        frosted = false
        look.topBar?.let { topBarStyle = it }
        pureBlackOverride = null
        controller.pureBlackDark = false
    }

    /** 选了整套以后又单独改过。 */
    val customized: Boolean
        get() {
            val look = preset.look
            return colors != preset.colors ||
                (colors == DemoColors.Theme && controller.tonalSurfaces != look.colors.tonalSurfaces) ||
                segmentedLists != (look.lists == MochiListStyle.Separate) ||
                materialControls != (look.controls != null) ||
                glass != (look.glass != null) ||
                (glass && frosted) ||
                topBarStyle != look.topBar ||
                pureBlackOverride != null
        }

    private fun lookColors(source: DemoColors, tonalSurfaces: Boolean): MochiLookColors = when (source) {
        DemoColors.Ios -> MochiLookColors.Ios

        DemoColors.Nothing -> MochiLookColors.Nothing

        DemoColors.Theme -> with(controller) {
            if (colorSchemeMode.usesWallpaper) {
                MochiLookColors.wallpaper(keyColor, paletteStyle, contrastLevel, tonalSurfaces)
            } else {
                MochiLookColors.seed(keyColor, paletteStyle, contrastLevel, tonalSurfaces)
            }
        }
    }

    /** 当前各项合起来的外观。 */
    fun look(text: MochiTextStyles): MochiLook = MochiLooks.Mochi.customize {
        val settings = this@DemoAppearance
        colors = lookColors(settings.colors, controller.tonalSurfaces)
        pureBlackDark = pureBlackOverride
        textStyles = text
        lists = if (segmentedLists) MochiListStyle.Separate else MochiListStyle.Grouped
        controls = if (materialControls) M3ControlStyle else null
        glass = if (settings.glass) glassMaterial else null
        topBar = topBarStyle
    }

    /** 预览用的整套外观，沿用当前的主题色和字体。 */
    fun preview(choice: DemoLook, text: MochiTextStyles): MochiLook = choice.look.customize {
        colors = lookColors(choice.colors, choice.look.colors.tonalSurfaces)
        textStyles = text
    }

    fun snapshot(): List<Any> = listOf(
        preset,
        colors,
        pureBlackOverride ?: "auto",
        frosted,
        glass,
        predictiveBack,
        topBarStyle,
        serif,
        onboarded,
        hideNotice,
        controller.colorSchemeMode,
        controller.keyColor,
        controller.paletteStyle,
        controller.contrastLevel,
        controller.tonalSurfaces,
        segmentedLists,
        materialControls,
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
        val editor = prefs.edit()
            .putString("look", preset.name)
            .putString("colors", colors.name)
            .putBoolean("predictiveBack", predictiveBack)
            .putBoolean("glass", glass)
            .putBoolean("frostedGlass", frosted)
            .putString("topBarStyle", topBarStyle.name)
            .putBoolean("onboarded", onboarded)
            .putBoolean("hideNotice", hideNotice)
            .putBoolean("mochiSerif", serif)
            .putString("mochiMode", controller.colorSchemeMode.name)
            .putInt("mochiSeed", controller.keyColor.toArgb())
            .putString("mochiPalette", controller.paletteStyle.name)
            .putLong("mochiContrastBits", controller.contrastLevel.toBits())
            .putBoolean("tonalSurfaces", controller.tonalSurfaces)
            .putBoolean("segmentedLists", segmentedLists)
            .putBoolean("materialControls", materialControls)
        val explicitPureBlack = pureBlackOverride
        if (explicitPureBlack != null) {
            editor.putBoolean("pureBlackDark", explicitPureBlack)
        } else {
            editor.remove("pureBlackDark")
        }
        editor.apply()
    }
}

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
    "hapticProfile",
    "hapticIntensity",
    "hapticLiquidTension",
    "hapticContinuousTexture",
    "hapticBackend",
    "soundEnabled",
    "soundVolume",
    "subpixelText",
)

private inline fun <reified T : Enum<T>> enumValue(value: String?, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == value } ?: fallback

internal val LocalDemoAppearance = staticCompositionLocalOf<DemoAppearance?> { null }

@OptIn(FlowPreview::class)
@Composable
internal fun rememberDemoAppearance(): DemoAppearance {
    val prefs = rememberDemoSettings("appearance")
    val appearance = remember(prefs) { DemoAppearance(prefs) }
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
internal fun DemoTheme(appearance: DemoAppearance, transition: MochiThemeRevealState? = null, content: @Composable () -> Unit) {
    val dark = appearance.controller.colorSchemeMode.isDark(isSystemInDarkTheme())
    val serif = appearance.serif
    val textStyles = remember(serif) { demoTextStyles(serif) }
    val look = appearance.look(textStyles)
    val glass = appearance.glassMaterial
    val phone = (appearance.layoutOverride ?: detectedLayout(appearance.widthOverride ?: systemSmallestWidth())) == DemoLayout.Phone
    val materials = remember(appearance.glass, appearance.topBarStyle, glass, phone) { demoMaterials(appearance, phone) }
    CompositionLocalProvider(LocalDemoAppearance provides appearance) {
        MochiTheme(
            look = look,
            isDark = dark,
            materials = materials,
            transition = transition ?: rememberMochiThemeRevealState(),
            content = content,
        )
    }
}

/** 演示当前的材质 */
internal fun demoMaterials(appearance: DemoAppearance, phone: Boolean): MochiMaterials {
    val edge = MochiScrollEdge.of(appearance.topBarStyle)
    if (!appearance.glass) return MochiMaterials(scrollEdge = edge)
    val glass = appearance.glassMaterial
    if (phone) return mochiGlassMaterials(glass, scrollEdge = edge)
    // 平板布局的栏在顶部，上方没有可供采样的内容，模拟视口的上方还是黑边，因此栏和按钮沿用应用明暗。
    val controls = glass.copy(adaptive = false)
    return mochiGlassMaterials(glass, scrollEdge = edge).copy(bar = controls, control = controls)
}
