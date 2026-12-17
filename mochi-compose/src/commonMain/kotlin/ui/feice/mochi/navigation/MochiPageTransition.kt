// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.ui.unit.dp
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiSprings

/**
 * [MochiNavHost] 与 [MochiNavigator.push] 支持的页面切换动画预设。
 *
 * 所有预设统一基于 [MochiSprings] / [MochiMotionTokens] 弹簧令牌驱动，支持推入、返回、中途任意时刻反向打断连续衔接，
 * 以及系统预测性返回、应用内手势返回、桌面端鼠标侧键与 `Alt+←` 返回：
 * - 桌面端默认采用 [DesktopVertical]（纵向共享轴不重叠交替：旧页向下微移先行淡出、新页自上方下落淡入，全屏保持直角贴窗口、底层窗口不缩放，顶栏保持静止并支持标题模糊过渡与共享顶栏控件原位变形）；
 * - Android 端默认采用 [IosPush]（保持既有横向视差侧推与共享顶栏原位变形）。
 */
public enum class MochiPageTransition {
    /**
     * 桌面纵向共享轴转场（桌面端平台默认）：
     * 旧页正文先行向下微移 `24.dp` 并淡出净空，随后新页正文自上方 `-24.dp` 下落并淡入，任意帧两页内容零重叠；
     * 返回方向沿垂直轴对称反向（顶页向上微移淡出，底页自下方微升淡入）。顶栏保持原位静止（标题模糊过渡、共享顶栏按钮原位变形），全屏直角、不缩放底层。
     */
    DesktopVertical,

    /**
     * iOS 标准横向侧推（Android 端平台默认）：
     * 新页自尾端向首端全幅推入，底层页以 `30%` 视差反向退让并压暗，支持共享顶栏控件原位变形。
     */
    IosPush,

    /**
     * iOS 底部模态面板升起（Page Sheet Modal）：
     * 新页作为顶部连续圆角模态卡自底部升起并保留顶部堆叠留白，底层页向后景深退缩至 `0.94×` 并压暗；返回时向下滑落退出。
     */
    IosModal,

    /**
     * iOS 全屏覆盖升起（Full-Screen Cover）：
     * 新页作为不透明全屏页面自底边垂直升起盖满窗口，底层页原位保持 `1.0×` 静止并渐暗；返回时整页垂直下滑退出。
     */
    IosCover,

    /**
     * iOS 18 缩放展开（Navigation Transition `.zoom`）：
     * 配合 [mochiNavSource] 与 `push(route, MochiPageTransition.IosZoom, from = key)` 时执行完整源卡片到整页的 G2 连续变形；
     * 未指定来源卡片时按纵深缩放交替：旧页向近处放大至 `1.06×` 先行淡出，新页随后自 `0.90×` 放大淡入，避免双页内容重叠。
     */
    IosZoom,

    /**
     * Material 3 共享轴 X（Shared Axis X）：
     * 旧页向首端位移 `30.dp` 先行淡出，新页自尾端 `+30.dp` 滑入并淡入；返回时沿水平轴对称反向。
     */
    MaterialSharedAxisX,

    /**
     * Material 3 共享轴 Y（Shared Axis Y）：
     * 旧页向上位移 `30.dp` 先行淡出，新页自下方 `+30.dp` 滑入并淡入；返回时沿垂直轴对称反向。
     */
    MaterialSharedAxisY,

    /**
     * Material 3 共享轴 Z（Shared Axis Z）：
     * 旧页沿纵深轴放大至 `1.08×` 先行淡出，新页自 `0.88×` 放大至 `1.0×` 清晰显出；返回时顶页缩回 `0.88×` 淡出、底页自 `1.08×` 收拢。
     */
    MaterialSharedAxisZ,

    /**
     * Material 3 淡入穿透（Fade Through）：
     * 旧页原位先行淡出让位，新页随后自 `0.92×` 舒展至 `1.0×` 并淡入，避免双页半透明混叠发灰。
     */
    MaterialFadeThrough,

    /**
     * Material 3 容器变换（Container Transform）：
     * 配合 [mochiNavSource] 与 `from = key` 时以临界阻尼无回弹曲线将来源容器连续展开为目标页；
     * 未指定来源时旧页先行淡出让位，随后新页自居中圆角容器视窗平滑展开至全窗口轮廓，返回时对称收拢。
     */
    MaterialContainerTransform,

    /**
     * Material 3 纯净淡入淡出（Fade）：
     * 底层与顶层均保持 `1.0×` 原位静止，旧页先行淡出净空后新页平滑淡入，返回时对称反向交替。
     */
    MaterialFade,
    ;

    public companion object {
        /**
         * 当前运行平台的默认无源页面转场：Android 为 [IosPush]，Desktop 为 [DesktopVertical]。
         */
        public val PlatformDefault: MochiPageTransition
            get() = platformDefaultPageTransition()
    }
}

/** 该转场在提供 `from = sourceKey` 时是否启用 `mochiNavSource` 连续容器变形管线。 */
internal val MochiPageTransition.supportsSourceMorph: Boolean
    get() = this == MochiPageTransition.IosZoom || this == MochiPageTransition.MaterialContainerTransform

