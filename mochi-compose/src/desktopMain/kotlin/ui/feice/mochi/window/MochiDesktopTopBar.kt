// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.navigation.LocalMochiWindowHandlesBack
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.mochiScrollEdgeFade
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/**
 * 桌面顶栏导航右侧快捷目的地项（用于在顶栏直接放置全局快捷入口，如「任务」「下载」「设置」等）。
 */
@Immutable
public class MochiDesktopTopBarDestination(
    public val label: String,
    public val icon: ImageVector,
    public val showLabel: Boolean = true,
    public val badgeCount: Int = 0,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MochiDesktopTopBarDestination) return false
        return label == other.label &&
            icon == other.icon &&
            showLabel == other.showLabel &&
            badgeCount == other.badgeCount
    }

    override fun hashCode(): Int {
        var result = label.hashCode()
        result = 31 * result + icon.hashCode()
        result = 31 * result + showLabel.hashCode()
        result = 31 * result + badgeCount
        return result
    }
}

/**
 * [MochiDesktopTopBar] 的默认几何尺寸与内置矢量图标。
 */
public object MochiDesktopTopBarDefaults {
    /** 一体式桌面顶栏标准高度（兼顾紧凑窗口头与快捷胶囊按钮、红绿灯对齐）。 */
    public val Height: Dp = 46.dp

    /** 顶栏内胶囊操作按钮的标准高度。 */
    public val ActionButtonHeight: Dp = 30.dp

    /** 内置圆角返回箭头矢量图标（支持 [MochiMorphIcon] 原位笔画变形）。 */
    public val BackIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "MochiDesktopBack",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(19f, 12f)
                lineTo(5f, 12f)
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(11.5f, 5.5f)
                lineTo(5f, 12f)
                lineTo(11.5f, 18.5f)
            }
        }.build()
    }

    /** 内置回到根页（主页）矢量图标（多级子页深入时可选浮现，支持与返回箭头共用动作簇）。 */
    public val HomeIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "MochiDesktopHome",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.5f, 10.8f)
                lineTo(12f, 3.8f)
                lineTo(20.5f, 10.8f)
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.2f, 9.8f)
                lineTo(6.2f, 19.5f)
                lineTo(17.8f, 19.5f)
                lineTo(17.8f, 9.8f)
            }
        }.build()
    }
}

/**
 * 在 [MochiDesktopWindowScope] 内直接与 [MochiNavigator] 联动的桌面一体式顶栏导航重载：
 * - 顶栏本身保持固定静止（不随正文纵向推入而位移或缩放），仅对标题与层级面包屑执行 [MochiBlurText] 过渡，对返回簇执行 [MochiBlurVisibility] 渐显；
 * - 自动绑定 [MochiNavigator.backStack]、返回上一级、深层一键回根页、面包屑逐级跳转，以及窗口最小化/最大化/关闭、`dragModifier` 与 `hitRegions`。
 */
