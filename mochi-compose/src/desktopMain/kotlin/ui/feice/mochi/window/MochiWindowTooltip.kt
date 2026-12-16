// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // 桌面窗口内部共享悬停提示热切换计时器

package ui.feice.mochi.window

import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import java.awt.Component
import java.awt.Container
import java.util.IdentityHashMap
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import org.jetbrains.skiko.SkiaLayer
import ui.feice.mochi.basic.MochiTooltipDefaults
import ui.feice.mochi.basic.Text
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.shape.mochiBorder
import ui.feice.mochi.theme.MochiTheme

internal const val DesktopTooltipDelayMs = 420L
private const val DesktopTooltipWarmWindowMs = 600L
private const val DesktopTooltipWarmDelayMs = 80L
private val DesktopTooltipCorner = 10.dp
private val MaxAutoIconButtonSize = 84.dp

@Stable
internal class DesktopTooltipCoordinator {
    var lastShownExitTimeMs by mutableLongStateOf(0L)
    var explicitHoverCount by mutableIntStateOf(0)

    fun nextDelayMs(): Long {
        val now = System.currentTimeMillis()
        return if (now - lastShownExitTimeMs <= DesktopTooltipWarmWindowMs) {
            DesktopTooltipWarmDelayMs
        } else {
            DesktopTooltipDelayMs
        }
    }
}

internal val LocalDesktopTooltipCoordinator = androidx.compose.runtime.staticCompositionLocalOf {
    DesktopTooltipCoordinator()
}

/**
 * 窗口控件的延时悬停提示气泡：采用非聚焦 Popup，不打断红绿灯整组悬停状态。
 */
@Composable
internal fun MochiWindowControlTooltip(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    content: @Composable (MutableInteractionSource) -> Unit,
) {
    val coordinator = LocalDesktopTooltipCoordinator.current
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    var anchorRect by remember { mutableStateOf(IntRect.Zero) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(hovered, pressed, enabled, text) {
        if (hovered && !pressed && enabled && text.isNotBlank()) {
            coordinator.explicitHoverCount++
            try {
                delay(coordinator.nextDelayMs())
                visible = true
            } finally {
                coordinator.explicitHoverCount = (coordinator.explicitHoverCount - 1).coerceAtLeast(0)
                if (visible) {
                    coordinator.lastShownExitTimeMs = System.currentTimeMillis()
                }
            }
        } else {
            if (visible) {
                coordinator.lastShownExitTimeMs = System.currentTimeMillis()
            }
            visible = false
        }
    }

    Box(
        modifier
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    val pos = coords.positionInWindow()
                    val x = pos.x.roundToInt()
                    val y = pos.y.roundToInt()
                    anchorRect = IntRect(x, y, x + coords.size.width, y + coords.size.height)
                }
            }
            .hoverable(interactionSource),
    ) {
        content(interactionSource)
        if (visible && text.isNotBlank() && anchorRect.width > 0) {
            DesktopTooltipBubblePopup(text = text, targetBounds = anchorRect)
        }
    }
}

/**
 * 桌面根级纯图标按钮悬停提示宿主：不拦截任何指针事件，指针静止满延时后自动查找当前悬停位置的纯图标按钮
 * （含无障碍 `contentDescription` 且不含可见 `Text` 的紧凑可点击节点），弹出 Mochi 材质提示小气泡。
 */
@Composable
internal fun MochiDesktopIconTooltipHost(window: ComposeWindow?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val coordinator = remember { DesktopTooltipCoordinator() }
    val density = LocalDensity.current
    val maxBtnPx = with(density) { MaxAutoIconButtonSize.toPx() }
    val tracker = remember { AutoTooltipPointerTracker() }

    var activeTooltip by remember { mutableStateOf<Pair<String, IntRect>?>(null) }

    LaunchedEffect(window, tracker.moveRevision, tracker.pointerInside, tracker.suppressRevision, coordinator.explicitHoverCount) {
        if (window == null || !tracker.pointerInside || coordinator.explicitHoverCount > 0) {
            activeTooltip = null
            return@LaunchedEffect
        }
        val pos = tracker.lastPosition
        // 若指针仍在当前已展示按钮的矩形内，保持气泡不闪烁
        val current = activeTooltip
        if (current != null && current.second.contains(IntOffset(pos.x.roundToInt(), pos.y.roundToInt()))) {
            return@LaunchedEffect
        }
        activeTooltip = null
        val revAtStart = tracker.suppressRevision
        delay(coordinator.nextDelayMs())
        if (!tracker.pointerInside || tracker.suppressRevision != revAtStart || coordinator.explicitHoverCount > 0) {
            return@LaunchedEffect
        }
        val hit = findHoveredIconButtonTooltip(window, tracker.lastPosition, maxBtnPx)
        activeTooltip = hit
        if (hit != null) {
            coordinator.lastShownExitTimeMs = System.currentTimeMillis()
        }
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalDesktopTooltipCoordinator provides coordinator) {
        Box(modifier.then(AutoTooltipPointerElement(tracker))) {
            content()
            val tip = activeTooltip
            if (tip != null && coordinator.explicitHoverCount == 0) {
                DesktopTooltipBubblePopup(text = tip.first, targetBounds = tip.second)
            }
        }
    }
}

