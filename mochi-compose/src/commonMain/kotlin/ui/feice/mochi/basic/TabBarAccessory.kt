// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.glow.MochiGlowState
import ui.feice.mochi.effect.glow.mochiPressGlow
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.effect.metaball.MochiMetaballShadow
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiString
import ui.feice.mochi.utils.PlatformBackdropRaster
import ui.feice.mochi.utils.smoothstep
import ui.feice.mochi.utils.stringResource

/**
 * 胶囊底板：柔和投影 + 底色。
 * 动态伸缩帧直接绘制（零离屏 FBO 重建），尺寸连续两帧稳定后烘焙到单层离屏缓存，
 * 后续标签切换、页面滚动与仅位置平移帧直接合成缓存纹理，省去每帧重复计算双层高斯阴影着色器。
 */
private fun Modifier.capsulePlate(color: Color, shadow: Color, resolvedShadow: MochiMetaballShadow): Modifier =
    this then CapsulePlateElement(color, shadow, resolvedShadow)

private data class CapsulePlateElement(val color: Color, val shadow: Color, val resolvedShadow: MochiMetaballShadow) :
    ModifierNodeElement<CapsulePlateNode>() {
    override fun create(): CapsulePlateNode = CapsulePlateNode(color, shadow, resolvedShadow)

    override fun update(node: CapsulePlateNode) {
        if (node.color != color || node.shadow != shadow || node.resolvedShadow != resolvedShadow) {
            node.color = color
            node.shadow = shadow
            node.resolvedShadow = resolvedShadow
            node.invalidateCache()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "capsulePlate"
    }
}

private class CapsulePlateNode(var color: Color, var shadow: Color, var resolvedShadow: MochiMetaballShadow) :
    Modifier.Node(),
    DrawModifierNode {
    private val pathCache = G2PathCache()
    private var layer: GraphicsLayer? = null
    private var plateRaster: PlatformBackdropRaster? = null
    private var hasBakedRaster = false
    private var bakedLayerW = 0f
    private var bakedLayerH = 0f
    private var prevW = Float.NaN
    private var prevH = Float.NaN
    private var bakedW = Float.NaN
    private var bakedH = Float.NaN
    private var bakedDensity = Float.NaN
    private var bakedDir: LayoutDirection? = null
    private var bakedPadL = 0
    private var bakedPadT = 0
    private var bakedValid = false
    private var cachedSafeDensity: Density = Density(1f, 1f)

    private fun obtainSafeDensity(d: Float, fs: Float): Density {
        val cur = cachedSafeDensity
        if (cur.density == d && cur.fontScale == fs) return cur
        return Density(d, fs).also { cachedSafeDensity = it }
    }

    fun invalidateCache() {
        bakedValid = false
        hasBakedRaster = false
        prevW = Float.NaN
        prevH = Float.NaN
        if (isAttached) invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) {
            drawContent()
            return
        }
        if (bakedValid && w == bakedW && h == bakedH && density == bakedDensity && layoutDirection == bakedDir) {
            val cached = layer
            if (cached != null) {
                translate(-bakedPadL.toFloat(), -bakedPadT.toFloat()) {
                    if (!hasBakedRaster || plateRaster?.draw(this, bakedLayerW, bakedLayerH) != true) {
                        drawLayer(cached)
                    }
                }
                drawContent()
                return
            }
        }
        val sizeStable = w == prevW && h == prevH
        prevW = w
        prevH = h
        if (!sizeStable) {
            bakedValid = false
            hasBakedRaster = false
            val rect = size.toRect()
            val radius = size.minDimension / 2f
            val p = pathCache.get(rect, radius, 1f)
            drawMochiShadow(rect, radius, resolvedShadow, shadow, opaqueInterior = color.alpha >= 1f)
            drawPath(p, color)
            drawContent()
            return
        }

        val maxInset = (min(w, h) / 2f - 0.5f).coerceAtLeast(0f)
        val inset = resolvedShadow.ambientInset.coerceIn(0f, maxInset)
        val aReach = max(resolvedShadow.ambientSigma, 0.5f) * 3f
        val kReach = max(resolvedShadow.keySigma, 0.5f) * 3f
        val sideReach = max(aReach - inset, kReach).coerceAtLeast(0f)
        val topReach = max(0f, max(aReach - inset - resolvedShadow.ambientOffset, kReach - resolvedShadow.keyOffset))
        val bottomReach = max(0f, max(aReach - inset + resolvedShadow.ambientOffset, kReach + resolvedShadow.keyOffset))
        val padL = ceil(sideReach).toInt() + 4
        val padT = ceil(topReach).toInt() + 4
        val padB = ceil(bottomReach).toInt() + 4
        val layerW = ceil(w).toInt() + padL * 2
        val layerH = ceil(h).toInt() + padT + padB

        val target = layer ?: requireGraphicsContext().createGraphicsLayer().also {
            it.compositingStrategy = CompositingStrategy.Offscreen
            layer = it
        }
        val safeDensity = obtainSafeDensity(density, fontScale)
        target.record(safeDensity, layoutDirection, IntSize(layerW, layerH)) {
            val localRect = Rect(padL.toFloat(), padT.toFloat(), padL + w, padT + h)
            val radius = min(w, h) / 2f
            val p = pathCache.get(localRect, radius, 1f)
            drawMochiShadow(localRect, radius, resolvedShadow, shadow, opaqueInterior = color.alpha >= 1f)
            drawPath(p, color)
        }
        val raster = plateRaster ?: PlatformBackdropRaster().also { plateRaster = it }
        hasBakedRaster = raster.record(this, target, layerW, layerH)
        bakedLayerW = layerW.toFloat()
        bakedLayerH = layerH.toFloat()
        bakedW = w
        bakedH = h
        bakedDensity = density
        bakedDir = layoutDirection
        bakedPadL = padL
        bakedPadT = padT
        bakedValid = true

        translate(-padL.toFloat(), -padT.toFloat()) {
            if (!hasBakedRaster || raster.draw(this, bakedLayerW, bakedLayerH) != true) {
                drawLayer(target)
            }
        }
        drawContent()
    }

    override fun onDetach() {
        bakedValid = false
        hasBakedRaster = false
        prevW = Float.NaN
        prevH = Float.NaN
        plateRaster?.release()
        plateRaster = null
        layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        layer = null
    }
}