@Composable
public fun MochiDesktopWindowScope.MochiDesktopTopBar(
    navigator: MochiNavigator,
    routeTitle: (route: String) -> String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    showHomeWhenDeep: Boolean = true,
    homeLabel: String = "回到首页",
    rootNavigationIcon: ImageVector? = null,
    onRootNavigationClick: (() -> Unit)? = null,
    rootNavigationLabel: String = "",
    destinations: ImmutableList<MochiDesktopTopBarDestination> = persistentListOf(),
    selectedDestinationIndex: Int = -1,
    onSelectDestination: ((Int) -> Unit)? = null,
    background: Color = MochiDefaults.groupedBackground(),
    backgroundProgress: () -> Float = { 1f },
    height: Dp = MochiDesktopTopBarDefaults.Height,
    controlsStyle: MochiWindowControlsStyle = MochiWindowControlsStyle.TrafficLights,
    trafficLightOrder: MochiWindowTrafficLightOrder = MochiWindowTrafficLightOrder.RightAligned,
    trafficLightColors: MochiWindowTrafficLightColors = MochiWindowTitleBarDefaults.trafficLightColors(),
    labels: MochiWindowControlLabels = MochiWindowControlLabels(),
    leadingIcon: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val stack = navigator.backStack
    val breadcrumbs = remember(stack, routeTitle) {
        stack.map(routeTitle).toImmutableList()
    }
    MochiDesktopTopBar(
        breadcrumbs = breadcrumbs,
        modifier = modifier,
        subtitle = subtitle,
        canNavigateBack = navigator.canPop,
        onNavigateBack = { navigator.pop() },
        canNavigateHome = showHomeWhenDeep && stack.size >= 3,
        onNavigateHome = { navigator.popTo(0) },
        homeLabel = homeLabel,
        onBreadcrumbClick = { index -> navigator.popTo(index) },
        rootNavigationIcon = rootNavigationIcon,
        onRootNavigationClick = onRootNavigationClick,
        rootNavigationLabel = rootNavigationLabel,
        destinations = destinations,
        selectedDestinationIndex = selectedDestinationIndex,
        onSelectDestination = onSelectDestination,
        background = background,
        backgroundProgress = backgroundProgress,
        height = height,
        controlsStyle = controlsStyle,
        trafficLightOrder = trafficLightOrder,
        trafficLightColors = trafficLightColors,
        labels = labels,
        leadingIcon = leadingIcon,
        actions = actions,
    )
}

/**
 * 在非窗口作用域（如测试画布或自定义嵌入宿主）中直接与 [MochiNavigator] 联动的桌面一体式顶栏导航重载：
 * 顶栏保持原位静止，自动根据 [MochiNavigator.backStack] 驱动 [MochiBlurText] 面包屑、返回按钮与一键回首页动作。
 */
@Composable
public fun MochiDesktopTopBar(
    navigator: MochiNavigator,
    routeTitle: (route: String) -> String,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    dragModifier: Modifier = Modifier,
    subtitle: String? = null,
    maximized: Boolean = false,
    windowActive: Boolean = true,
    showHomeWhenDeep: Boolean = true,
    homeLabel: String = "回到首页",
    rootNavigationIcon: ImageVector? = null,
    onRootNavigationClick: (() -> Unit)? = null,
    rootNavigationLabel: String = "",
    destinations: ImmutableList<MochiDesktopTopBarDestination> = persistentListOf(),
    selectedDestinationIndex: Int = -1,
    onSelectDestination: ((Int) -> Unit)? = null,
    background: Color = MochiDefaults.groupedBackground(),
    backgroundProgress: () -> Float = { 1f },
    height: Dp = MochiDesktopTopBarDefaults.Height,
    controlsStyle: MochiWindowControlsStyle = MochiWindowControlsStyle.TrafficLights,
    trafficLightOrder: MochiWindowTrafficLightOrder = MochiWindowTrafficLightOrder.RightAligned,
    trafficLightColors: MochiWindowTrafficLightColors = MochiWindowTitleBarDefaults.trafficLightColors(),
    labels: MochiWindowControlLabels = MochiWindowControlLabels(),
    hitRegions: MochiWindowHitRegions? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val stack = navigator.backStack
    val breadcrumbs = remember(stack, routeTitle) {
        stack.map(routeTitle).toImmutableList()
    }
    MochiDesktopTopBar(
        breadcrumbs = breadcrumbs,
        onMinimize = onMinimize,
        onToggleMaximize = onToggleMaximize,
        onClose = onClose,
        modifier = modifier,
        dragModifier = dragModifier,
        subtitle = subtitle,
        maximized = maximized,
        windowActive = windowActive,
        canNavigateBack = navigator.canPop,
        onNavigateBack = { navigator.pop() },
        canNavigateHome = showHomeWhenDeep && stack.size >= 3,
        onNavigateHome = { navigator.popTo(0) },
        homeLabel = homeLabel,
        onBreadcrumbClick = { index -> navigator.popTo(index) },
        rootNavigationIcon = rootNavigationIcon,
        onRootNavigationClick = onRootNavigationClick,
        rootNavigationLabel = rootNavigationLabel,
        destinations = destinations,
        selectedDestinationIndex = selectedDestinationIndex,
        onSelectDestination = onSelectDestination,
        background = background,
        backgroundProgress = backgroundProgress,
        height = height,
        controlsStyle = controlsStyle,
        trafficLightOrder = trafficLightOrder,
        trafficLightColors = trafficLightColors,
        labels = labels,
        hitRegions = hitRegions,
        leadingIcon = leadingIcon,
        actions = actions,
    )
}

