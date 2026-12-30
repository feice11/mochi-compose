// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.platform

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitViewController
import androidx.compose.ui.window.ComposeUIViewController
import kotlin.math.abs
import kotlin.math.ceil
import kotlinx.cinterop.useContents
import kotlinx.coroutines.channels.Channel
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSProcessInfo
import platform.QuartzCore.CATransaction
import platform.UIKit.UIColor
import platform.UIKit.UICornerConfiguration
import platform.UIKit.UICornerRadius
import platform.UIKit.UIGlassEffect
import platform.UIKit.UIGlassEffectStyle
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIView
import platform.UIKit.UIViewAutoresizingFlexibleHeight
import platform.UIKit.UIViewAutoresizingFlexibleWidth
import platform.UIKit.UIViewController
import platform.UIKit.UIVisualEffectView
import platform.UIKit.addChildViewController
import platform.UIKit.cornerConfiguration
import platform.UIKit.didMoveToParentViewController
import ui.feice.mochi.effect.glass.LocalSystemGlassHost
import ui.feice.mochi.effect.glass.SystemGlassHost
import ui.feice.mochi.effect.glass.SystemGlassSpec

/** 系统液态玻璃从 iOS 26 开始提供。 */
internal val hasSystemGlass: Boolean = NSProcessInfo.processInfo.operatingSystemVersion.useContents { majorVersion } >= 26

/**
 * 让 [content] 里的顶栏、底栏使用系统玻璃和系统模糊。从下往上是：页面、系统模糊、系统玻璃、玻璃上的图标文字。
 * 上面三层不接收触摸，手势都由页面处理。
 */
@Composable
internal fun SystemGlassPage(content: @Composable () -> Unit) {
    if (!hasSystemGlass) {
        content()
        return
    }
    val layers = remember { GlassLayers() }
    layers.density = LocalDensity.current.density
    layers.privateBlur = LocalMochiPrivateGradientBlur.current
    LaunchedEffect(layers) { layers.follow() }
    Box(
        Modifier.fillMaxSize().pointerInput(layers) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial)
                    layers.wake()
                }
            }
        },
    ) {
        CompositionLocalProvider(LocalSystemGlassHost provides layers) { content() }
        UIKitViewController(
            factory = { layers.controller },
            modifier = Modifier.fillMaxSize(),
            properties = UIKitInteropProperties(interactionMode = null, placedAsOverlay = true),
        )
    }
}

private class GlassLayers : SystemGlassHost {
    var density = 1f
    var privateBlur = false

    private val edges = LinkedHashMap<Any, Edge>()
    private val glasses = ArrayList<Glass>()
    private val regions = ArrayList<IosRegion>()
    private val wakeups = Channel<Unit>(Channel.CONFLATED)
    private var idleFrames = 0
    private var tick by mutableIntStateOf(0)

    private val blurRoot = passive()
    private val glassRoot = passive()

    val controller: UIViewController by lazy {
        val host = UIViewController(nibName = null, bundle = null)
        host.view = passive()
        val top = ComposeUIViewController(configure = { opaque = false }) {
            Box(
                Modifier.fillMaxSize().drawBehind {
                    tick
                    regions.forEach { region ->
                        val alpha = region.alpha().coerceIn(0f, 1f)
                        if (region.recorded && region.attached && alpha > 0.001f && !region.layer.isReleased) {
                            region.layer.alpha = alpha
                            translate(region.offset.x, region.offset.y) { drawLayer(region.layer) }
                        }
                    }
                },
            )
        }
        host.addChildViewController(top)
        listOf(blurRoot, glassRoot, top.view).forEach {
            it.setFrame(host.view.bounds)
            it.autoresizingMask = UIViewAutoresizingFlexibleWidth or UIViewAutoresizingFlexibleHeight
            it.userInteractionEnabled = false
            host.view.addSubview(it)
        }
        top.view.backgroundColor = UIColor.clearColor
        top.didMoveToParentViewController(host)
        host
    }

    /** 页面有变化时开始逐帧对齐，静止一会儿后停下，不让屏幕一直刷新。 */
    fun wake() {
        idleFrames = 0
        wakeups.trySend(Unit)
    }