@Composable
internal fun DesktopTooltipBubblePopup(text: String, targetBounds: IntRect) {
    val density = LocalDensity.current
    val gapPx = with(density) { MochiTooltipDefaults.Gap.roundToPx() }
    val marginPx = with(density) { MochiTooltipDefaults.WindowMargin.roundToPx() }
    val provider = remember(targetBounds, gapPx, marginPx) {
        FixedRectTooltipPositionProvider(targetBounds, gapPx, marginPx)
    }
    val cs = MochiTheme.colorScheme
    val shape = remember { MochiRoundedRectangle(DesktopTooltipCorner) }
    val containerColor = if (cs.isDark) {
        cs.surfaceContainerHighest.copy(alpha = 0.95f)
    } else {
        cs.surfaceContainerLowest.copy(alpha = 0.96f)
    }
    val borderColor = cs.outlineVariant.copy(alpha = if (cs.isDark) 0.48f else 0.55f)

    Popup(
        popupPositionProvider = provider,
        properties = PopupProperties(
            focusable = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            clippingEnabled = false,
            usePlatformInsets = false,
        ),
    ) {
        Box(
            Modifier
                .shadow(elevation = 6.dp, shape = shape, clip = false)
                .background(containerColor, shape)
                .mochiBorder(0.75.dp, borderColor, shape)
                .widthIn(max = MochiTooltipDefaults.MaxWidth)
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Text(
                text = text,
                color = cs.onSurface,
                style = MochiTheme.textStyles.footnote,
                maxLines = 2,
            )
        }
    }
}

private class FixedRectTooltipPositionProvider(private val target: IntRect, private val gap: Int, private val margin: Int) :
    PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val rawX = target.center.x - popupContentSize.width / 2
        val below = target.bottom + gap
        val above = target.top - gap - popupContentSize.height
        val y = if (below + popupContentSize.height + margin <= windowSize.height || above < margin) {
            below
        } else {
            above
        }
        val maxX = (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin)
        val maxY = (windowSize.height - popupContentSize.height - margin).coerceAtLeast(margin)
        return IntOffset(
            x = rawX.coerceIn(margin.coerceAtMost(maxX), maxX),
            y = y.coerceIn(margin.coerceAtMost(maxY), maxY),
        )
    }
}

@Stable
private class AutoTooltipPointerTracker {
    var lastPosition by mutableStateOf(Offset.Zero)
    var pointerInside by mutableStateOf(false)
    var moveRevision by mutableLongStateOf(0L)
    var suppressRevision by mutableLongStateOf(0L)
}

private data class AutoTooltipPointerElement(val tracker: AutoTooltipPointerTracker) : ModifierNodeElement<AutoTooltipPointerNode>() {
    override fun create(): AutoTooltipPointerNode = AutoTooltipPointerNode(tracker)

    override fun update(node: AutoTooltipPointerNode) {
        node.tracker = tracker
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "autoTooltipPointer"
    }
}

private class AutoTooltipPointerNode(var tracker: AutoTooltipPointerTracker) :
    Modifier.Node(),
    PointerInputModifierNode {
    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (pass != PointerEventPass.Final) return
        val change = pointerEvent.changes.firstOrNull() ?: return
        when (pointerEvent.type) {
            PointerEventType.Move, PointerEventType.Enter -> {
                val pos = change.position
                val moved = (pos - tracker.lastPosition).getDistanceSquared() > 4f
                tracker.lastPosition = pos
                tracker.pointerInside = true
                if (moved) tracker.moveRevision++
            }

            PointerEventType.Exit -> {
                tracker.pointerInside = false
                tracker.suppressRevision++
            }

            PointerEventType.Press, PointerEventType.Scroll -> {
                tracker.suppressRevision++
            }
        }
    }

    override fun onCancelPointerInput() {
        tracker.pointerInside = false
        tracker.suppressRevision++
    }
}

