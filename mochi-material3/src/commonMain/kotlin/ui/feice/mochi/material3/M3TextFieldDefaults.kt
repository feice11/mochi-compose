// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ui.feice.mochi.shape.MochiContinuity
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

/**
 * [M3TextField] 与 [M3OutlinedTextField] 各状态下的配色。通常用 [M3TextFieldDefaults.colors] 或
 * [M3OutlinedTextFieldDefaults.colors] 创建，只改需要的几项。
 */
@Immutable
public data class M3TextFieldColors(
    val focusedText: Color,
    val unfocusedText: Color,
    val disabledText: Color,
    val errorText: Color,
    val focusedContainer: Color,
    val unfocusedContainer: Color,
    val disabledContainer: Color,
    val errorContainer: Color,
    val cursor: Color,
    val errorCursor: Color,
    val textSelectionColors: TextSelectionColors,
    val focusedIndicator: Color,
    val unfocusedIndicator: Color,
    val disabledIndicator: Color,
    val errorIndicator: Color,
    val focusedLabel: Color,
    val unfocusedLabel: Color,
    val disabledLabel: Color,
    val errorLabel: Color,
    val focusedLeadingIcon: Color,
    val unfocusedLeadingIcon: Color,
    val disabledLeadingIcon: Color,
    val errorLeadingIcon: Color,
    val focusedTrailingIcon: Color,
    val unfocusedTrailingIcon: Color,
    val disabledTrailingIcon: Color,
    val errorTrailingIcon: Color,
    val focusedPlaceholder: Color,
    val unfocusedPlaceholder: Color,
    val disabledPlaceholder: Color,
    val errorPlaceholder: Color,
    val focusedSupporting: Color,
    val unfocusedSupporting: Color,
    val disabledSupporting: Color,
    val errorSupporting: Color,
    val focusedPrefix: Color,
    val unfocusedPrefix: Color,
    val disabledPrefix: Color,
    val errorPrefix: Color,
    val focusedSuffix: Color,
    val unfocusedSuffix: Color,
    val disabledSuffix: Color,
    val errorSuffix: Color,
) {
    internal fun textColor(enabled: Boolean, isError: Boolean, focused: Boolean): Color = when {
        !enabled -> disabledText
        isError -> errorText
        focused -> focusedText
        else -> unfocusedText
    }

    internal fun containerColor(enabled: Boolean, isError: Boolean, focused: Boolean): Color = when {
        !enabled -> disabledContainer
        isError -> errorContainer
        focused -> focusedContainer
        else -> unfocusedContainer
    }

    // 指示线与描边共用这组颜色；悬停时未聚焦色改为 onSurface 由实现层叠加，不走这里
    internal fun indicatorColor(enabled: Boolean, isError: Boolean, focused: Boolean, hovered: Boolean, hoverColor: Color): Color = when {
        !enabled -> disabledIndicator
        isError -> errorIndicator
        focused -> focusedIndicator
        hovered -> hoverColor
        else -> unfocusedIndicator
    }

    internal fun labelColor(enabled: Boolean, isError: Boolean, focused: Boolean): Color = when {
        !enabled -> disabledLabel
        isError -> errorLabel
        focused -> focusedLabel
        else -> unfocusedLabel
    }

    internal fun leadingIconColor(enabled: Boolean, isError: Boolean, focused: Boolean): Color = when {
        !enabled -> disabledLeadingIcon
        isError -> errorLeadingIcon
        focused -> focusedLeadingIcon
        else -> unfocusedLeadingIcon
    }

    internal fun trailingIconColor(enabled: Boolean, isError: Boolean, focused: Boolean): Color = when {
        !enabled -> disabledTrailingIcon
        isError -> errorTrailingIcon
        focused -> focusedTrailingIcon
        else -> unfocusedTrailingIcon
    }

    internal fun placeholderColor(enabled: Boolean, isError: Boolean, focused: Boolean): Color = when {
        !enabled -> disabledPlaceholder
        isError -> errorPlaceholder
        focused -> focusedPlaceholder
        else -> unfocusedPlaceholder
    }

    internal fun supportingColor(enabled: Boolean, isError: Boolean, focused: Boolean): Color = when {
        !enabled -> disabledSupporting
        isError -> errorSupporting
        focused -> focusedSupporting
        else -> unfocusedSupporting
    }

    internal fun prefixColor(enabled: Boolean, isError: Boolean, focused: Boolean): Color = when {
        !enabled -> disabledPrefix
        isError -> errorPrefix
        focused -> focusedPrefix
        else -> unfocusedPrefix
    }

    internal fun suffixColor(enabled: Boolean, isError: Boolean, focused: Boolean): Color = when {
        !enabled -> disabledSuffix
        isError -> errorSuffix
        focused -> focusedSuffix
        else -> unfocusedSuffix
    }

    internal fun cursorColor(isError: Boolean): Color = if (isError) errorCursor else cursor
}