/**
 * 在 [MochiDesktopWindowScope] 内直接使用的桌面一体式顶栏导航重载：
 * 自动绑定当前窗口的最小化/最大化/关闭、最大化状态、焦点激活态、原生 `HTCAPTION` 命中区、`dragModifier` 与 `backState`。
 */
@Composable
public fun MochiDesktopWindowScope.MochiDesktopTopBar(
    breadcrumbs: ImmutableList<String>,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    canNavigateBack: Boolean = backState.canNavigateBack,
    onNavigateBack: (() -> Unit)? = { backState.navigateBack() },
    canNavigateHome: Boolean = false,
    onNavigateHome: (() -> Unit)? = null,
    homeLabel: String = "回到首页",
    onBreadcrumbClick: ((index: Int) -> Unit)? = null,
    rootNavigationIcon: ImageVector? = null,
    onRootNavigationClick: (() -> Unit)? = null,
    rootNavigationLabel: String = "",
    destinations: ImmutableList<MochiDesktopTopBarDestination> = persistentListOf(),
    selectedDestinationIndex: Int = -1,
    onSelectDestination: ((Int) -> Unit)? = null,
    background: Color = MochiDefaults.groupedBackground(),
    backgroundProgress: () -> Float = { 1f },
    height: Dp = MochiDesktopTopBarDefaults.Height,
    controlsStyle: MochiWindowControlsStyle = MochiWindowControlsStyle.TrafficLights,
    trafficLightOrder: MochiWindowTrafficLightOrder = MochiWindowTrafficLightOrder.RightAligned,
    trafficLightColors: MochiWindowTrafficLightColors = MochiWindowTitleBarDefaults.trafficLightColors(),
    labels: MochiWindowControlLabels = MochiWindowControlLabels(),
    leadingIcon: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    MochiDesktopTopBar(
        breadcrumbs = breadcrumbs,
        onMinimize = ::minimize,
        onToggleMaximize = ::toggleMaximize,
        onClose = ::close,
        modifier = modifier,
        dragModifier = dragModifier,
        subtitle = subtitle,
        maximized = maximized,
        windowActive = windowActive,
        canNavigateBack = canNavigateBack,
        onNavigateBack = onNavigateBack,
        canNavigateHome = canNavigateHome,
        onNavigateHome = onNavigateHome,
        homeLabel = homeLabel,
        onBreadcrumbClick = onBreadcrumbClick,
        rootNavigationIcon = rootNavigationIcon,
        onRootNavigationClick = onRootNavigationClick,
        rootNavigationLabel = rootNavigationLabel,
        destinations = destinations,
        selectedDestinationIndex = selectedDestinationIndex,
        onSelectDestination = onSelectDestination,
        background = background,
        backgroundProgress = backgroundProgress,
        height = height,
        controlsStyle = controlsStyle,
        trafficLightOrder = trafficLightOrder,
        trafficLightColors = trafficLightColors,
        labels = labels,
        hitRegions = hitRegions,
        leadingIcon = leadingIcon,
        actions = actions,
    )
}

/**
 * 单标题简写重载。
 */