/** 该转场是否启用共享顶栏控件原位分裂/汇合变形（适用于全幅整页切换的 [IosPush] 与 [DesktopVertical]；底部升起模态不接管父页顶栏）。 */
internal val MochiPageTransition.usesSharedTopBar: Boolean
    get() = this == MochiPageTransition.IosPush || this == MochiPageTransition.DesktopVertical

/** 该转场在完全打开静止（`progress == 1f`）后是否完全遮挡底层页面（[MochiPageTransition.IosModal] 顶部留出堆叠边，不隐藏底层）。 */
internal val MochiPageTransition.hidesUnderlyingAtRest: Boolean
    get() = this != MochiPageTransition.IosModal

/** 该转场在转场进行中是否需要在底层页面上方绘制独立压暗遮罩层。 */
internal val MochiPageTransition.usesUnderScrimOverlay: Boolean
    get() = when (this) {
        MochiPageTransition.IosPush,
        MochiPageTransition.IosModal,
        MochiPageTransition.IosCover,
        -> true

        MochiPageTransition.DesktopVertical,
        MochiPageTransition.IosZoom,
        MochiPageTransition.MaterialSharedAxisX,
        MochiPageTransition.MaterialSharedAxisY,
        MochiPageTransition.MaterialSharedAxisZ,
        MochiPageTransition.MaterialFadeThrough,
        MochiPageTransition.MaterialContainerTransform,
        MochiPageTransition.MaterialFade,
        -> false
    }

/** 该转场是否支持在页面未消费的纵向向下拖动中直接跟手收起（用于自底部升起的模态与全屏覆盖）。 */
internal val MochiPageTransition.supportsDownwardSwipeDismiss: Boolean
    get() = this == MochiPageTransition.IosModal || this == MochiPageTransition.IosCover

internal fun MochiPageTransition.enterSpring(spec: MochiNavSpec): AnimationSpec<Float> = when (this) {
    MochiPageTransition.IosPush,
    MochiPageTransition.DesktopVertical,
    -> spec.push

    MochiPageTransition.IosModal -> DesktopModalEnterSpring

    MochiPageTransition.IosCover -> CoverSpring

    MochiPageTransition.IosZoom -> ZoomNoSourceSpring

    MochiPageTransition.MaterialSharedAxisX,
    MochiPageTransition.MaterialSharedAxisY,
    MochiPageTransition.MaterialSharedAxisZ,
    MochiPageTransition.MaterialFadeThrough,
    -> MaterialSharedAxisSpring

    MochiPageTransition.MaterialContainerTransform -> MaterialContainerSpring

    MochiPageTransition.MaterialFade -> MaterialFadeSpring
}

internal fun MochiPageTransition.exitSpring(spec: MochiNavSpec): AnimationSpec<Float> = when (this) {
    MochiPageTransition.IosPush,
    MochiPageTransition.DesktopVertical,
    -> spec.push

    MochiPageTransition.IosModal -> DesktopModalExitSpring

    MochiPageTransition.IosCover -> CoverSpring

    MochiPageTransition.IosZoom -> ZoomNoSourceSpring

    MochiPageTransition.MaterialSharedAxisX,
    MochiPageTransition.MaterialSharedAxisY,
    MochiPageTransition.MaterialSharedAxisZ,
    MochiPageTransition.MaterialFadeThrough,
    -> MaterialSharedAxisSpring

    MochiPageTransition.MaterialContainerTransform -> MaterialContainerSpring

    MochiPageTransition.MaterialFade -> MaterialFadeSpring
}

/** `MaterialContainerTransform` 带 `mochiNavSource` 时统一使用的无回弹临界阻尼容器弹簧。 */
internal val MaterialContainerMorphSpring: AnimationSpec<Float> =
    MochiSprings.smooth(400, visibilityThreshold = 0.0002f)

private val DesktopModalEnterSpring: AnimationSpec<Float> =
    MochiSprings.smooth(420, visibilityThreshold = 0.0005f)
private val DesktopModalExitSpring: AnimationSpec<Float> =
    MochiSprings.smooth(360, visibilityThreshold = 0.0005f)
private val CoverSpring: AnimationSpec<Float> =
    MochiSprings.smooth(400, visibilityThreshold = 0.0005f)
private val ZoomNoSourceSpring: AnimationSpec<Float> =
    MochiSprings.smooth(400, visibilityThreshold = 0.0005f)
private val MaterialSharedAxisSpring: AnimationSpec<Float> =
    MochiSprings.smooth(380, visibilityThreshold = 0.0005f)
private val MaterialContainerSpring: AnimationSpec<Float> =
    MochiSprings.smooth(400, visibilityThreshold = 0.0005f)
private val MaterialFadeSpring: AnimationSpec<Float> =
    MochiMotionTokens.Settle

internal val ModalTopRestGap = 24.dp
internal val ModalTopCornerRadius = 22.dp
internal val MaterialSharedAxisDistance = 30.dp
internal val MaterialContainerFallbackCorner = 24.dp
internal val DesktopVerticalShift = 24.dp