/** [M3TextField] 的尺寸令牌与默认配色。 */
public object M3TextFieldDefaults {
    /** 容器的最小高度（M3 规格 56dp）。多行输入会按内容撑高。 */
    public val ContainerMinHeight: Dp = 56.dp

    /** 容器的默认最小宽度（View 版 material_textinput_default_width）。 */
    public val MinWidth: Dp = 245.dp

    /** 容器圆角半径，以 G2 连续曲线绘制。 */
    public val CornerRadius: Dp = 4.dp

    /** 首尾图标槽位的边长。 */
    public val IconSize: Dp = 24.dp

    /** 内容区到容器左右边缘的距离。 */
    public val ContentPadding: Dp = 16.dp

    /** 有尾部图标时图标到容器右缘的距离。 */
    public val TrailingEndPadding: Dp = 12.dp

    /** 图标与文字之间的距离。 */
    public val IconTextGap: Dp = 16.dp

    /** 前缀/后缀与输入文字之间的距离。 */
    public val AffixGap: Dp = 2.dp

    /** 说明文案行到容器底部的距离。 */
    public val SupportingTopPadding: Dp = 4.dp

    /** 说明文案行的左右内边距。 */
    public val SupportingHorizontalPadding: Dp = 16.dp

    /** 标签收起后的缩放比（12sp / 16sp）。 */
    public const val LabelCollapsedScale: Float = 0.75f

    /** filled 容器中收起标签到容器顶的距离。 */
    public val LabelCollapsedTopPadding: Dp = 4.dp

    /** 有标签时输入文字到容器顶的距离。 */
    public val TextTopPaddingWithLabel: Dp = 24.dp

    /** 有标签时输入文字到容器底的距离。 */
    public val TextBottomPaddingWithLabel: Dp = 8.dp

    /** 无标签时输入文字的最小垂直内边距（单行时垂直居中）。 */
    public val TextVerticalPadding: Dp = 16.dp

    /** 标签浮动动画时长（View 版 TextInputLayout 的 LABEL_SCALE_ANIMATION_DURATION）。 */
    public const val LabelAnimationDurationMillis: Int = 167

    /** 占位文字淡入/淡出时长（M3 主题下 motionDurationShort2）。 */
    public const val PlaceholderFadeDurationMillis: Int = 100

    /** 占位文字淡入前的延迟（View 版 PLACEHOLDER_START_DELAY）。 */
    public const val PlaceholderFadeInDelayMillis: Int = 67

    /** filled 指示线生长动画时长（M3 motionDurationShort4）。 */
    public const val IndicatorAnimationDurationMillis: Int = 200

    /** 视觉变换切换时已输入文字的模糊过渡时长。 */
    public const val TransformationPulseMillis: Int = 220

    /** 未聚焦时的指示线/描边宽度。 */
    public val UnfocusedOutlineWidth: Dp = 1.dp

    /** 聚焦时的指示线/描边宽度。 */
    public val FocusedOutlineWidth: Dp = 2.dp

    /** outlined 标签缺口两侧的留白（View 版 mtrl_textinput_box_label_cutout_padding）。 */
    public val CutoutPadding: Dp = 4.dp

    /** 默认容器形状：上沿两个 [CornerRadius] 的 G2 连续圆角，下沿直角。 */
    public val Shape: Shape = M3G2CornerShape(CornerRadius, CornerRadius, 0.dp, 0.dp)

