// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.animation.VectorConverter
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector4D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousRoundedRectangle
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.tanh
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotion
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.basic.LiquidMenu
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiItemLayout
import ui.feice.mochi.basic.MochiStyle
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.parts.MochiGlyphs
import ui.feice.mochi.effect.glow.MochiGlowDefaults
import ui.feice.mochi.effect.glow.MochiGlowSpec
import ui.feice.mochi.effect.glow.drawGlow
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.shape.continuityFor
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/** 按着选项时高亮块缩到多少 */
private const val ItemPressScale = 0.96f

/** 按着选项时高亮块朝手指最多偏多远 */
private val ItemFollow = 3.dp

private val MenuItemColorSpring = spring<Color>()

private class CachedPathOutline {
    private var lastPath: Path? = null
    private var cached: Outline.Generic? = null

    fun get(path: Path): Outline.Generic {
        val prev = cached
        if (prev != null && lastPath === path) return prev
        lastPath = path
        return Outline.Generic(path).also { cached = it }
    }
}

/**
 * 惰性列表项颜色过渡：挂载期间颜色未发生变化时不分配 [Animatable]、`Channel` 或启动协程；
 * 仅当挂载后选中态或主题色实际跳变时，按与 [androidx.compose.animation.animateColorAsState] 一致的色彩空间转换与默认弹簧平滑过渡。
 */
@Composable
private fun animateMenuItemColorLazy(targetColor: Color): Color {
    val lastTarget = remember { arrayOf(targetColor) }
    val animHolder = remember { arrayOfNulls<Animatable<Color, AnimationVector4D>>(1) }
    var anim = animHolder[0]
    val prevTarget = lastTarget[0]
    if (prevTarget != targetColor) {
        if (anim == null) {
            anim = Animatable(prevTarget, (Color.VectorConverter)(targetColor.colorSpace))
            animHolder[0] = anim
        }
        lastTarget[0] = targetColor
    }
    if (anim != null) {
        LaunchedEffect(targetColor) {
            anim.animateTo(targetColor, MenuItemColorSpring)
        }
        return anim.value
    }
    return targetColor
}

/**
 * 选择列表的菜单项（下拉菜单、多级子菜单和长按菜单共用，视觉和手感一致）：
 * - 滑动高亮块：前缘快、后缘慢，滑动时被拉长、横向收窄一点
 * - 按着选项：高亮块缩到 0.96、朝手指偏一点，选项自己亮起高光（比面板的光跟得快）
 * - Material 布局有独立滑动的选中块；iOS 布局对勾在最左
 * - 打开时逐项错开出现；列表能滚动时只组合视口里的几项
 */
