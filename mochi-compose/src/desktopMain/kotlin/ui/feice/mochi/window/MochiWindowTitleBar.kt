// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // 桌面窗口脚手架向同模块的 InWindowOverlay 传递窗口背景与模态顶层红绿灯通道

package ui.feice.mochi.window

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.platform.PlatformWindowInsetsProviderNode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.sqrt
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.glass.GlassSource
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.WindowBackdropDemand
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.mochiWindowBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.navigation.LocalMochiWindowHandlesBack
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.LocalDesktopTitleBarInsetPx

/**
 * 桌面窗口右上角系统控制按钮的视觉样式。
 */
public enum class MochiWindowControlsStyle {
    /** macOS 式三色圆点红绿灯（默认）：整组悬停时在三个圆点内同时显示符号。 */
    TrafficLights,

    /** Windows 式胶囊栏按钮（− □ ×）。 */
    Windows,
}

/**
 * 红绿灯三颗圆点的左右排列顺序。
 */
public enum class MochiWindowTrafficLightOrder {
    /** 右上角贴边顺序（默认）：左至右为 绿（+ 最大化/还原）· 黄（− 最小化）· 红（× 关闭），关闭键位于最外侧贴窗口右边。 */
    RightAligned,

    /** macOS 左上角原序：左至右为 红（× 关闭）· 黄（− 最小化）· 绿（+ 最大化/还原）。 */
    MacOs,
}

/**
 * macOS 式红绿灯三色配置。
 */
@Immutable
public class MochiWindowTrafficLightColors(
    public val close: Color,
    public val minimize: Color,
    public val maximize: Color,
    public val inactive: Color,
    public val symbol: Color,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MochiWindowTrafficLightColors) return false
        return close == other.close &&
            minimize == other.minimize &&
            maximize == other.maximize &&
            inactive == other.inactive &&
            symbol == other.symbol
    }

    override fun hashCode(): Int {
        var result = close.hashCode()
        result = 31 * result + minimize.hashCode()
        result = 31 * result + maximize.hashCode()
        result = 31 * result + inactive.hashCode()
        result = 31 * result + symbol.hashCode()
        return result
    }
}

/**
 * 窗口控制按钮的无障碍与悬停提示文案。
 */
@Immutable
public class MochiWindowControlLabels(
    public val back: String = "返回",
    public val close: String = "关闭",
    public val minimize: String = "最小化",
    public val maximize: String = "最大化",
    public val restore: String = "还原",
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MochiWindowControlLabels) return false
        return back == other.back &&
            close == other.close &&
            minimize == other.minimize &&
            maximize == other.maximize &&
            restore == other.restore
    }

    override fun hashCode(): Int {
        var result = back.hashCode()
        result = 31 * result + close.hashCode()
        result = 31 * result + minimize.hashCode()
        result = 31 * result + maximize.hashCode()
        result = 31 * result + restore.hashCode()
        return result
    }
}

/**
 * [MochiWindowTitleBar] 的默认尺寸与配色。
 */
public object MochiWindowTitleBarDefaults {
    /** 紧凑一体式桌面标题栏高度。 */
    public val Height: Dp = 38.dp

    /** macOS 标准红绿灯圆点直径。 */
    public val TrafficLightSize: Dp = 12.dp

    /** macOS 标准红绿灯圆点视觉间距（中心距 20dp）。 */
    public val TrafficLightSpacing: Dp = 8.dp

    /** 标准 macOS 红黄绿配色（用于 iOS 与 Nothing 主题）。 */
    @Composable
    public fun standardTrafficLightColors(): MochiWindowTrafficLightColors {
        val cs = MochiTheme.colorScheme
        val inactive = cs.outlineVariant.copy(alpha = if (cs.isDark) 0.42f else 0.62f)
        return remember(cs.isDark, inactive) {
            MochiWindowTrafficLightColors(
                close = Color(0xFFFF5F57),
                minimize = Color(0xFFFEBC2E),
                maximize = Color(0xFF28C840),
                inactive = inactive,
                symbol = Color(0xFF2B1816).copy(alpha = 0.78f),
            )
        }
    }