    /** 创建 filled 输入框配色，未传入的颜色取自当前主题的 M3 同名角色。 */
    @Composable
    public fun colors(
        focusedText: Color = MochiTheme.colorScheme.onSurface,
        unfocusedText: Color = MochiTheme.colorScheme.onSurface,
        disabledText: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        errorText: Color = MochiTheme.colorScheme.onSurface,
        focusedContainer: Color = MochiTheme.colorScheme.surfaceContainerHighest,
        unfocusedContainer: Color = MochiTheme.colorScheme.surfaceContainerHighest,
        disabledContainer: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.04f).compositeOver(MochiTheme.colorScheme.surface),
        errorContainer: Color = MochiTheme.colorScheme.surfaceContainerHighest,
        cursor: Color = MochiTheme.colorScheme.primary,
        errorCursor: Color = MochiTheme.colorScheme.error,
        textSelectionColors: TextSelectionColors = TextSelectionColors(
            handleColor = MochiTheme.colorScheme.primary,
            backgroundColor = MochiTheme.colorScheme.primary.copy(alpha = 0.4f).compositeOver(MochiTheme.colorScheme.surface),
        ),
        focusedIndicator: Color = MochiTheme.colorScheme.primary,
        unfocusedIndicator: Color = MochiTheme.colorScheme.onSurfaceVariant,
        disabledIndicator: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        errorIndicator: Color = MochiTheme.colorScheme.error,
        focusedLabel: Color = MochiTheme.colorScheme.primary,
        unfocusedLabel: Color = MochiTheme.colorScheme.onSurfaceVariant,
        disabledLabel: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        errorLabel: Color = MochiTheme.colorScheme.error,
        focusedLeadingIcon: Color = MochiTheme.colorScheme.onSurfaceVariant,
        unfocusedLeadingIcon: Color = MochiTheme.colorScheme.onSurfaceVariant,
        disabledLeadingIcon: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        errorLeadingIcon: Color = MochiTheme.colorScheme.onSurfaceVariant,
        focusedTrailingIcon: Color = MochiTheme.colorScheme.onSurfaceVariant,
        unfocusedTrailingIcon: Color = MochiTheme.colorScheme.onSurfaceVariant,
        disabledTrailingIcon: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        errorTrailingIcon: Color = MochiTheme.colorScheme.error,
        focusedPlaceholder: Color = MochiTheme.colorScheme.onSurfaceVariant,
        unfocusedPlaceholder: Color = MochiTheme.colorScheme.onSurfaceVariant,
        disabledPlaceholder: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        errorPlaceholder: Color = MochiTheme.colorScheme.onSurfaceVariant,
        focusedSupporting: Color = MochiTheme.colorScheme.onSurfaceVariant,
        unfocusedSupporting: Color = MochiTheme.colorScheme.onSurfaceVariant,
        disabledSupporting: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        errorSupporting: Color = MochiTheme.colorScheme.error,
        focusedPrefix: Color = MochiTheme.colorScheme.onSurfaceVariant,
        unfocusedPrefix: Color = MochiTheme.colorScheme.onSurfaceVariant,
        disabledPrefix: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        errorPrefix: Color = MochiTheme.colorScheme.onSurfaceVariant,
        focusedSuffix: Color = MochiTheme.colorScheme.onSurfaceVariant,
        unfocusedSuffix: Color = MochiTheme.colorScheme.onSurfaceVariant,
        disabledSuffix: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        errorSuffix: Color = MochiTheme.colorScheme.onSurfaceVariant,
    ): M3TextFieldColors = M3TextFieldColors(
        focusedText = focusedText,
        unfocusedText = unfocusedText,
        disabledText = disabledText,
        errorText = errorText,
        focusedContainer = focusedContainer,
        unfocusedContainer = unfocusedContainer,
        disabledContainer = disabledContainer,
        errorContainer = errorContainer,
        cursor = cursor,
        errorCursor = errorCursor,
        textSelectionColors = textSelectionColors,
        focusedIndicator = focusedIndicator,
        unfocusedIndicator = unfocusedIndicator,
        disabledIndicator = disabledIndicator,
        errorIndicator = errorIndicator,
        focusedLabel = focusedLabel,
        unfocusedLabel = unfocusedLabel,
        disabledLabel = disabledLabel,
        errorLabel = errorLabel,
        focusedLeadingIcon = focusedLeadingIcon,
        unfocusedLeadingIcon = unfocusedLeadingIcon,
        disabledLeadingIcon = disabledLeadingIcon,
        errorLeadingIcon = errorLeadingIcon,
        focusedTrailingIcon = focusedTrailingIcon,
        unfocusedTrailingIcon = unfocusedTrailingIcon,
        disabledTrailingIcon = disabledTrailingIcon,
        errorTrailingIcon = errorTrailingIcon,
        focusedPlaceholder = focusedPlaceholder,
        unfocusedPlaceholder = unfocusedPlaceholder,
        disabledPlaceholder = disabledPlaceholder,
        errorPlaceholder = errorPlaceholder,
        focusedSupporting = focusedSupporting,
        unfocusedSupporting = unfocusedSupporting,
        disabledSupporting = disabledSupporting,
        errorSupporting = errorSupporting,
        focusedPrefix = focusedPrefix,
        unfocusedPrefix = unfocusedPrefix,
        disabledPrefix = disabledPrefix,
        errorPrefix = errorPrefix,
        focusedSuffix = focusedSuffix,
        unfocusedSuffix = unfocusedSuffix,
        disabledSuffix = disabledSuffix,
        errorSuffix = errorSuffix,
    )
}

/** [M3OutlinedTextFieldDefaults] 的默认描边容器形状：四个 [M3TextFieldDefaults.CornerRadius] 的 G2 连续圆角。 */
internal val M3OutlinedG2Shape: Shape = MochiRoundedRectangle(M3TextFieldDefaults.CornerRadius)

/** 四角半径可不同的 G2 连续圆角形状（filled 只需要上沿圆角）。 */
internal class M3G2CornerShape(
    private val topLeft: Dp,
    private val topRight: Dp,
    private val bottomRight: Dp,
    private val bottomLeft: Dp,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val tl = with(density) { topLeft.toPx() }
        val tr = with(density) { topRight.toPx() }
        val br = with(density) { bottomRight.toPx() }
        val bl = with(density) { bottomLeft.toPx() }
        return MochiContinuity.createRoundedRectangleOutline(size, tl, tr, br, bl)
    }
}
