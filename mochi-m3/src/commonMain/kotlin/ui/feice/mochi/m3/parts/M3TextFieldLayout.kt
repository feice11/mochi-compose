// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.m3.parts

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.lerp
import kotlin.math.roundToInt
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.content.mochiBlur
import ui.feice.mochi.effect.content.mochiBlurAlpha
import ui.feice.mochi.m3.M3TextFieldColors
import ui.feice.mochi.m3.M3TextFieldDefaults
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.LocalTextStyle

// 参考 material-components-android 的 TextInputLayout / CutoutDrawable / IndicatorViewController：
// https://github.com/material-components/material-components-android/blob/master/lib/java/com/google/android/material/textfield/TextInputLayout.java

/**
 * [ui.feice.mochi.m3.M3TextField] 与 [ui.feice.mochi.m3.M3OutlinedTextField] 共用的装饰盒：
 * 容器、标签、占位、首尾图标、前后缀与说明文案行的布局，以及指示线/描边/缺口的绘制。
 */
@Composable
internal fun M3TextFieldDecoration(
    outlined: Boolean,
    enabled: Boolean,
    isError: Boolean,
    hasText: Boolean,
    interactionSource: InteractionSource,
    colors: M3TextFieldColors,
    shape: Shape,
    hoverIndicatorColor: Color,
    contentTextStyle: TextStyle,
    supportingTextStyle: TextStyle,
    innerTextField: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    textPulse: Float = 0f,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
) {
    val focused by interactionSource.collectIsFocusedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    val reduce = m3ReduceMotion()

    // 指示线的生长原点：按下先记为候选，聚焦到达时认领（触摸聚焦=触点，键盘聚焦=中心）；
    // 失焦不清掉，缩回动画仍沿原触点收回
    var pressOriginX by remember { mutableStateOf<Float?>(null) }
    var pendingPressX by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect {
            when (it) {
                is PressInteraction.Press -> pendingPressX = it.pressPosition.x

                is FocusInteraction.Focus -> pressOriginX = pendingPressX

                is FocusInteraction.Unfocus -> pendingPressX = null

                // 按压被取消时没有聚焦跟随，清掉候选，免得键盘聚焦认领陈旧触点（Release 不能清，聚焦在抬起后才到）
                is PressInteraction.Cancel -> pendingPressX = null
            }
        }
    }

    // 标签收起条件与 View 版 updateLabelState 一致：有文字，或启用且聚焦；错误只改标签颜色
    val collapsed = label != null && (hasText || (enabled && focused))
    val labelFraction by animateFloatAsState(
        targetValue = if (collapsed) 1f else 0f,
        animationSpec = if (reduce) snap() else tween(M3TextFieldDefaults.LabelAnimationDurationMillis, easing = M3LabelEasing),
        label = "label",
    )
    // 聚焦进度：filled 驱动指示线生长，outlined 驱动描边粗细。
    // 用 standard 缓动而不是 emphasized decelerate：生长是签名动效，前载曲线会把它压成一闪而过
    val focusProgress by animateFloatAsState(
        targetValue = if (focused && enabled) 1f else 0f,
        animationSpec = if (reduce) snap() else tween(M3TextFieldDefaults.IndicatorAnimationDurationMillis, easing = M3StandardEasing),
        label = "focus",
    )

    val containerColor by animateColorAsState(colors.containerColor(enabled, isError, focused), M3ColorSpring, label = "container")
    val indicatorColor by animateColorAsState(
        colors.indicatorColor(enabled, isError, focused, hovered, hoverIndicatorColor),
        M3ColorSpring,
        label = "indicator",
    )
    val unfocusedIndicatorColor by animateColorAsState(
        colors.indicatorColor(enabled, isError, focused = false, hovered = hovered, hoverColor = hoverIndicatorColor),
        M3ColorSpring,
        label = "unfocusedIndicator",
    )
    val labelColor by animateColorAsState(colors.labelColor(enabled, isError, focused), M3ColorSpring, label = "label")
    val leadingColor by animateColorAsState(colors.leadingIconColor(enabled, isError, focused), M3ColorSpring, label = "leading")
    val trailingColor by animateColorAsState(colors.trailingIconColor(enabled, isError, focused), M3ColorSpring, label = "trailing")
    val placeholderColor by animateColorAsState(colors.placeholderColor(enabled, isError, focused), M3ColorSpring, label = "placeholder")
    val prefixColor by animateColorAsState(colors.prefixColor(enabled, isError, focused), M3ColorSpring, label = "prefix")
    val suffixColor by animateColorAsState(colors.suffixColor(enabled, isError, focused), M3ColorSpring, label = "suffix")
    val supportingColor by animateColorAsState(colors.supportingColor(enabled, isError, focused), M3ColorSpring, label = "supporting")

    // 占位文字：标签收起且内容为空时才显示，淡入带官方延迟
    val placeholderVisible = placeholder != null && (label == null || collapsed) && !hasText
    val placeholderProgress = m3PlaceholderProgress(placeholderVisible)

    Column(modifier) {
        M3FieldContainer(
            outlined = outlined,
            collapsed = collapsed,
            hasText = hasText,
            labelFraction = labelFraction,
            focusProgress = focusProgress,
            pressOriginX = pressOriginX,
            contentTextStyle = contentTextStyle,
            containerColor = containerColor,
            indicatorColor = indicatorColor,
            unfocusedIndicatorColor = unfocusedIndicatorColor,
            labelColor = labelColor,
            leadingColor = leadingColor,
            trailingColor = trailingColor,
            placeholderColor = placeholderColor,
            prefixColor = prefixColor,
            suffixColor = suffixColor,
            placeholderProgress = placeholderProgress,
            textPulse = textPulse,
            shape = shape,
            innerTextField = innerTextField,
            label = label,
            placeholder = placeholder,
            leading = leading,
            trailing = trailing,
            prefix = prefix,
            suffix = suffix,
        )
        // 说明文案行：出现/消失走模糊显隐（下方内容平滑让位），文案互换由调用方在槽位内用 MochiBlurText
        MochiBlurVisibility(visible = supportingText != null, contentAlignment = Alignment.TopStart) {
            Row(
                Modifier.padding(
                    start = M3TextFieldDefaults.SupportingHorizontalPadding,
                    end = M3TextFieldDefaults.SupportingHorizontalPadding,
                    top = M3TextFieldDefaults.SupportingTopPadding,
                ),
            ) {
                CompositionLocalProvider(
                    LocalContentColor provides supportingColor,
                    LocalTextStyle provides supportingTextStyle,
                ) { supportingText?.invoke() }
            }
        }
    }
}