/** 纯色标签栏的胶囊底板：柔和投影 + 底色 */
@Composable
internal fun solidPlate(colors: MochiTabBarColors, dark: Boolean): TabBarPlate {
    val level = MochiTheme.shadows.raised
    val density = LocalDensity.current
    val resolvedShadow = remember(level, density, dark) { level.resolve(density, dark) }
    return remember(colors.container, colors.shadow, resolvedShadow) {
        TabBarPlate(Modifier.capsulePlate(colors.container, colors.shadow, resolvedShadow))
    }
}

/**
 * 附件条、搜索框的底板：纯色标签栏是 [modifier] 画的投影 + 底色；玻璃标签栏是 [under] 画在内容下面的一块玻璃
 * （玻璃的外阴影、亮边在胶囊外面，不能和内容一起被胶囊裁掉）
 */
internal class TabBarPlate(val modifier: Modifier = Modifier, val under: (@Composable BoxScope.() -> Unit)? = null)

/** 标签栏上方的附件条；收起时挪到小圆右边同一行（位置由 [rect] 给），内容按 [inline] 模糊替换成紧凑版 */
@Composable
internal fun TabBarAccessory(
    rect: () -> Rect,
    alpha: () -> Float,
    inline: Boolean,
    blocked: Boolean,
    colors: MochiTabBarColors,
    plate: TabBarPlate,
    content: @Composable (inline: Boolean) -> Unit,
) {
    val glow = rememberMochiGlowState()
    val currentAlphaState = rememberUpdatedState(alpha)
    val translucent by remember { derivedStateOf { currentAlphaState.value() < 0.999f } }
    val alphaModifier = remember {
        Modifier.graphicsLayer { this.alpha = currentAlphaState.value() }
    }
    Box(
        Modifier
            .placedAt(rect)
            .then(if (translucent) alphaModifier else Modifier)
            .mochiPressDeform()
            .then(plate.modifier),
    ) {
        plate.under?.invoke(this)
        AccessoryContent(blocked, colors, glow, inline, content)
    }
}

private val BlockedPointerModifier: Modifier = Modifier.pointerInput(Unit) {
    awaitEachGesture { awaitFirstDown(pass = PointerEventPass.Initial).consume() }
}

@Composable
private fun BoxScope.AccessoryContent(
    blocked: Boolean,
    colors: MochiTabBarColors,
    glow: MochiGlowState,
    inline: Boolean,
    content: @Composable (inline: Boolean) -> Unit,
) {
    Box(
        Modifier
            .matchParentSize()
            .mochiPressGlow(glow, MochiCapsule)
            // 搜索时附件条淡出，期间不响应点击
            .then(if (blocked) BlockedPointerModifier else Modifier)
            .clip(CircleShape),
        contentAlignment = Alignment.CenterStart,
    ) {
        CompositionLocalProvider(LocalContentColor provides colors.selectedContent) {
            MochiBlurCrossfade(inline, Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) { content(it) }
        }
    }
}