@Composable
public fun MochiDesktopTopBar(
    title: String,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    dragModifier: Modifier = Modifier,
    subtitle: String? = null,
    maximized: Boolean = false,
    windowActive: Boolean = true,
    canNavigateBack: Boolean = false,
    onNavigateBack: (() -> Unit)? = null,
    canNavigateHome: Boolean = false,
    onNavigateHome: (() -> Unit)? = null,
    homeLabel: String = "回到首页",
    rootNavigationIcon: ImageVector? = null,
    onRootNavigationClick: (() -> Unit)? = null,
    rootNavigationLabel: String = "",
    destinations: ImmutableList<MochiDesktopTopBarDestination> = persistentListOf(),
    selectedDestinationIndex: Int = -1,
    onSelectDestination: ((Int) -> Unit)? = null,
    background: Color = MochiDefaults.groupedBackground(),
    backgroundProgress: () -> Float = { 1f },
    height: Dp = MochiDesktopTopBarDefaults.Height,
    controlsStyle: MochiWindowControlsStyle = MochiWindowControlsStyle.TrafficLights,
    trafficLightOrder: MochiWindowTrafficLightOrder = MochiWindowTrafficLightOrder.RightAligned,
    trafficLightColors: MochiWindowTrafficLightColors = MochiWindowTitleBarDefaults.trafficLightColors(),
    labels: MochiWindowControlLabels = MochiWindowControlLabels(),
    hitRegions: MochiWindowHitRegions? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    MochiDesktopTopBar(
        breadcrumbs = remember(title) { persistentListOf(title) },
        onMinimize = onMinimize,
        onToggleMaximize = onToggleMaximize,
        onClose = onClose,
        modifier = modifier,
        dragModifier = dragModifier,
        subtitle = subtitle,
        maximized = maximized,
        windowActive = windowActive,
        canNavigateBack = canNavigateBack,
        onNavigateBack = onNavigateBack,
        canNavigateHome = canNavigateHome,
        onNavigateHome = onNavigateHome,
        homeLabel = homeLabel,
        onBreadcrumbClick = null,
        rootNavigationIcon = rootNavigationIcon,
        onRootNavigationClick = onRootNavigationClick,
        rootNavigationLabel = rootNavigationLabel,
        destinations = destinations,
        selectedDestinationIndex = selectedDestinationIndex,
        onSelectDestination = onSelectDestination,
        background = background,
        backgroundProgress = backgroundProgress,
        height = height,
        controlsStyle = controlsStyle,
        trafficLightOrder = trafficLightOrder,
        trafficLightColors = trafficLightColors,
        labels = labels,
        hitRegions = hitRegions,
        leadingIcon = leadingIcon,
        actions = actions,
    )
}

/**
 * 一体式桌面顶栏导航组件：
 * - 将左上角返回簇（支持 [MochiBlurVisibility] 渐显与 [MochiMorphIcon] 原位变形，深层子页可附加一键回首页按钮）、
 *   当前页标题 / 多级可点击层级面包屑（采用 [MochiBlurText] 平滑切换）、中部窗口拖拽区、右侧快捷目的地与操作按钮组、
 *   以及最外侧红绿灯（或 Windows 胶囊窗口控制组）整合为单条通栏；
 * - 顶栏背景与下沿细线采用 [mochiScrollEdgeFade]，横跨左侧常驻侧栏与右侧内容区无缝衔接；
 * - 所有交互按钮均自动挂载悬停提示气泡并登记至 [MochiWindowHitRegions]，保证原生 `HTCAPTION` 拖拽不吞点击。
 */