private fun findHoveredIconButtonTooltip(window: ComposeWindow, pos: Offset, maxButtonExtentPx: Float): Pair<String, IntRect>? {
    val owners = collectWindowSemanticsOwners(window.contentPane)
    var bestMatch: Pair<String, Rect>? = null
    var bestArea = Float.POSITIVE_INFINITY

    fun hasAnyTextInSubtree(node: SemanticsNode): Boolean {
        if (node.config.getOrNull(SemanticsProperties.Text)?.any { it.text.isNotBlank() } == true) return true
        if (node.config.getOrNull(SemanticsProperties.EditableText)?.text?.isNotBlank() == true) return true
        return node.children.any(::hasAnyTextInSubtree)
    }

    fun firstDescendantDescription(node: SemanticsNode): String? {
        node.config.getOrNull(SemanticsProperties.ContentDescription)
            ?.firstOrNull { it.isNotBlank() }
            ?.let { return it }
        for (child in node.children) {
            firstDescendantDescription(child)?.let { return it }
        }
        return null
    }

    fun inspect(node: SemanticsNode) {
        val bounds = node.boundsInWindow
        if (bounds.width > 4f && bounds.height > 4f && bounds.contains(pos)) {
            val isActionable = node.config.contains(SemanticsActions.OnClick) ||
                node.config.getOrNull(SemanticsProperties.Role) == Role.Button ||
                node.config.getOrNull(SemanticsProperties.Role) == Role.DropdownList
            if (
                isActionable &&
                bounds.width <= maxButtonExtentPx &&
                bounds.height <= maxButtonExtentPx &&
                !hasAnyTextInSubtree(node)
            ) {
                val desc = firstDescendantDescription(node)
                val area = bounds.width * bounds.height
                if (!desc.isNullOrBlank() && area < bestArea) {
                    bestArea = area
                    bestMatch = desc to bounds
                }
            }
        }
        for (child in node.children) {
            inspect(child)
        }
    }

    // 倒序遍历以优先命中顶层 Popup 浮层中的图标按钮
    for (owner in owners.asReversed()) {
        inspect(owner.unmergedRootSemanticsNode)
        if (bestMatch != null) break
    }
    return bestMatch?.let { (label, r) ->
        label to IntRect(r.left.roundToInt(), r.top.roundToInt(), r.right.roundToInt(), r.bottom.roundToInt())
    }
}

internal fun collectWindowSemanticsOwners(root: Component): List<SemanticsOwner> {
    val found = LinkedHashSet<SemanticsOwner>()
    val visited = IdentityHashMap<Any, Boolean>()

    fun skiaLayers(c: Component, out: MutableList<SkiaLayer> = mutableListOf()): List<SkiaLayer> {
        if (c is SkiaLayer) out += c
        if (c is Container) c.components.forEach { skiaLayers(it, out) }
        return out
    }

    fun walk(obj: Any?, depth: Int) {
        if (obj == null || depth > 10) return
        val clsName = obj.javaClass.name
        if (clsName.startsWith("java.lang.") || clsName.startsWith("sun.") || clsName.startsWith("javax.swing.plaf")) return
        if (visited.put(obj, true) != null) return
        if (obj is SemanticsOwner) {
            found += obj
            return
        }
        val getter = obj.javaClass.methods.firstOrNull { it.name == "getSemanticsOwners" && it.parameterCount == 0 }
        if (getter != null) {
            runCatching {
                getter.isAccessible = true
                (getter.invoke(obj) as? Iterable<*>)?.filterIsInstance<SemanticsOwner>()?.let { found.addAll(it) }
            }
        }
        if (obj is Container) obj.components.forEach { walk(it, depth + 1) }
        if (obj is Iterable<*>) {
            obj.forEach { walk(it, depth + 1) }
            return
        }
        if (!clsName.startsWith("androidx.compose.") && !clsName.startsWith("org.jetbrains.skiko.")) return
        var cls: Class<*>? = obj.javaClass
        while (cls != null && cls != Any::class.java) {
            for (f in cls.declaredFields) {
                if (java.lang.reflect.Modifier.isStatic(f.modifiers)) continue
                runCatching {
                    f.isAccessible = true
                    walk(f.get(obj), depth + 1)
                }
            }
            cls = cls.superclass
        }
    }

    skiaLayers(root).forEach {
        walk(it, 0)
        walk(it.parent, 0)
    }
    return found.toList()
}