// 槽位显隐的门控阈值：进度低于它就不组合
private const val SlotVisibilityThreshold = 0.001f

// outlined 缺口段模糊淡出的最大半径
private val NotchBlur = 4.dp

/** 当前帧的标签缺口（px），放置阶段写入、绘制阶段读取；标签不浮起时无缺口。 */
private class M3FieldCutout {
    var left = 0f
    var right = 0f
}

@Composable
private fun M3FieldContainer(
    outlined: Boolean,
    collapsed: Boolean,
    hasText: Boolean,
    labelFraction: Float,
    focusProgress: Float,
    pressOriginX: Float?,
    contentTextStyle: TextStyle,
    containerColor: Color,
    indicatorColor: Color,
    unfocusedIndicatorColor: Color,
    labelColor: Color,
    leadingColor: Color,
    trailingColor: Color,
    placeholderColor: Color,
    prefixColor: Color,
    suffixColor: Color,
    placeholderProgress: Float,
    textPulse: Float,
    shape: Shape,
    innerTextField: @Composable () -> Unit,
    label: @Composable (() -> Unit)?,
    placeholder: @Composable (() -> Unit)?,
    leading: @Composable (() -> Unit)?,
    trailing: @Composable (() -> Unit)?,
    prefix: @Composable (() -> Unit)?,
    suffix: @Composable (() -> Unit)?,
) {
    val unfocusedWidth = M3TextFieldDefaults.UnfocusedOutlineWidth
    val focusedWidth = M3TextFieldDefaults.FocusedOutlineWidth
    val cutout = remember { M3FieldCutout() }
    Layout(
        modifier = Modifier.drawBehind {
            val outline = shape.createOutline(size, layoutDirection, this)
            drawOutline(outline, containerColor)
            if (outlined) {
                // 描边：宽度随聚焦进度 1dp→2dp；标签浮起时在描边上开缺口（CutoutDrawable 同款 clipOut）
                val strokeWidth = lerp(unfocusedWidth.toPx(), focusedWidth.toPx(), focusProgress)
                val stroke = Stroke(strokeWidth)
                if (labelFraction > SlotVisibilityThreshold) {
                    // 描边以轮廓线为中心内外各画一半，缺口上下各让出半个线宽，外侧半根线也要挖掉
                    clipRect(cutout.left, -strokeWidth / 2f, cutout.right, strokeWidth / 2f, clipOp = ClipOp.Difference) {
                        drawOutline(outline, indicatorColor, style = stroke)
                    }
                } else {
                    drawOutline(outline, indicatorColor, style = stroke)
                }
            } else {
                // 指示线：未聚焦时整条 1dp；聚焦时 2dp 从触点向两侧生长
                val baseWidth = unfocusedWidth.toPx()
                drawRect(
                    color = unfocusedIndicatorColor,
                    topLeft = Offset(0f, size.height - baseWidth),
                    size = Size(size.width, baseWidth),
                )
                if (focusProgress > 0f) {
                    val lineWidth = focusedWidth.toPx()
                    val origin = (pressOriginX ?: size.width / 2f).fastCoerceIn(0f, size.width)
                    val left = origin * (1f - focusProgress)
                    val right = origin + (size.width - origin) * focusProgress
                    drawRect(
                        color = indicatorColor,
                        topLeft = Offset(left, size.height - lineWidth),
                        size = Size(right - left, lineWidth),
                    )
                }
            }
        },
        content = {
            if (leading != null) {
                CompositionLocalProvider(LocalContentColor provides leadingColor) {
                    Box(Modifier.layoutId("leading")) { leading() }
                }
            }
            // 前后缀只在标签收起后可见（淡出跟随浮动进度），否则与展开的标签重叠
            val affixAlpha = if (label == null) 1f else labelFraction
            fun Modifier.affixLayer(): Modifier = if (affixAlpha >= 1f) this else graphicsLayer { alpha = affixAlpha }
            if (prefix != null && affixAlpha > SlotVisibilityThreshold) {
                CompositionLocalProvider(LocalContentColor provides prefixColor, LocalTextStyle provides contentTextStyle) {
                    Box(Modifier.layoutId("prefix")) { Box(Modifier.affixLayer()) { prefix() } }
                }
            }
            if (suffix != null && affixAlpha > SlotVisibilityThreshold) {
                CompositionLocalProvider(LocalContentColor provides suffixColor, LocalTextStyle provides contentTextStyle) {
                    Box(Modifier.layoutId("suffix")) { Box(Modifier.affixLayer()) { suffix() } }
                }
            }
            if (trailing != null) {
                CompositionLocalProvider(LocalContentColor provides trailingColor) {
                    Box(Modifier.layoutId("trailing")) { trailing() }
                }
            }
            if (placeholder != null && placeholderProgress > SlotVisibilityThreshold) {
                CompositionLocalProvider(LocalContentColor provides placeholderColor, LocalTextStyle provides contentTextStyle) {
                    val settled = placeholderProgress >= 0.999f
                    val effect = if (settled) {
                        Modifier
                    } else {
                        // 过渡中：透明度 + 轻模糊；尘埃落定后摘掉图层正常栅格化
                        Modifier
                            .graphicsLayer { mochiBlurAlpha(placeholderProgress, m3RevealBlur(placeholderProgress, PlaceholderBlur)) }
                            .mochiBlur { m3RevealBlur(placeholderProgress, PlaceholderBlur) }
                    }
                    Box(Modifier.layoutId("placeholder")) { Box(effect) { placeholder() } }
                }
            }
            if (outlined && label != null) {
                // 缺口开合不是秒切：被挖掉的那段描边（缺口区内是一段水平直线）随标签浮动模糊淡出、淡入
                val segmentAlpha = 1f - labelFraction
                if (labelFraction > SlotVisibilityThreshold && segmentAlpha > 0.01f) {
                    Box(
                        Modifier.layoutId("notch")
                            .graphicsLayer { mochiBlurAlpha(segmentAlpha, NotchBlur * labelFraction) }
                            .mochiBlur(overflow = NotchBlur) { NotchBlur * labelFraction }
                            .drawBehind { drawRect(indicatorColor) },
                    )
                }
            }
            if (label != null) {
                CompositionLocalProvider(LocalContentColor provides labelColor, LocalTextStyle provides contentTextStyle) {
                    Box(Modifier.layoutId("label")) { label() }
                }
            }
            // 变换切换脉冲：已输入文字模糊+微淡入地过渡到新渲染（光标绘制经实测不受这层模糊影响）
            // 位置由外层 Box 决定，图层只在过渡时挂在里层：两者放在同一个节点上，摘掉图层时文字可能丢掉位置
            val textEffect = if (textPulse > SlotVisibilityThreshold) {
                Modifier
                    .graphicsLayer { mochiBlurAlpha(1f - textPulse * 0.5f, 6.dp * textPulse) }
                    .mochiBlur { 6.dp * textPulse }
            } else {
                Modifier
            }
            Box(Modifier.layoutId("text")) { Box(textEffect) { innerTextField() } }
        },
    ) { measurables, constraints ->
        val contentPadding = M3TextFieldDefaults.ContentPadding.roundToPx()
        val iconGap = M3TextFieldDefaults.IconTextGap.roundToPx()
        val trailingEnd = M3TextFieldDefaults.TrailingEndPadding.roundToPx()
        val affixGap = M3TextFieldDefaults.AffixGap.roundToPx()
        val minHeight = M3TextFieldDefaults.ContainerMinHeight.roundToPx()
        val topPadWithLabel = M3TextFieldDefaults.TextTopPaddingWithLabel.roundToPx()
        val bottomPadWithLabel = M3TextFieldDefaults.TextBottomPaddingWithLabel.roundToPx()
        val verticalPad = M3TextFieldDefaults.TextVerticalPadding.roundToPx()
        val collapsedScale = M3TextFieldDefaults.LabelCollapsedScale

        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        fun measure(id: String): Placeable? = measurables.firstOrNull { it.layoutId == id }?.measure(loose)

        val leading = measure("leading")
        val trailing = measure("trailing")
        val prefix = measure("prefix")
        val suffix = measure("suffix")

        // 放在可以横向滚动的容器里时宽度没有上限，用默认的最小宽度
        val width = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            maxOf(constraints.minWidth, M3TextFieldDefaults.MinWidth.roundToPx())
        }
        val contentLeft = contentPadding + (leading?.let { it.width + iconGap } ?: 0)
        val contentRight = width - if (trailing != null) trailing.width + iconGap + trailingEnd else contentPadding
        val textWidth = (
            contentRight - contentLeft -
                (prefix?.let { it.width + affixGap } ?: 0) -
                (suffix?.let { it.width + affixGap } ?: 0)
            ).coerceAtLeast(0)

        val strokeWidthPx = lerp(unfocusedWidth.toPx(), focusedWidth.toPx(), focusProgress)
        val label = measurables.firstOrNull { it.layoutId == "label" }
            ?.measure(loose.copy(maxWidth = (contentRight - contentLeft).coerceAtLeast(0)))
        // 缺口覆盖层的宽度跟标签走，高度取整条描边带
        val notch = if (outlined && label != null) {
            val scale = lerp(1f, collapsedScale, labelFraction)
            val notchWidth = (label.width * scale + 2 * M3TextFieldDefaults.CutoutPadding.toPx()).toInt()
            measurables.firstOrNull { it.layoutId == "notch" }
                ?.measure(Constraints.fixed(notchWidth, strokeWidthPx.roundToInt().coerceAtLeast(1)))
        } else {
            null
        }

        val text = measurables.first { it.layoutId == "text" }.measure(loose.copy(maxWidth = textWidth))
        val placeholder = measurables.firstOrNull { it.layoutId == "placeholder" }?.measure(loose.copy(maxWidth = textWidth))

        val textHeight = maxOf(text.height, placeholder?.height ?: 0, prefix?.height ?: 0, suffix?.height ?: 0)
        // outlined 的标签骑在描边上不占内部空间，文字始终按无标签垂直居中
        val labeled = label != null && !outlined
        val topPad = if (labeled) topPadWithLabel else verticalPad
        val bottomPad = if (labeled) bottomPadWithLabel else verticalPad
        val containerHeight = maxOf(minHeight, topPad + textHeight + bottomPad)

        layout(width, containerHeight) {
            val textY = topPad
            leading?.placeRelative(contentPadding, (containerHeight - leading.height) / 2)
            trailing?.placeRelative(width - trailingEnd - trailing.width, (containerHeight - trailing.height) / 2)
            val textX = contentLeft + (prefix?.let { it.width + affixGap } ?: 0)
            // 前后缀与占位和首行文字顶对齐（官方 textPosition 行为），多行时不落去文本块中间
            prefix?.placeRelative(contentLeft, textY)
            suffix?.placeRelative(contentRight - suffix.width, textY)
            placeholder?.placeRelative(textX, textY)
            text.placeRelative(textX, textY)
            if (label != null) {
                val scale = lerp(1f, collapsedScale, labelFraction)
                // 展开的标签在容器里垂直居中（outlined 文字本身居中，展开中心即文字中心）
                val expandedCenterY = if (outlined) textY + textHeight / 2f else containerHeight / 2f
                val collapsedCenterY = if (outlined) {
                    // 骑在描边线中央
                    lerp(unfocusedWidth.toPx(), focusedWidth.toPx(), focusProgress) / 2f
                } else {
                    M3TextFieldDefaults.LabelCollapsedTopPadding.toPx() + label.height * collapsedScale / 2f
                }
                val centerY = lerp(expandedCenterY, collapsedCenterY, labelFraction)
                // placeWithLayer 不做 RTL 镜像，手动换算；缩放锚点跟着贴到内容一侧
                val rtl = layoutDirection == LayoutDirection.Rtl
                val labelX = if (rtl) width - contentLeft - label.width else contentLeft
                val visualLeft = if (rtl) labelX + label.width * (1f - scale) else labelX.toFloat()
                cutout.left = visualLeft - M3TextFieldDefaults.CutoutPadding.toPx()
                cutout.right = visualLeft + label.width * scale + M3TextFieldDefaults.CutoutPadding.toPx()
                label.placeWithLayer(labelX, (centerY - label.height / 2f).toInt()) {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = if (rtl) TransformOrigin(1f, 0.5f) else TransformOrigin(0f, 0.5f)
                }
            }
            // 覆盖层把被挖掉的描边段（水平直线）画回缺口带，模糊淡入淡出由它的层负责。
            // 放在 label 块之后：cutout 是视觉坐标（RTL 换算已含）且当帧刚写入，用 place 不再镜像
            notch?.place(cutout.left.roundToInt(), (-strokeWidthPx / 2f).roundToInt())
        }
    }
}