@Composable
public fun MochiDesktopTopBar(
    breadcrumbs: ImmutableList<String>,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    dragModifier: Modifier = Modifier,
    subtitle: String? = null,
    maximized: Boolean = false,
    windowActive: Boolean = true,
    canNavigateBack: Boolean = false,
    onNavigateBack: (() -> Unit)? = null,
    canNavigateHome: Boolean = false,
    onNavigateHome: (() -> Unit)? = null,
    homeLabel: String = "回到首页",
    onBreadcrumbClick: ((index: Int) -> Unit)? = null,
    rootNavigationIcon: ImageVector? = null,
    onRootNavigationClick: (() -> Unit)? = null,
    rootNavigationLabel: String = "",
    destinations: ImmutableList<MochiDesktopTopBarDestination> = persistentListOf(),
    selectedDestinationIndex: Int = -1,
    onSelectDestination: ((Int) -> Unit)? = null,
    background: Color = MochiDefaults.groupedBackground(),
    backgroundProgress: () -> Float = { 1f },
    height: Dp = MochiDesktopTopBarDefaults.Height,
    controlsStyle: MochiWindowControlsStyle = MochiWindowControlsStyle.TrafficLights,
    trafficLightOrder: MochiWindowTrafficLightOrder = MochiWindowTrafficLightOrder.RightAligned,
    trafficLightColors: MochiWindowTrafficLightColors = MochiWindowTitleBarDefaults.trafficLightColors(),
    labels: MochiWindowControlLabels = MochiWindowControlLabels(),
    hitRegions: MochiWindowHitRegions? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val cs = MochiTheme.colorScheme
    val barHeight = if (controlsStyle == MochiWindowControlsStyle.Windows && height < 48.dp) 48.dp else height
    val showBack = canNavigateBack && onNavigateBack != null
    val showRootAction = !showBack && rootNavigationIcon != null && onRootNavigationClick != null
    val showPrimaryNavButton = showBack || showRootAction
    val showHomeReset = showBack && canNavigateHome && onNavigateHome != null
    val primaryAlpha = if (windowActive) 0.94f else 0.56f
    val secondaryAlpha = if (windowActive) 0.62f else 0.40f

    Box(
        modifier
            .fillMaxWidth()
            .height(barHeight)
            .mochiScrollEdgeFade(background, bottom = false, alpha = backgroundProgress)
            .onGloballyPositioned { coords ->
                if (hitRegions != null && coords.isAttached) {
                    val p = coords.positionInWindow()
                    hitRegions.updateDragBarBounds(Rect(p.x, p.y, p.x + coords.size.width, p.y + coords.size.height))
                }
            },
    ) {
        Row(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 1. 左侧返回 / 根导航簇（MochiBlurVisibility 显隐 + MochiMorphIcon 原位笔画变形 + 悬浮提示）
            Row(
                modifier = Modifier.mochiWindowInteractiveRegion(hitRegions, enabled = showPrimaryNavButton || showHomeReset),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                MochiBlurVisibility(visible = showPrimaryNavButton) {
                    val targetIcon = if (showBack) {
                        MochiDesktopTopBarDefaults.BackIcon
                    } else {
                        rootNavigationIcon ?: MochiDesktopTopBarDefaults.BackIcon
                    }
                    val tipLabel = if (showBack) labels.back else rootNavigationLabel
                    MochiDesktopTopBarIconButton(
                        icon = targetIcon,
                        contentDescription = tipLabel,
                        onClick = {
                            if (showBack) {
                                onNavigateBack.invoke()
                            } else {
                                onRootNavigationClick?.invoke()
                            }
                        },
                        hitRegions = hitRegions,
                    )
                }
                MochiBlurVisibility(visible = showHomeReset) {
                    MochiDesktopTopBarIconButton(
                        icon = MochiDesktopTopBarDefaults.HomeIcon,
                        contentDescription = homeLabel,
                        onClick = { onNavigateHome?.invoke() },
                        hitRegions = hitRegions,
                    )
                }
            }

            if (showPrimaryNavButton || showHomeReset) {
                Spacer(Modifier.width(6.dp))
            }

            // 2. 应用品牌小图标（可选）+ 层级面包屑 / 当前页标题（MochiBlurText 平滑模糊切换）
            if (leadingIcon != null) {
                Box(
                    Modifier
                        .then(dragModifier)
                        .padding(end = 8.dp)
                        .size(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    leadingIcon()
                }
            }

            val ancestors = if (breadcrumbs.size > 1) breadcrumbs.subList(0, breadcrumbs.lastIndex) else emptyList()
            val leafTitle = breadcrumbs.lastOrNull().orEmpty()

            // 2 & 3. 标题/面包屑 + 中部伸展拖拽空白区：整体占 weight(1f)，确保右侧快捷区与窗口红绿灯在窄窗下永不被挤出裁切
            Layout(
                content = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MochiBlurVisibility(visible = ancestors.isNotEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ancestors.forEachIndexed { idx, crumb ->
                                    val clickableAncestor = onBreadcrumbClick != null
                                    if (clickableAncestor) {
                                        BreadcrumbSegmentButton(
                                            text = crumb,
                                            color = cs.onSurfaceVariant.copy(alpha = secondaryAlpha),
                                            hitRegions = hitRegions,
                                            onClick = { onBreadcrumbClick.invoke(idx) },
                                        )
                                    } else {
                                        MochiBlurText(
                                            text = crumb,
                                            modifier = Modifier.then(dragModifier),
                                            style = MochiTheme.textStyles.subhead,
                                            color = cs.onSurfaceVariant.copy(alpha = secondaryAlpha),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        text = " › ",
                                        modifier = Modifier.then(dragModifier),
                                        style = MochiTheme.textStyles.subhead,
                                        color = cs.onSurfaceVariant.copy(alpha = secondaryAlpha * 0.72f),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .then(dragModifier),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            val baseTitleStyle = MochiTheme.textStyles.subhead
                            val titleStyle = remember(baseTitleStyle) { baseTitleStyle.copy(fontWeight = FontWeight.SemiBold) }
                            MochiBlurText(
                                text = leafTitle,
                                style = titleStyle,
                                color = cs.onSurface.copy(alpha = primaryAlpha),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!subtitle.isNullOrBlank()) {
                                MochiBlurText(
                                    text = subtitle,
                                    style = MochiTheme.textStyles.labelSmall,
                                    color = cs.onSurfaceVariant.copy(alpha = secondaryAlpha),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Box(
                        Modifier
                            .fillMaxHeight()
                            .then(dragModifier),
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) { measurables, constraints ->
                val titlePlaceable = measurables[0].measure(constraints.copy(minWidth = 0))
                val remainingWidth = (constraints.maxWidth - titlePlaceable.width).coerceAtLeast(0)
                val spacerPlaceable = measurables[1].measure(
                    Constraints.fixed(remainingWidth, constraints.maxHeight),
                )
                layout(constraints.maxWidth, constraints.maxHeight) {
                    titlePlaceable.placeRelative(0, (constraints.maxHeight - titlePlaceable.height) / 2)
                    spacerPlaceable.placeRelative(titlePlaceable.width, 0)
                }
            }

            // 4. 右侧顶栏快捷目的地胶囊组与自定义操作按钮区
            val hasDestinations = destinations.isNotEmpty()
            if (hasDestinations || actions != null) {
                Row(
                    modifier = Modifier.mochiWindowInteractiveRegion(hitRegions),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (hasDestinations) {
                        destinations.forEachIndexed { index, dest ->
                            DesktopTopBarDestinationPill(
                                destination = dest,
                                selected = index == selectedDestinationIndex,
                                onClick = { onSelectDestination?.invoke(index) },
                                hitRegions = hitRegions,
                            )
                        }
                    }
                    if (actions != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            content = actions,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .width(1.dp)
                        .height(16.dp)
                        .background(cs.outlineVariant.copy(alpha = 0.45f)),
                )
                Spacer(Modifier.width(8.dp))
            }

            // 5. 最外侧窗口控制组（macOS 红绿灯 · 默认关闭在最外侧，或 Windows 胶囊组）
            Box(
                Modifier.onGloballyPositioned { coords ->
                    if (hitRegions != null && coords.isAttached) {
                        val p = coords.positionInWindow()
                        hitRegions.updateRightControlsBounds(Rect(p.x, p.y, p.x + coords.size.width, p.y + coords.size.height))
                    }
                },
            ) {
                MochiWindowControls(
                    onClose = onClose,
                    onMinimize = onMinimize,
                    onToggleMaximize = onToggleMaximize,
                    style = controlsStyle,
                    maximized = maximized,
                    windowActive = windowActive,
                    trafficLightOrder = trafficLightOrder,
                    trafficLightColors = trafficLightColors,
                    labels = labels,
                )
            }
        }
    }
}

/**
 * 桌面顶栏专用图标按钮：内置 [MochiMorphIcon] 原位图标变形、胶囊悬停/按压回弹、可选微章圆点、悬浮提示气泡及原生 `HTCAPTION` 排除登记。
 */
@Composable
public fun MochiDesktopTopBarIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    showBadgeDot: Boolean = false,
    hitRegions: MochiWindowHitRegions? = null,
) {
    val cs = MochiTheme.colorScheme
    val selectedIndicator = MochiDefaults.selectedIndicator()
    val selectedContent = MochiDefaults.selectedContent()
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val targetBg = when {
        selected -> selectedIndicator
        pressed -> cs.onSurface.copy(alpha = 0.14f)
        hovered -> cs.onSurface.copy(alpha = 0.08f)
        else -> Color.Transparent
    }
    val bgColor by animateColorAsState(targetBg, MochiMotionTokens.controlReset(), label = "desktopTopBarIconBg")
    val tintColor by animateColorAsState(
        targetValue = when {
            !enabled -> cs.onSurface.copy(alpha = MochiDefaults.DisabledAlpha)
            selected -> selectedContent
            else -> cs.onSurface.copy(alpha = 0.88f)
        },
        animationSpec = MochiMotionTokens.controlReset(),
        label = "desktopTopBarIconTint",
    )

    MochiWindowControlTooltip(
        text = contentDescription,
        enabled = enabled && contentDescription.isNotBlank(),
        interactionSource = interaction,
    ) { src ->
        Box(
            modifier
                .mochiWindowInteractiveRegion(hitRegions)
                .size(width = 34.dp, height = MochiDesktopTopBarDefaults.ActionButtonHeight)
                .mochiPressDeform()
                .background(bgColor, MochiCapsule)
                .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
                .clickable(
                    interactionSource = src,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                )
                .semantics {
                    role = Role.Button
                    if (contentDescription.isNotBlank()) {
                        this.contentDescription = contentDescription
                    }
                    this.selected = selected
                },
            contentAlignment = Alignment.Center,
        ) {
            MochiMorphIcon(
                icon = icon,
                tint = tintColor,
                size = 17.dp,
            )
            if (showBadgeDot) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 5.dp, end = 6.dp)
                        .size(6.dp)
                        .background(cs.primary, CircleShape),
                )
            }
        }
    }
}

/**
 * 桌面通栏骨架：将 [topBar]（通常为 [MochiDesktopTopBar]）通栏置于顶部，下方横向并排放置常驻侧栏 [navigationRail] 与主内容区 [content]，
 * 保证顶栏材质与底边细线完整横跨侧栏与正文，无任何垂直断口。
 */
@Composable
public fun MochiDesktopTopBarScaffold(
    topBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = MochiDefaults.groupedBackground(),
    navigationRail: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(background),
    ) {
        topBar()
        Row(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (navigationRail != null) {
                navigationRail()
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                CompositionLocalProvider(LocalMochiWindowHandlesBack provides true) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun BreadcrumbSegmentButton(text: String, color: Color, hitRegions: MochiWindowHitRegions?, onClick: () -> Unit) {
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
        label = "breadcrumbHover",
    )
    MochiWindowControlTooltip(text = text, interactionSource = interaction) { src ->
        Box(
            Modifier
                .mochiWindowInteractiveRegion(hitRegions)
                .mochiPressDeform()
                .background(cs.onSurface.copy(alpha = bgAlpha), MochiCapsule)
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(
                    interactionSource = src,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
                .padding(horizontal = 6.dp, vertical = 3.dp),
            contentAlignment = Alignment.Center,
        ) {
            MochiBlurText(
                text = text,
                style = MochiTheme.textStyles.subhead,
                color = if (hovered) cs.onSurface else color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DesktopTopBarDestinationPill(
    destination: MochiDesktopTopBarDestination,
    selected: Boolean,
    onClick: () -> Unit,
    hitRegions: MochiWindowHitRegions?,
) {
    val cs = MochiTheme.colorScheme
    val selectedIndicator = MochiDefaults.selectedIndicator()
    val selectedContent = MochiDefaults.selectedContent()
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val bgColor by animateColorAsState(
        targetValue = when {
            selected -> selectedIndicator
            pressed -> cs.onSurface.copy(alpha = 0.12f)
            hovered -> cs.onSurface.copy(alpha = 0.06f)
            else -> Color.Transparent
        },
        animationSpec = MochiMotionTokens.controlReset(),
        label = "topBarDestBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) selectedContent else cs.onSurfaceVariant,
        animationSpec = MochiMotionTokens.controlReset(),
        label = "topBarDestFg",
    )

    // 同心圆角推导：由内层角标圆角（innerRadius）与实际上下/末端内边距（badgeInset）推导外层胶囊圆角 outer = inner + padding
    val pillHeight = MochiDesktopTopBarDefaults.ActionButtonHeight
    val badgeHeight = 18.dp
    val badgeInset = ((pillHeight - badgeHeight) * 0.5f).coerceAtLeast(0.dp)
    val innerBadgeCorner = badgeHeight * 0.5f
    val outerPillCorner = innerBadgeCorner + badgeInset
    val outerShape = remember(outerPillCorner) { MochiRoundedRectangle(outerPillCorner) }
    val innerBadgeShape = remember(innerBadgeCorner) { MochiRoundedRectangle(innerBadgeCorner) }
    val hasBadge = destination.badgeCount > 0
    val startPad = if (destination.showLabel) 10.dp else 8.dp
    val endPad = if (hasBadge) badgeInset else startPad

    MochiWindowControlTooltip(text = destination.label, interactionSource = interaction) { src ->
        Row(
            Modifier
                .mochiWindowInteractiveRegion(hitRegions)
                .height(pillHeight)
                .mochiPressDeform()
                .background(bgColor, outerShape)
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(
                    interactionSource = src,
                    indication = null,
                    role = Role.Tab,
                    onClick = onClick,
                )
                .padding(start = startPad, end = endPad)
                .semantics {
                    role = Role.Tab
                    contentDescription = destination.label
                    this.selected = selected
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            MochiMorphIcon(
                icon = destination.icon,
                tint = contentColor,
                size = 15.dp,
            )
            if (destination.showLabel) {
                val baseCaption = MochiTheme.textStyles.footnote
                val pillTextStyle = remember(baseCaption, selected) {
                    baseCaption.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
                }
                Text(
                    text = destination.label,
                    style = pillTextStyle,
                    color = contentColor,
                    maxLines = 1,
                )
            }
            if (hasBadge) {
                Box(
                    Modifier
                        .height(badgeHeight)
                        .background(contentColor.copy(alpha = if (selected) 0.14f else 0.12f), innerBadgeShape)
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = destination.badgeCount.toString(),
                        style = MochiTheme.textStyles.labelSmall,
                        color = contentColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