    /** 从当前 Mochi 莫奈主题色板派生的红绿灯三色，兼顾主题协调度与关闭/最小化/最大化的语义辨识度。 */
    @Composable
    public fun monetTrafficLightColors(): MochiWindowTrafficLightColors {
        val cs = MochiTheme.colorScheme
        return remember(cs.primary, cs.tertiary, cs.error, cs.outlineVariant, cs.isDark) {
            val baseRed = if (cs.isDark) Color(0xFFF46E66) else Color(0xFFEC5B53)
            val baseAmber = if (cs.isDark) Color(0xFFF5BE47) else Color(0xFFE7A92A)
            val baseGreen = if (cs.isDark) Color(0xFF42C772) else Color(0xFF2FB461)

            val close = lerp(lerp(baseRed, cs.error, 0.42f), cs.primary, 0.12f)
            val rawMinimize = lerp(baseAmber, cs.tertiary, 0.32f)
            val minimize = if (rgbDistance(rawMinimize, close) < 0.22f) lerp(baseAmber, cs.tertiary, 0.16f) else rawMinimize
            val rawMaximize = lerp(baseGreen, cs.primary, 0.38f)
            val maximize = if (rgbDistance(rawMaximize, close) < 0.24f || rgbDistance(rawMaximize, minimize) < 0.20f) {
                lerp(baseGreen, cs.primary, 0.18f)
            } else {
                rawMaximize
            }
            val inactive = cs.outlineVariant.copy(alpha = if (cs.isDark) 0.42f else 0.62f)
            MochiWindowTrafficLightColors(
                close = close,
                minimize = minimize,
                maximize = maximize,
                inactive = inactive,
                symbol = Color(0xFF1E1E22).copy(alpha = 0.78f),
            )
        }
    }

    /**
     * 按当前激活的主题自动选择配色：iOS 与 Nothing（提供 `LocalMochiControlPalette`）使用标准红黄绿，
     * Mochi 主题使用莫奈派生三色。
     */
    @Composable
    public fun trafficLightColors(): MochiWindowTrafficLightColors = if (LocalMochiControlPalette.current != null) {
        standardTrafficLightColors()
    } else {
        monetTrafficLightColors()
    }
}

private fun rgbDistance(a: Color, b: Color): Float {
    val dr = a.red - b.red
    val dg = a.green - b.green
    val db = a.blue - b.blue
    return sqrt(dr * dr + dg * dg + db * db)
}

internal val LocalDesktopWindowGlassSource = staticCompositionLocalOf<GlassSource?> { null }
internal val LocalDesktopModalWindowControls = staticCompositionLocalOf<(@Composable () -> Unit)?> { null }

/**
 * 记录标题栏中可作为原生窗口拖拽区（`HTCAPTION`）与排除按钮区的窗口坐标（单位 px），供原生命中测试读取。
 */
public class MochiWindowHitRegions {
    private val extraInteractiveRegions = ConcurrentHashMap<Any, Rect>()

    @Volatile
    public var dragBarBoundsPx: Rect = Rect.Zero
        internal set

    @Volatile
    public var leftInteractiveBoundsPx: Rect = Rect.Zero
        internal set

    @Volatile
    public var rightInteractiveBoundsPx: Rect = Rect.Zero
        internal set

    public fun updateDragBarBounds(boundsPx: Rect) {
        dragBarBoundsPx = boundsPx
    }

    public fun updateRightControlsBounds(boundsPx: Rect) {
        rightInteractiveBoundsPx = boundsPx
    }

    public fun setInteractiveRegion(key: Any, boundsPx: Rect) {
        if (boundsPx.isEmpty) {
            extraInteractiveRegions.remove(key)
        } else {
            extraInteractiveRegions[key] = boundsPx
        }
    }

    public fun removeInteractiveRegion(key: Any) {
        extraInteractiveRegions.remove(key)
    }

    public fun isInteractiveArea(xPx: Float, yPx: Float): Boolean {
        val left = leftInteractiveBoundsPx
        if (!left.isEmpty && xPx >= left.left && xPx <= left.right && yPx >= left.top && yPx <= left.bottom) return true
        val right = rightInteractiveBoundsPx
        if (!right.isEmpty && xPx >= right.left && xPx <= right.right && yPx >= right.top && yPx <= right.bottom) return true
        for (rect in extraInteractiveRegions.values) {
            if (!rect.isEmpty && xPx >= rect.left && xPx <= rect.right && yPx >= rect.top && yPx <= rect.bottom) return true
        }
        return false
    }

    public fun isCaptionArea(xPx: Float, yPx: Float): Boolean {
        val bar = dragBarBoundsPx
        if (bar.isEmpty || xPx < bar.left || xPx > bar.right || yPx < bar.top || yPx > bar.bottom) return false
        return !isInteractiveArea(xPx, yPx)
    }
}

/**
 * 将顶栏内的交互控件区域登记到 [hitRegions]，在 Windows 原生无边框模式下自动排除 `HTCAPTION` 拖拽与边缘缩放误触。
 */