/** 标签栏右边的搜索圆钮：点开后（位置由 [rect] 给）展开成搜索框，输入框随 [progress] 淡入并自动聚焦 */
@Composable
internal fun TabBarSearchField(
    search: MochiTabBarSearch,
    rect: () -> Rect,
    progress: () -> Float,
    height: Dp,
    colors: MochiTabBarColors,
    plate: TabBarPlate,
) {
    val glow = rememberMochiGlowState()
    val requester = remember { FocusRequester() }
    val focus = LocalFocusManager.current
    // 只在从搜索中退出时清焦点（第一次组合不动别处的焦点）
    val wasActive = remember { booleanArrayOf(search.active) }
    LaunchedEffect(search.active) {
        if (search.active) {
            requester.requestFocus()
        } else if (wasActive[0]) {
            focus.clearFocus()
        }
        wasActive[0] = search.active
    }
    Box(Modifier.placedAt(rect).mochiPressDeform().then(plate.modifier)) {
        plate.under?.invoke(this)
        SearchContent(search, progress, height, colors, glow, requester)
    }
}

@Composable
private fun BoxScope.SearchContent(
    search: MochiTabBarSearch,
    progress: () -> Float,
    height: Dp,
    colors: MochiTabBarColors,
    glow: MochiGlowState,
    requester: FocusRequester,
) {
    val cs = MochiTheme.colorScheme
    val placeholder = search.customPlaceholder ?: stringResource(MochiString.Search)
    val currentSearchState = rememberUpdatedState(search)
    val currentProgressState = rememberUpdatedState(progress)
    val showInput by remember(search.active) { derivedStateOf { search.active || currentProgressState.value() > 0.01f } }
    val fadingInput by remember { derivedStateOf { currentProgressState.value() < 0.999f } }
    val interactionSource = remember { MutableInteractionSource() }
    val onSearchBoxClick: () -> Unit = remember(requester) {
        {
            val cur = currentSearchState.value
            if (cur.active) {
                requester.requestFocus()
            } else {
                cur.onActiveChange(true)
            }
        }
    }
    val semanticsModifier = remember(placeholder) {
        Modifier.semantics { contentDescription = placeholder }
    }
    Box(
        Modifier
            .matchParentSize()
            .mochiPressGlow(glow, MochiCapsule)
            .clip(CircleShape)
            .clickable(interactionSource, indication = null, onClick = onSearchBoxClick)
            .then(semanticsModifier),
        contentAlignment = Alignment.CenterStart,
    ) {
        // 放大镜所在的格子和圆钮一样大：没展开时它就在圆心，展开后留在左端（和胶囊圆头同心）
        Row(Modifier.wrapContentWidth(Alignment.Start, unbounded = true).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(height), contentAlignment = Alignment.Center) {
                val icon = search.icon
                if (icon != null) icon(colors.content) else MagnifierGlyph(colors.content, glyphSize = 22.dp)
            }
        }
        if (showInput) {
            val bodyLarge = MochiTheme.textStyles.bodyLarge
            val inputStyle = remember(bodyLarge, cs.onSurface) { bodyLarge.copy(color = cs.onSurface) }
            val cursorBrush = remember(cs.primary) { SolidColor(cs.primary) }
            val keyboardActions = remember {
                KeyboardActions(onSearch = {
                    val cur = currentSearchState.value
                    cur.onSearch(cur.query)
                })
            }
            val fadingModifier = remember {
                Modifier.graphicsLayer { alpha = smoothstep(0.35f, 1f, currentProgressState.value()) }
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(start = height - 8.dp, end = 20.dp)
                    .then(if (fadingInput) fadingModifier else Modifier),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (search.query.isEmpty()) {
                    Text(
                        placeholder,
                        style = bodyLarge,
                        color = colors.content,
                        maxLines = 1,
                    )
                }
                BasicTextField(
                    value = search.query,
                    onValueChange = search.onQueryChange,
                    enabled = search.active,
                    singleLine = true,
                    textStyle = inputStyle,
                    cursorBrush = cursorBrush,
                    keyboardOptions = TabBarSearchKeyboardOptions,
                    keyboardActions = keyboardActions,
                    modifier = Modifier.fillMaxWidth().focusRequester(requester),
                )
            }
        }
    }
}

private val TabBarSearchKeyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