    suspend fun follow() {
        while (true) {
            wakeups.receive()
            while (idleFrames < IdleFrames) {
                withFrameNanos {}
                idleFrames++
                sync()
            }
        }
    }

    private fun sync() {
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        regions.forEach { it.locate() }
        edges.values.forEach { it.apply(density) }
        glasses.forEach { it.apply(density) }
        CATransaction.commit()
        tick++
    }

    @Composable
    override fun rememberRegion(alpha: () -> Float): SystemGlassHost.Region {
        val layer = rememberGraphicsLayer()
        val currentAlpha by rememberUpdatedState(alpha)
        val region = remember(layer) { IosRegion(this, layer) { currentAlpha() } }
        DisposableEffect(region) {
            regions += region
            wake()
            onDispose {
                regions -= region
                wake()
            }
        }
        return region
    }

    fun add(glass: Glass) {
        glasses += glass
        glassRoot.addSubview(glass.view)
        wake()
    }

    fun remove(glass: Glass) {
        glasses -= glass
        glass.view.removeFromSuperview()
        wake()
    }

    override fun edge(owner: Any, coordinates: LayoutCoordinates?, height: Float, alpha: () -> Float, gradient: Boolean, dark: Boolean) {
        val kind = when {
            !gradient -> BlurKind.Even
            privateBlur -> BlurKind.Private
            else -> BlurKind.Masked
        }
        val old = edges[owner]
        val edge = if (old != null && old.kind == kind) {
            old
        } else {
            old?.view?.removeFromSuperview()
            Edge(kind).also {
                edges[owner] = it
                blurRoot.addSubview(it.view)
            }
        }
        edge.coordinates = coordinates
        edge.height = height
        edge.alpha = alpha
        edge.view.overrideUserInterfaceStyle = interfaceStyle(dark)
        wake()
    }

    override fun removeEdge(owner: Any) {
        edges.remove(owner)?.view?.removeFromSuperview()
    }
}

private class IosRegion(private val host: GlassLayers, val layer: GraphicsLayer, val alpha: () -> Float) : SystemGlassHost.Region {
    var recorded = false
        private set
    var offset = Offset.Zero
        private set
    private var coordinates: LayoutCoordinates? = null

    val attached: Boolean get() = coordinates?.isAttached == true

    override val modifier: Modifier = Modifier
        .onPlaced {
            coordinates = it
            host.wake()
        }
        .drawWithContent {
            layer.record(size = IntSize(ceil(size.width).toInt(), ceil(size.height).toInt())) { this@drawWithContent.drawContent() }
            recorded = true
            host.wake()
        }

    fun locate() {
        coordinates?.takeIf { it.isAttached }?.let { offset = it.localToRoot(Offset.Zero) }
    }

    @Composable
    override fun Glass(spec: SystemGlassSpec, modifier: Modifier, contentAlignment: Alignment, content: @Composable BoxScope.() -> Unit) {
        val glass = remember { Glass() }
        SideEffect {
            glass.spec = spec
            glass.regionAlpha = alpha
            host.wake()
        }
        DisposableEffect(glass) {
            host.add(glass)
            onDispose { host.remove(glass) }
        }
        Box(
            modifier.onPlaced {
                glass.coordinates = it
                host.wake()
            },
            contentAlignment = contentAlignment,
            content = content,
        )
    }
}

private class Glass {
    val view = UIVisualEffectView(effect = null).apply { userInteractionEnabled = false }
    var coordinates: LayoutCoordinates? = null
    var spec: SystemGlassSpec? = null
    var regionAlpha: () -> Float = { 1f }

    private var shownTint: Color? = null
    private var shownDark: Boolean? = null
    private var shownRadius = Float.NaN
    private var visible = false