@Composable
public fun Modifier.mochiWindowInteractiveRegion(hitRegions: MochiWindowHitRegions?, enabled: Boolean = true): Modifier {
    if (hitRegions == null) return this
    val token = remember { Any() }
    DisposableEffect(hitRegions, token, enabled) {
        if (!enabled) {
            hitRegions.removeInteractiveRegion(token)
        }
        onDispose {
            hitRegions.removeInteractiveRegion(token)
        }
    }
    if (!enabled) return this
    return onGloballyPositioned { coords ->
        if (coords.isAttached && coords.size.width > 0 && coords.size.height > 0) {
            val p = coords.positionInWindow()
            hitRegions.setInteractiveRegion(token, Rect(p.x, p.y, p.x + coords.size.width, p.y + coords.size.height))
        } else {
            hitRegions.removeInteractiveRegion(token)
        }
    }
}

/**
 * 保留兼容的自定义动作区重载。将窗口拖动和双击手势挂在 [dragModifier] 上，避开右侧的窗口按钮。
 */
@Composable
public fun MochiWindowTitleBar(
    title: String,
    modifier: Modifier = Modifier,
    dragModifier: Modifier = Modifier,
    icon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit,
) {
    val background = MochiDefaults.groupedBackground()
    val backdrop = rememberMochiBackdrop(background)
    Box(modifier.height(56.dp)) {
        Box(Modifier.matchParentSize().mochiBackdropSource(backdrop).background(background))
        Row(Modifier.fillMaxSize().padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).fillMaxHeight().then(dragModifier).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) { icon() }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MochiTheme.textStyles.titleSmall,
                    color = MochiTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            CompositionLocalProvider(LocalMochiBackdrop provides backdrop) {
                MochiBarGroup(content = actions)
            }
        }
    }
}

/**
 * 一体式桌面窗口标题栏：左上角支持自适应返回按钮（带 Mochi 模糊显隐过渡与悬停提示），
 * 右上角默认使用 macOS 式红绿灯（支持切换 [MochiWindowControlsStyle.Windows] 样式）。
 */