@Composable
internal fun MochiList(
    items: List<MochiItem>,
    selectedIndex: Int,
    style: MochiStyle,
    px: MochiPx,
    motion: MochiMotion,
    upward: Boolean,
    hover: () -> Int,
    pointer: () -> Offset?,
    contentOrigin: () -> Offset,
    effects: () -> Float,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    scroll: () -> Float = { 0f },
    window: Int = items.size,
    headerArrowProgress: () -> Float = { 1f },
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val density = LocalDensity.current
    // 玻璃菜单和 iOS 布局一样：对勾在左、选中不铺底色
    val ios = style.itemLayout == MochiItemLayout.Ios || style.liquid
    val itemH = px.itemHeight
    val dividerSpace = px.dividerSpace
    val slots = remember(items, itemH, dividerSpace) { items.menuSlotOffsets(itemH, dividerSpace) }
    val currentScroll by rememberUpdatedState(scroll)
    // 子菜单首行保留父项图标，但不让没有图标的子项凭空多出一列空白
    val icons = remember(items) { items.any { !it.back && it.icon != null } }
    val hlPathCache = remember { G2PathCache() }
    val hlOutlineCache = remember { CachedPathOutline() }
    val currentItems by rememberUpdatedState(items)
    val currentHover by rememberUpdatedState(hover)
    val currentPointer by rememberUpdatedState(pointer)
    val currentOnSelect by rememberUpdatedState(onSelect)
    var width by remember { mutableFloatStateOf(0f) }

    // 高亮块：前缘快、后缘慢 → 滑动时被拉长；拉长时横向收窄一点
    val hlTop = remember { Animatable(0f) }
    val hlBot = remember { Animatable(itemH) }
    val hlAlpha = remember { Animatable(0f) }

    // 选项自己的光：比面板的光跟得快
    val itemGlowSpec = remember(style.glowColor) { MochiGlowSpec(style.glowColor, followResponse = 0.16f, followDamping = 0.8f) }
    val itemGlow = rememberMochiGlowState(itemGlowSpec, pointer = { currentPointer() ?: Offset.Zero })
    val hlPress = remember { Animatable(1f) }
    LaunchedEffect(px) {
        snapshotFlow { currentHover() >= 0 && currentPointer() != null }.distinctUntilChanged().collect { on ->
            if (on) {
                launch { itemGlow.press(radius = MochiGlowDefaults.radius(Size(width, itemH), density)) }
                launch { hlPress.animateTo(ItemPressScale, MochiMotionTokens.PressDown) }
            } else {
                itemGlow.markReleased()
                launch { itemGlow.release() }
                launch { hlPress.animateTo(1f, MochiMotionTokens.PressRelease) }
            }
        }
    }
    LaunchedEffect(px) {
        var prev = -1
        val fast = MochiMotions.responseSpring(0.19f, 0.78f)
        val slow = MochiMotions.responseSpring(0.32f, 0.86f)
        val alphaIn = MochiMotions.responseSpring(0.12f, 1f)
        val alphaOut = MochiMotions.responseSpring(0.18f, 1f)
        snapshotFlow { currentHover() }.collect { i ->
            val p = prev
            prev = i
            if (i < 0) {
                launch { hlAlpha.animateTo(0f, alphaOut) }
                return@collect
            }
            val top = currentItems.itemTopPx(i, itemH, dividerSpace)
            val bot = top + itemH
            if (p < 0 || hlAlpha.value < 0.05f) {
                hlTop.snapTo(top)
                hlBot.snapTo(bot)
            } else {
                launch { hlTop.animateTo(top, if (i < p) fast else slow) }
                launch { hlBot.animateTo(bot, if (i > p) fast else slow) }
            }
            launch { hlAlpha.animateTo(1f, alphaIn) }
        }
    }

    val innerRadius = (style.panelCornerRadius - style.panelPadding).coerceAtLeast(4.dp)
    val innerRadiusPx = with(density) { innerRadius.toPx() }
    val sixDpPx = with(density) { 6.dp.toPx() }
    val itemFollowPx = with(density) { ItemFollow.toPx() }
    val staggerShiftPx = with(density) { 8.dp.toPx() }
    val itemShape = remember(innerRadius, style.g2Smoothing) {
        ContinuousRoundedRectangle(innerRadius, continuityFor(style.g2Smoothing))
    }
    val showIndicator = !ios && selectedIndex in items.indices
    val indicatorYState: State<Float>? = if (showIndicator) {
        animateFloatAsState(
            targetValue = slots[selectedIndex + 1] - itemH,
            animationSpec = spring(dampingRatio = 0.6f, stiffness = 800f),
            label = "indicator",
        )
    } else {
        null
    }
    val radio = remember(items, selectedIndex) { selectedIndex >= 0 || items.any { !it.back && it.checked } }
    val submenus = remember(items) { items.any { !it.back && it.opensLevel } }
    val iconAndSubmenu = remember(items) { items.any { !it.back && it.icon != null && it.opensLevel } }
    val dir = if (upward) 1f else -1f

    Box(
        modifier
            .onSizeChanged { width = it.width.toFloat() }
            .drawBehind {
                val a = hlAlpha.value.coerceIn(0f, 1f)
                if (a <= 0.01f) return@drawBehind
                val top = min(hlTop.value, hlBot.value) - scroll()
                val h = abs(hlBot.value - hlTop.value)
                val s = ((h - itemH) / itemH).coerceIn(0f, 1f)
                val inset = s * sixDpPx
                val k = hlPress.value
                val pressed = ((1f - k) / (1f - ItemPressScale)).coerceIn(0f, 1f)
                val light = itemGlow.center - contentOrigin()
                val base = Rect(inset, top, size.width - inset, top + h)
                val follow = itemFollowPx * pressed
                val shift = Offset(
                    follow * tanh((light.x - base.center.x) / (base.width / 2f).coerceAtLeast(1f)),
                    follow * tanh((light.y - base.center.y) / (base.height / 2f).coerceAtLeast(1f)),
                )
                val half = Offset(base.width * k / 2f, base.height * k / 2f)
                val r = Rect(base.center - half, base.center + half).translate(shift)
                val path = hlPathCache.get(r, (innerRadiusPx + s * sixDpPx) * k, style.g2Smoothing)
                drawPath(path, style.highlightColor, alpha = a)
                if (itemGlow.intensity * a > 0.01f) {
                    drawGlow(itemGlow, hlOutlineCache.get(path), light, intensityScale = a, base = style.highlightColor)
                }
            },
    ) {
        if (showIndicator && indicatorYState != null) {
            Box(
                Modifier
                    .offset { IntOffset(0, (indicatorYState.value - scroll()).roundToInt()) }
                    .fillMaxWidth()
                    .height(style.itemHeight)
                    .background(style.selectedColor, itemShape),
            )
        }
        val first by remember(slots) {
            derivedStateOf { slots.firstMenuSlot(currentScroll()) }
        }
        val from = first.coerceIn(0, max(0, items.size - 1))
        val until = min(items.size, from + window)
        Column(
            Modifier
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .offset { IntOffset(0, (slots[from] - scroll()).roundToInt()) },
        ) {
            val dividerColor = style.onPanelColor.copy(alpha = if (style.liquid) 0.16f else 0.12f)
            for (i in from until until) {
                key(i) {
                    val item = items[i]
                    val itemEnabled = item.back || item.itemEnabled
                    val selected = !item.back && (i == selectedIndex || item.checked)
                    val base = if (item.destructive) style.destructiveColor else style.onPanelColor
                    val staticColor = if (itemEnabled) base else base.copy(alpha = base.alpha * MochiDefaults.DisabledAlpha)
                    val color = if (ios || item.back) {
                        staticColor
                    } else {
                        val indicatorSelected = i == selectedIndex
                        val rawColor = animateMenuItemColorLazy(if (indicatorSelected) style.onSelectedColor else base)
                        if (itemEnabled) rawColor else rawColor.copy(alpha = rawColor.alpha * MochiDefaults.DisabledAlpha)
                    }
                    val staggerModifier = if (motion.stagger > 0f) {
                        Modifier.graphicsLayer {
                            val t = staggered(effects(), i, items.size, motion.stagger)
                            alpha = t
                            translationY = (1f - t) * dir * staggerShiftPx
                        }
                    } else {
                        Modifier
                    }
                    if (items.hasDividerBefore(i)) {
                        MenuGroupDivider(dividerColor, staggerModifier)
                    }
                    val row = staggerModifier
                        .semantics(mergeDescendants = true) {
                            role = Role.Button
                            if (!itemEnabled) disabled()
                            onClick {
                                if (itemEnabled) {
                                    currentOnSelect(i)
                                    true
                                } else {
                                    false
                                }
                            }
                        }
                        .fillMaxWidth()
                        .height(style.itemHeight)
                    if (item.back) {
                        SubmenuHeaderRow(item, style, row, staticColor, headerArrowProgress, leadingIconColumn = icons)
                    } else if (style.liquid) {
                        LiquidRow(item, staticColor, selected, radio, icons, row)
                    } else {
                        Row(
                            row.padding(start = if (ios) 12.dp else 16.dp, end = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (ios) {
                                if (radio) {
                                    Box(Modifier.size(CheckSize), contentAlignment = Alignment.Center) {
                                        if (selected) MochiGlyphs.Check(staticColor)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                }
                                ItemLabel(item.label, staticColor, Modifier.weight(1f))
                                if (iconAndSubmenu) {
                                    Spacer(Modifier.width(10.dp))
                                    Box(Modifier.size(IconSize), contentAlignment = Alignment.Center) {
                                        if (item.icon != null) item.icon(staticColor)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Box(Modifier.size(ChevronSlotSize), contentAlignment = Alignment.Center) {
                                        if (item.opensLevel) MochiGlyphs.Chevron(staticColor.copy(alpha = 0.6f), size = 13.dp)
                                    }
                                } else if (icons || submenus) {
                                    Spacer(Modifier.width(10.dp))
                                    Box(Modifier.size(IconSize), contentAlignment = Alignment.Center) {
                                        when {
                                            item.icon != null -> item.icon(staticColor)
                                            item.opensLevel -> MochiGlyphs.Chevron(staticColor.copy(alpha = 0.6f), size = 13.dp)
                                        }
                                    }
                                }
                            } else {
                                if (icons) {
                                    Box(Modifier.size(IconSize), contentAlignment = Alignment.Center) {
                                        if (item.icon != null) item.icon(color)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                }
                                ItemLabel(item.label, color, Modifier.weight(1f))
                                if (submenus) {
                                    Spacer(Modifier.width(12.dp))
                                    Box(Modifier.size(CheckSize), contentAlignment = Alignment.Center) {
                                        when {
                                            selected -> MochiGlyphs.Check(color)
                                            item.opensLevel -> MochiGlyphs.Chevron(color.copy(alpha = 0.6f), size = 13.dp)
                                        }
                                    }
                                } else if (selected) {
                                    MochiGlyphs.Check(color)
                                }
                            }
                        }
                    }
                }
            }
        }
        overlay()
    }
}

/** 菜单分组分割线：占 [MenuDividerSpace]（上下各 4dp 边距），0.5dp 细线垂直居中、水平各内缩 12dp */
@Composable
internal fun MenuGroupDivider(color: Color, modifier: Modifier = Modifier) {
    Spacer(
        modifier
            .fillMaxWidth()
            .height(MenuDividerSpace)
            .drawBehind {
                val h = 1f.coerceAtLeast(0.5.dp.toPx().roundToInt().toFloat())
                val inset = 12.dp.toPx()
                drawRect(color, Offset(inset, (size.height - h) / 2f), Size((size.width - inset * 2f).coerceAtLeast(0f), h))
            },
    )
}

@Composable
private fun LiquidRow(item: MochiItem, color: Color, selected: Boolean, radio: Boolean, icons: Boolean, modifier: Modifier = Modifier) {
    val m = LiquidMenu
    val l = m.Padding + if (radio) m.SelectionIndent else 0.dp
    Box(modifier.padding(end = m.Padding - m.Inset), contentAlignment = Alignment.CenterStart) {
        if (selected) {
            Box(
                Modifier.offset(x = l / 2 + m.CheckOffset - m.Inset - CheckSize / 2).size(CheckSize),
                contentAlignment = Alignment.Center,
            ) { MochiGlyphs.Check(color) }
        }
        if (item.icon != null) {
            Box(
                Modifier.offset(x = l + m.ImageBox / 2 + m.ImageOffset - m.Inset - IconSize / 2).size(IconSize),
                contentAlignment = Alignment.Center,
            ) { item.icon(color) }
        }
        val start = if (icons) l + m.ImageGap + m.ImageBox + m.ImageOffset else l
        ItemLabel(item.label, color, Modifier.padding(start = start - m.Inset, end = if (item.opensLevel) 22.dp else 0.dp))
        if (item.opensLevel) {
            Box(Modifier.align(Alignment.CenterEnd)) { MochiGlyphs.Chevron(color.copy(alpha = 0.6f), size = 13.dp) }
        }
    }
}

@Composable
internal fun SubmenuHeaderRow(
    item: MochiItem,
    style: MochiStyle,
    modifier: Modifier = Modifier,
    color: Color = if (item.destructive) style.destructiveColor else style.onPanelColor,
    arrowProgress: () -> Float = { 1f },
    leadingIconColumn: Boolean = false,
) {
    val rotation = remember(arrowProgress) { { 90f * arrowProgress().coerceIn(0f, 1f) } }
    val chevronTint = color.copy(alpha = 0.6f)
    if (style.liquid) {
        val m = LiquidMenu
        val l = m.Padding
        Box(modifier.padding(end = m.Padding - m.Inset), contentAlignment = Alignment.CenterStart) {
            if (item.icon != null) {
                Box(
                    Modifier.offset(x = l + m.ImageBox / 2 + m.ImageOffset - m.Inset - IconSize / 2).size(IconSize),
                    contentAlignment = Alignment.Center,
                ) { item.icon(color) }
            }
            val start = if (leadingIconColumn || item.icon != null) l + m.ImageGap + m.ImageBox + m.ImageOffset else l
            ItemLabel(item.label, color, Modifier.padding(start = start - m.Inset, end = 22.dp))
            Box(Modifier.align(Alignment.CenterEnd)) {
                MochiGlyphs.Chevron(chevronTint, size = 13.dp, rotation = rotation)
            }
        }
        return
    }
    val ios = style.itemLayout == MochiItemLayout.Ios
    Row(
        modifier.padding(start = if (ios) 12.dp else 16.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (ios) {
            ItemLabel(item.label, color, Modifier.weight(1f))
            if (item.icon != null) {
                Spacer(Modifier.width(10.dp))
                Box(Modifier.size(IconSize), contentAlignment = Alignment.Center) { item.icon(color) }
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(ChevronSlotSize), contentAlignment = Alignment.Center) {
                    MochiGlyphs.Chevron(chevronTint, size = 13.dp, rotation = rotation)
                }
            } else {
                Spacer(Modifier.width(10.dp))
                Box(Modifier.size(IconSize), contentAlignment = Alignment.Center) {
                    MochiGlyphs.Chevron(chevronTint, size = 13.dp, rotation = rotation)
                }
            }
        } else {
            if (leadingIconColumn || item.icon != null) {
                Box(Modifier.size(IconSize), contentAlignment = Alignment.Center) {
                    item.icon?.invoke(color)
                }
                Spacer(Modifier.width(12.dp))
            }
            ItemLabel(item.label, color, Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Box(Modifier.size(CheckSize), contentAlignment = Alignment.Center) {
                MochiGlyphs.Chevron(chevronTint, size = 13.dp, rotation = rotation)
            }
        }
    }
}

private val CheckSize = 20.dp
private val IconSize = 22.dp
private val ChevronSlotSize = 16.dp

@Composable
private fun ItemLabel(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        color = color,
        style = MochiTheme.textStyles.bodyLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        minFontScale = 0.85f,
        modifier = modifier,
    )
}