    fun apply(density: Float) {
        val spec = spec ?: return
        val place = coordinates?.takeIf { it.isAttached }
        val rect = place?.let { spec.bounds(it.size.width.toFloat(), it.size.height.toFloat()) }
        val show = rect != null && rect.width > 1f && rect.height > 1f && spec.alpha() * regionAlpha() > 0.5f
        if (show != visible || (show && shownTint != spec.glass.tint)) {
            visible = show
            shownTint = spec.glass.tint
            // 系统玻璃不能半透明，出现和消失靠换掉效果本身
            view.effect = if (show) glassEffect(spec.glass.tint) else null
        }
        if (rect == null || place == null || !show) return
        if (shownDark != spec.dark) {
            shownDark = spec.dark
            view.overrideUserInterfaceStyle = interfaceStyle(spec.dark)
        }
        val topLeft = place.localToRoot(rect.topLeft)
        val bottomRight = place.localToRoot(rect.bottomRight)
        val center = (topLeft + bottomRight) / 2f
        val width = (bottomRight.x - topLeft.x) * spec.scaleX()
        val height = (bottomRight.y - topLeft.y) * spec.scaleY()
        view.setFrame(points(Rect(center.x - width / 2, center.y - height / 2, center.x + width / 2, center.y + height / 2), density))
        val half = minOf(width, height) / 2
        val radius = (spec.radius() ?: half).coerceAtMost(half)
        val target = if (radius >= half - 0.5f) -1f else radius
        if (shownRadius.isNaN() || abs(target - shownRadius) > 0.25f) {
            shownRadius = target
            view.setCornerConfiguration(
                if (target < 0f) {
                    UICornerConfiguration.capsuleConfiguration()
                } else {
                    UICornerConfiguration.configurationWithUniformRadius(UICornerRadius.fixedRadius((radius / density).toDouble()))
                },
            )
        }
    }
}

private enum class BlurKind { Even, Masked, Private }

private class Edge(val kind: BlurKind) {
    val view: UIView = when (kind) {
        BlurKind.Even -> evenBlurView()
        BlurKind.Masked -> MaskedBlurView()
        BlurKind.Private -> variableBlurView(PrivateBlurRadius) ?: MaskedBlurView()
    }.apply { userInteractionEnabled = false }
    var coordinates: LayoutCoordinates? = null
    var height = 0f
    var alpha: () -> Float = { 0f }

    fun apply(density: Float) {
        val place = coordinates?.takeIf { it.isAttached }
        val shown = if (place == null) 0f else alpha()
        view.alpha = shown.toDouble()
        view.hidden = shown < 0.01f
        if (place == null || shown < 0.01f) return
        val topLeft = place.localToRoot(Offset.Zero)
        // 渐变要越过顶栏下沿再淡完，不在下沿齐齐切断
        val reach = if (kind == BlurKind.Even) height else height + GradientReach * density
        view.setFrame(points(Rect(topLeft.x, topLeft.y, topLeft.x + place.size.width, topLeft.y + reach), density))
    }
}

private fun glassEffect(tint: Color?): UIGlassEffect =
    UIGlassEffect.effectWithStyle(UIGlassEffectStyle.UIGlassEffectStyleRegular).apply {
        if (tint != null) {
            setTintColor(
                UIColor(red = tint.red.toDouble(), green = tint.green.toDouble(), blue = tint.blue.toDouble(), alpha = tint.alpha.toDouble()),
            )
        }
    }

private fun interfaceStyle(dark: Boolean) =
    if (dark) UIUserInterfaceStyle.UIUserInterfaceStyleDark else UIUserInterfaceStyle.UIUserInterfaceStyleLight

private fun points(rect: Rect, density: Float) = CGRectMake(
    (rect.left / density).toDouble(),
    (rect.top / density).toDouble(),
    (rect.width / density).toDouble(),
    (rect.height / density).toDouble(),
)

private fun passive(): UIView = UIView(frame = CGRectMake(0.0, 0.0, 100.0, 100.0)).apply {
    backgroundColor = UIColor.clearColor
    userInteractionEnabled = false
}

/** 静止多少帧后停止逐帧对齐，约半秒到一秒，够按压和切换标签的动画走完。 */
private const val IdleFrames = 60
private const val PrivateBlurRadius = 18.0
private const val GradientReach = 16f