@Composable
public fun MochiWindowTitleBar(
    title: String,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    dragModifier: Modifier = Modifier,
    maximized: Boolean = false,
    windowActive: Boolean = true,
    controlsStyle: MochiWindowControlsStyle = MochiWindowControlsStyle.TrafficLights,
    trafficLightOrder: MochiWindowTrafficLightOrder = MochiWindowTrafficLightOrder.RightAligned,
    trafficLightColors: MochiWindowTrafficLightColors = MochiWindowTitleBarDefaults.trafficLightColors(),
    canNavigateBack: Boolean = false,
    onNavigateBack: (() -> Unit)? = null,
    labels: MochiWindowControlLabels = MochiWindowControlLabels(),
    hitRegions: MochiWindowHitRegions? = null,
    icon: @Composable () -> Unit = {},
) {
    val background = MochiDefaults.groupedBackground()
    val barHeight = if (controlsStyle == MochiWindowControlsStyle.TrafficLights) MochiWindowTitleBarDefaults.Height else 48.dp
    Box(
        modifier
            .fillMaxWidth()
            .height(barHeight)
            .then(if (LocalTitleBarOverContent.current) Modifier else Modifier.background(background))
            .onGloballyPositioned { coords ->
                if (hitRegions != null && coords.isAttached) {
                    val p = coords.positionInWindow()
                    hitRegions.dragBarBoundsPx = Rect(p.x, p.y, p.x + coords.size.width, p.y + coords.size.height)
                }
            },
    ) {
        Row(
            Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 左上角自适应返回键：置于拖拽手势区之外，避免轻点返回时误触发拖动
            Box(
                Modifier.onGloballyPositioned { coords ->
                    if (hitRegions != null && coords.isAttached) {
                        val p = coords.positionInWindow()
                        hitRegions.leftInteractiveBoundsPx = if (coords.size.width > 0 && canNavigateBack && onNavigateBack != null) {
                            Rect(p.x, p.y, p.x + coords.size.width, p.y + coords.size.height)
                        } else {
                            Rect.Zero
                        }
                    }
                },
            ) {
                MochiBlurVisibility(visible = canNavigateBack && onNavigateBack != null) {
                    WindowBackButton(
                        label = labels.back,
                        onClick = { onNavigateBack?.invoke() },
                    )
                }
            }

            // 中部拖拽与双击区：应用图标 + 窗口标题 + 空白伸展区
            Row(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(dragModifier)
                    .padding(start = if (canNavigateBack && onNavigateBack != null) 4.dp else 4.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) { icon() }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MochiTheme.textStyles.subhead,
                    color = MochiTheme.colorScheme.onSurface.copy(alpha = if (windowActive) 0.90f else 0.52f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // 右上角窗口控制组（macOS 红绿灯 或 Windows 胶囊组）
            Box(
                Modifier.onGloballyPositioned { coords ->
                    if (hitRegions != null && coords.isAttached) {
                        val p = coords.positionInWindow()
                        hitRegions.rightInteractiveBoundsPx = Rect(p.x, p.y, p.x + coords.size.width, p.y + coords.size.height)
                    }
                },
            ) {
                when (controlsStyle) {
                    MochiWindowControlsStyle.TrafficLights -> MochiTrafficLightControls(
                        onClose = onClose,
                        onMinimize = onMinimize,
                        onToggleMaximize = onToggleMaximize,
                        maximized = maximized,
                        windowActive = windowActive,
                        order = trafficLightOrder,
                        colors = trafficLightColors,
                        labels = labels,
                    )

                    MochiWindowControlsStyle.Windows -> WindowsCapsuleControls(
                        onMinimize = onMinimize,
                        onToggleMaximize = onToggleMaximize,
                        onClose = onClose,
                        maximized = maximized,
                        labels = labels,
                        background = background,
                    )
                }
            }
        }
    }
}

/**
 * 一体式桌面窗口脚手架：将 [MochiWindowTitleBar] 与正文置于同一渲染场景，使背景材质浑然一体；
 * 弹出模态遮罩时标题栏与正文由同一遮罩层同步压暗，同时保持右上角窗口控制按钮在模态期间可悬停与点击。
 *
 * @param contentBehindTitleBar 正文铺到标题栏后面，标题栏不再自带底色；标题栏高度按状态栏边距下发，
 *   已处理 `WindowInsets.statusBars` 的顶栏（Mochi 的标题与标签骨架都处理了）会把模糊一直铺到窗口顶边。
 */
@Composable
public fun MochiWindowScaffold(
    title: String,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    dragModifier: Modifier = Modifier,
    window: ComposeWindow? = null,
    maximized: Boolean = false,
    windowActive: Boolean = true,
    controlsStyle: MochiWindowControlsStyle = MochiWindowControlsStyle.TrafficLights,
    trafficLightOrder: MochiWindowTrafficLightOrder = MochiWindowTrafficLightOrder.RightAligned,
    trafficLightColors: MochiWindowTrafficLightColors = MochiWindowTitleBarDefaults.trafficLightColors(),
    backState: MochiWindowBackState? = rememberMochiWindowBackState(window = window),
    labels: MochiWindowControlLabels = MochiWindowControlLabels(),
    hitRegions: MochiWindowHitRegions? = null,
    icon: @Composable () -> Unit = {},
    contentBehindTitleBar: Boolean = false,
    content: @Composable () -> Unit,
) {
    MochiWindowScaffoldLayout(
        onMinimize = onMinimize,
        onToggleMaximize = onToggleMaximize,
        onClose = onClose,
        modifier = modifier,
        window = window,
        maximized = maximized,
        windowActive = windowActive,
        controlsStyle = controlsStyle,
        trafficLightOrder = trafficLightOrder,
        trafficLightColors = trafficLightColors,
        backState = backState,
        labels = labels,
        hitRegions = hitRegions,
        topBar = {
            MochiWindowTitleBar(
                title = title,
                onMinimize = onMinimize,
                onToggleMaximize = onToggleMaximize,
                onClose = onClose,
                maximized = maximized,
                windowActive = windowActive,
                controlsStyle = controlsStyle,
                trafficLightOrder = trafficLightOrder,
                trafficLightColors = trafficLightColors,
                canNavigateBack = backState?.canNavigateBack == true,
                onNavigateBack = if (backState != null) {
                    { backState.navigateBack() }
                } else {
                    null
                },
                labels = labels,
                hitRegions = hitRegions,
                dragModifier = dragModifier,
                icon = icon,
            )
        },
        contentBehindTitleBar = contentBehindTitleBar,
        content = content,
    )
}

@Composable
internal fun MochiWindowScaffoldLayout(
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    topBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    window: ComposeWindow? = null,
    maximized: Boolean = false,
    windowActive: Boolean = true,
    controlsStyle: MochiWindowControlsStyle = MochiWindowControlsStyle.TrafficLights,
    trafficLightOrder: MochiWindowTrafficLightOrder = MochiWindowTrafficLightOrder.RightAligned,
    trafficLightColors: MochiWindowTrafficLightColors = MochiWindowTitleBarDefaults.trafficLightColors(),
    backState: MochiWindowBackState? = rememberMochiWindowBackState(window = window),
    labels: MochiWindowControlLabels = MochiWindowControlLabels(),
    hitRegions: MochiWindowHitRegions? = null,
    contentBehindTitleBar: Boolean = false,
    content: @Composable () -> Unit,
) {
    val background = MochiDefaults.groupedBackground()
    val windowBackdrop = if (MochiGraphics.shaders) rememberMochiBackdrop(background) else null
    val demand = remember(windowBackdrop) { WindowBackdropDemand() }
    val glassSource = remember(windowBackdrop, demand) {
        windowBackdrop?.let { GlassSource(it.layer, it.face, demand) }
    }

    val modalControls: @Composable () -> Unit = {
        val density = LocalDensity.current
        val recordedBar = hitRegions?.dragBarBoundsPx ?: Rect.Zero
        val fallbackHeight = if (controlsStyle == MochiWindowControlsStyle.TrafficLights) MochiWindowTitleBarDefaults.Height else 48.dp
        val barHeight = if (!recordedBar.isEmpty) with(density) { recordedBar.height.toDp() } else fallbackHeight
        val endPad = if (hitRegions != null && !hitRegions.rightInteractiveBoundsPx.isEmpty && !recordedBar.isEmpty) {
            with(density) { (recordedBar.right - hitRegions.rightInteractiveBoundsPx.right).coerceAtLeast(0f).toDp() }
        } else {
            12.dp
        }
        // 模态遮罩已统一压暗底层标题栏；此处叠加透明命中层，悬停时浮现完整亮度与 × − + 符号并响应点击与提示气泡
        Box(
            Modifier
                .fillMaxSize()
                .padding(end = endPad),
            contentAlignment = Alignment.TopEnd,
        ) {
            Box(Modifier.height(barHeight), contentAlignment = Alignment.CenterEnd) {
                when (controlsStyle) {
                    MochiWindowControlsStyle.TrafficLights -> MochiTrafficLightControls(
                        onClose = onClose,
                        onMinimize = onMinimize,
                        onToggleMaximize = onToggleMaximize,
                        maximized = maximized,
                        windowActive = windowActive,
                        order = trafficLightOrder,
                        colors = trafficLightColors,
                        labels = labels,
                        modalOverlayPass = true,
                    )

                    MochiWindowControlsStyle.Windows -> WindowsCapsuleControls(
                        onMinimize = onMinimize,
                        onToggleMaximize = onToggleMaximize,
                        onClose = onClose,
                        maximized = maximized,
                        labels = labels,
                        background = background,
                    )
                }
            }
        }
    }

    val density = LocalDensity.current
    val defaultTopBarHeight = if (controlsStyle == MochiWindowControlsStyle.TrafficLights) MochiWindowTitleBarDefaults.Height else 48.dp
    val fallbackTopBarPx = with(density) { defaultTopBarHeight.roundToPx() }
    var measuredTopBarPx by remember { mutableIntStateOf(0) }
    val effectiveTopBarInsetPx = if (measuredTopBarPx > 0) measuredTopBarPx else fallbackTopBarPx

    CompositionLocalProvider(
        LocalDesktopWindowGlassSource provides glassSource,
        LocalDesktopModalWindowControls provides modalControls,
        LocalDesktopTitleBarInsetPx provides effectiveTopBarInsetPx,
        LocalMochiWindowHandlesBack provides (backState != null),
    ) {
        MochiDesktopIconTooltipHost(
            window = window,
            modifier = modifier
                .fillMaxSize()
                .background(background)
                .then(
                    if (backState != null) {
                        Modifier
                            .mochiMouseBackButton(backState::navigateBack)
                            .mochiKeyboardBackShortcut(backState::navigateBack)
                    } else {
                        Modifier
                    },
                ),
        ) {
            val surface = Modifier
                .fillMaxSize()
                .mochiWindowBackdropSource(windowBackdrop, capture = windowBackdrop != null && demand.hasReaders)
            val measuredTopBar = Modifier.fillMaxWidth().onSizeChanged { measuredTopBarPx = it.height }
            Layout(
                modifier = surface,
                content = {
                    Box(propagateMinConstraints = true) {
                        ProvideTitleBarInset(if (contentBehindTitleBar) effectiveTopBarInsetPx else 0, content)
                    }
                    CompositionLocalProvider(LocalTitleBarOverContent provides contentBehindTitleBar) {
                        Box(measuredTopBar) { topBar() }
                    }
                },
            ) { measurables, constraints ->
                val bar = measurables[1].measure(constraints.copy(minHeight = 0))
                val top = if (contentBehindTitleBar) 0 else bar.height
                val height = (constraints.maxHeight - top).coerceAtLeast(0)
                val body = measurables[0].measure(Constraints.fixed(constraints.maxWidth, height))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    body.place(0, top)
                    bar.place(0, 0)
                }
            }
        }
    }
}

/** 标题栏正叠在正文上：不铺自己的底色。 */
private val LocalTitleBarOverContent = compositionLocalOf { false }

/**
 * 把标题栏高度当作状态栏边距交给正文。`WindowInsets.statusBars` 读组合局部变量，
 * `Modifier.statusBarsPadding()` 读布局树上最近的边距节点，两条路都要接上，否则顶栏背景让开了、标题没让开。
 */
@OptIn(InternalComposeUiApi::class)
@Composable
private fun ProvideTitleBarInset(topPx: Int, content: @Composable () -> Unit) {
    val base = LocalPlatformWindowInsets.current
    val insets = remember(base, topPx) { TitleBarWindowInsets(base, topPx) }
    CompositionLocalProvider(LocalPlatformWindowInsets provides insets) {
        Box(Modifier.fillMaxSize().then(TitleBarInsetElement(topPx)), propagateMinConstraints = true) { content() }
    }
}

@OptIn(InternalComposeUiApi::class)
private class TitleBarWindowInsets(private val base: PlatformWindowInsets, private val topPx: Int) : PlatformWindowInsets by base {
    override val statusBars = withTop(base.statusBars, topPx)
    override val systemBars = withTop(base.systemBars, topPx)

    override fun excluding(safeInsets: Boolean, ime: Boolean): PlatformWindowInsets {
        val rest = base.excluding(safeInsets, ime)
        return if (safeInsets) rest else TitleBarWindowInsets(rest, topPx)
    }
}

private data class TitleBarInsetElement(private val topPx: Int) : ModifierNodeElement<TitleBarInsetNode>() {
    override fun create(): TitleBarInsetNode = TitleBarInsetNode(topPx)

    override fun update(node: TitleBarInsetNode) = node.update(topPx)

    override fun InspectorInfo.inspectableProperties() {
        name = "titleBarInset"
        properties["topPx"] = topPx
    }
}

@OptIn(InternalComposeUiApi::class)
private class TitleBarInsetNode(private var topPx: Int) : PlatformWindowInsetsProviderNode() {
    override fun calculatePlatformInsets(ancestorWindowInsets: PlatformWindowInsets): PlatformWindowInsets =
        TitleBarWindowInsets(ancestorWindowInsets, topPx)

    fun update(topPx: Int) {
        if (this.topPx == topPx) return
        this.topPx = topPx
        windowInsetsInvalidated()
    }
}

@OptIn(InternalComposeUiApi::class)
private fun withTop(base: PlatformInsets, topPx: Int): PlatformInsets = PlatformInsets(
    getLeft = { base.left },
    getTop = { maxOf(base.top, topPx) },
    getRight = { base.right },
    getBottom = { base.bottom },
)

/**
 * 独立可复用的桌面窗口红绿灯控制组（支持莫奈派生三色或标准红黄绿、贴右外侧关闭或 macOS 左序、整组悬停显符与气泡提示）。
 */
@Composable
public fun MochiWindowTrafficLights(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    modifier: Modifier = Modifier,
    maximized: Boolean = false,
    windowActive: Boolean = true,
    order: MochiWindowTrafficLightOrder = MochiWindowTrafficLightOrder.RightAligned,
    colors: MochiWindowTrafficLightColors = MochiWindowTitleBarDefaults.trafficLightColors(),
    labels: MochiWindowControlLabels = MochiWindowControlLabels(),
) {
    MochiTrafficLightControls(
        onClose = onClose,
        onMinimize = onMinimize,
        onToggleMaximize = onToggleMaximize,
        maximized = maximized,
        windowActive = windowActive,
        order = order,
        colors = colors,
        labels = labels,
        modifier = modifier,
    )
}

/**
 * 按 [style] 渲染桌面窗口控制按钮组（macOS 红绿灯或 Windows 胶囊按钮组）。
 */
@Composable
public fun MochiWindowControls(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    modifier: Modifier = Modifier,
    style: MochiWindowControlsStyle = MochiWindowControlsStyle.TrafficLights,
    maximized: Boolean = false,
    windowActive: Boolean = true,
    trafficLightOrder: MochiWindowTrafficLightOrder = MochiWindowTrafficLightOrder.RightAligned,
    trafficLightColors: MochiWindowTrafficLightColors = MochiWindowTitleBarDefaults.trafficLightColors(),
    labels: MochiWindowControlLabels = MochiWindowControlLabels(),
) {
    val background = MochiDefaults.groupedBackground()
    Box(modifier) {
        when (style) {
            MochiWindowControlsStyle.TrafficLights -> MochiTrafficLightControls(
                onClose = onClose,
                onMinimize = onMinimize,
                onToggleMaximize = onToggleMaximize,
                maximized = maximized,
                windowActive = windowActive,
                order = trafficLightOrder,
                colors = trafficLightColors,
                labels = labels,
            )

            MochiWindowControlsStyle.Windows -> WindowsCapsuleControls(
                onMinimize = onMinimize,
                onToggleMaximize = onToggleMaximize,
                onClose = onClose,
                maximized = maximized,
                labels = labels,
                background = background,
            )
        }
    }
}

@Composable
private fun WindowBackButton(label: String, onClick: () -> Unit) {
    val cs = MochiTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val bgAlpha by animateFloatAsState(
        targetValue = when {
            pressed -> 0.14f
            hovered -> 0.08f
            else -> 0f
        },
        animationSpec = MochiMotionTokens.Control,
        label = "windowBackHover",
    )
    MochiWindowControlTooltip(text = label, interactionSource = interaction) { src ->
        Box(
            Modifier
                .padding(end = 4.dp)
                .size(width = 30.dp, height = 26.dp)
                .mochiPressDeform()
                .background(cs.onSurface.copy(alpha = bgAlpha), MochiCapsule)
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(
                    interactionSource = src,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
                .semantics {
                    role = Role.Button
                    contentDescription = label
                },
            contentAlignment = Alignment.Center,
        ) {
            val ink = cs.onSurface.copy(alpha = 0.86f)
            Canvas(Modifier.size(14.dp)) {
                val stroke = 1.65.dp.toPx()
                val midY = size.height * 0.5f
                val leftX = size.width * 0.24f
                val rightX = size.width * 0.78f
                val wing = size.height * 0.30f
                drawLine(ink, Offset(rightX, midY), Offset(leftX, midY), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(ink, Offset(leftX + wing, midY - wing), Offset(leftX, midY), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(ink, Offset(leftX + wing, midY + wing), Offset(leftX, midY), strokeWidth = stroke, cap = StrokeCap.Round)
            }
        }
    }
}

private enum class TrafficLightGlyph { Close, Minimize, Maximize }

@Composable
internal fun MochiTrafficLightControls(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    maximized: Boolean,
    windowActive: Boolean,
    order: MochiWindowTrafficLightOrder,
    colors: MochiWindowTrafficLightColors,
    labels: MochiWindowControlLabels,
    modifier: Modifier = Modifier,
    modalOverlayPass: Boolean = false,
) {
    val groupInteraction = remember { MutableInteractionSource() }
    val groupHovered by groupInteraction.collectIsHoveredAsState()
    val symbolAlpha by animateFloatAsState(
        targetValue = if (groupHovered) 1f else 0f,
        animationSpec = MochiMotionTokens.Control,
        label = "trafficLightSymbols",
    )
    // 模态顶层命中层在未悬停时保持完全透明，让底层标题栏里的红绿灯与整条标题栏由同一遮罩自然压暗；
    // 鼠标移入红绿灯组时点亮完整色点与符号。
    val passAlpha by animateFloatAsState(
        targetValue = if (!modalOverlayPass || groupHovered) 1f else 0f,
        animationSpec = MochiMotionTokens.Control,
        label = "trafficLightModalPass",
    )

    @Composable
    fun CloseDot() {
        TrafficLightDot(
            activeColor = colors.close,
            inactiveColor = colors.inactive,
            symbolColor = colors.symbol,
            windowActive = windowActive || groupHovered,
            symbolAlpha = symbolAlpha,
            glyph = TrafficLightGlyph.Close,
            label = labels.close,
            onClick = onClose,
        )
    }

    @Composable
    fun MinimizeDot() {
        TrafficLightDot(
            activeColor = colors.minimize,
            inactiveColor = colors.inactive,
            symbolColor = colors.symbol,
            windowActive = windowActive || groupHovered,
            symbolAlpha = symbolAlpha,
            glyph = TrafficLightGlyph.Minimize,
            label = labels.minimize,
            onClick = onMinimize,
        )
    }

    @Composable
    fun MaximizeDot() {
        TrafficLightDot(
            activeColor = colors.maximize,
            inactiveColor = colors.inactive,
            symbolColor = colors.symbol,
            windowActive = windowActive || groupHovered,
            symbolAlpha = symbolAlpha,
            glyph = TrafficLightGlyph.Maximize,
            label = if (maximized) labels.restore else labels.maximize,
            onClick = onToggleMaximize,
        )
    }

    Row(
        modifier
            .hoverable(groupInteraction)
            .alpha(passAlpha),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        when (order) {
            MochiWindowTrafficLightOrder.RightAligned -> {
                MaximizeDot()
                MinimizeDot()
                CloseDot()
            }

            MochiWindowTrafficLightOrder.MacOs -> {
                CloseDot()
                MinimizeDot()
                MaximizeDot()
            }
        }
    }
}

@Composable
private fun TrafficLightDot(
    activeColor: Color,
    inactiveColor: Color,
    symbolColor: Color,
    windowActive: Boolean,
    symbolAlpha: Float,
    glyph: TrafficLightGlyph,
    label: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val baseFill = if (windowActive) activeColor else inactiveColor
    val fill = if (pressed) lerp(baseFill, Color.Black, 0.18f) else baseFill
    val effectiveSymbol = if (activeColor.luminance() < 0.28f) Color.White.copy(alpha = 0.88f) else symbolColor

    MochiWindowControlTooltip(text = label, interactionSource = interaction) { src ->
        // 20dp × 28dp 热区，内嵌 12dp 圆点（相邻两圆点视觉间距恰为 8dp，符合 macOS 12pt + 8pt 比例）
        Box(
            Modifier
                .size(
                    width = MochiWindowTitleBarDefaults.TrafficLightSize + MochiWindowTitleBarDefaults.TrafficLightSpacing,
                    height = 28.dp,
                )
                .mochiPressDeform()
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(
                    interactionSource = src,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
                .semantics {
                    role = Role.Button
                    contentDescription = label
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(MochiWindowTitleBarDefaults.TrafficLightSize)
                    .background(fill, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (symbolAlpha > 0.01f) {
                    Canvas(Modifier.fillMaxSize()) {
                        val ink = effectiveSymbol.copy(alpha = effectiveSymbol.alpha * symbolAlpha)
                        val stroke = 1.25.dp.toPx()
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        when (glyph) {
                            TrafficLightGlyph.Close -> {
                                val arm = size.width * 0.21f
                                drawLine(
                                    ink,
                                    Offset(cx - arm, cy - arm),
                                    Offset(cx + arm, cy + arm),
                                    strokeWidth = stroke,
                                    cap = StrokeCap.Round,
                                )
                                drawLine(
                                    ink,
                                    Offset(cx + arm, cy - arm),
                                    Offset(cx - arm, cy + arm),
                                    strokeWidth = stroke,
                                    cap = StrokeCap.Round,
                                )
                            }

                            TrafficLightGlyph.Minimize -> {
                                val arm = size.width * 0.24f
                                drawLine(ink, Offset(cx - arm, cy), Offset(cx + arm, cy), strokeWidth = stroke, cap = StrokeCap.Round)
                            }

                            TrafficLightGlyph.Maximize -> {
                                val arm = size.width * 0.23f
                                drawLine(ink, Offset(cx - arm, cy), Offset(cx + arm, cy), strokeWidth = stroke, cap = StrokeCap.Round)
                                drawLine(ink, Offset(cx, cy - arm), Offset(cx, cy + arm), strokeWidth = stroke, cap = StrokeCap.Round)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WindowsCapsuleControls(
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    maximized: Boolean,
    labels: MochiWindowControlLabels,
    background: Color,
) {
    val backdrop = rememberMochiBackdrop(background)
    val ink = MochiTheme.colorScheme.onSurface
    CompositionLocalProvider(LocalMochiBackdrop provides backdrop) {
        MochiBarGroup {
            WindowsBarItem(label = labels.minimize, onClick = onMinimize) {
                Canvas(Modifier.size(14.dp)) {
                    val y = size.height * 0.5f
                    drawLine(
                        ink,
                        Offset(size.width * 0.18f, y),
                        Offset(size.width * 0.82f, y),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
            val maxLabel = if (maximized) labels.restore else labels.maximize
            WindowsBarItem(label = maxLabel, onClick = onToggleMaximize, contentKey = if (maximized) "restore" else "maximize") {
                MochiBlurCrossfade(maximized) { isMax ->
                    Canvas(Modifier.size(14.dp)) {
                        val s = Stroke(width = 1.35.dp.toPx(), join = StrokeJoin.Round)
                        if (isMax) {
                            val box = size.width * 0.52f
                            drawRect(
                                ink,
                                topLeft = Offset(size.width * 0.30f, size.height * 0.18f),
                                size = androidx.compose.ui.geometry.Size(box, box),
                                style = s,
                            )
                            drawRect(
                                ink,
                                topLeft = Offset(size.width * 0.18f, size.height * 0.30f),
                                size = androidx.compose.ui.geometry.Size(box, box),
                                style = s,
                            )
                        } else {
                            val pad = size.width * 0.20f
                            drawRect(
                                ink,
                                topLeft = Offset(pad, pad),
                                size = androidx.compose.ui.geometry.Size(size.width - pad * 2f, size.height - pad * 2f),
                                style = s,
                            )
                        }
                    }
                }
            }
            WindowsBarItem(label = labels.close, onClick = onClose) {
                Canvas(Modifier.size(14.dp)) {
                    val pad = size.width * 0.22f
                    val w = 1.4.dp.toPx()
                    drawLine(ink, Offset(pad, pad), Offset(size.width - pad, size.height - pad), strokeWidth = w, cap = StrokeCap.Round)
                    drawLine(ink, Offset(size.width - pad, pad), Offset(pad, size.height - pad), strokeWidth = w, cap = StrokeCap.Round)
                }
            }
        }
    }
}

@Composable
private fun RowScope.WindowsBarItem(label: String, onClick: () -> Unit, contentKey: Any? = label, icon: @Composable () -> Unit) {
    MochiBarGroupItem(
        onClick = onClick,
        modifier = Modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .semantics { contentDescription = label },
        width = 40.dp,
        contentKey = contentKey,
    ) {
        icon()
    }
}
