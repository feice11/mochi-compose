// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")

package ui.feice.mochi.platform

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocal
import androidx.compose.runtime.CompositionLocalContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.ValueHolder
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.uikit.OnFocusBehavior
import androidx.compose.ui.viewinterop.UIKitInteropInteractionMode
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitViewController
import androidx.compose.ui.window.ComposeUIViewController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import platform.CoreGraphics.CGRectMake
import platform.UIKit.UIEdgeInsetsMake
import platform.UIKit.UIGestureRecognizer
import platform.UIKit.UIGestureRecognizerDelegateProtocol
import platform.UIKit.UINavigationController
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIView
import platform.UIKit.UIViewController
import platform.UIKit.UIViewControllerTransition
import platform.darwin.NSObject
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.navigation.LocalMochiPredictiveBack
import ui.feice.mochi.navigation.MochiNavEntry
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.SystemNavHost

/** 页面切换和左滑返回由系统导航完成，每页是一块独立的画面。 */
internal object IosNavHost : SystemNavHost {
    @Composable
    override fun Host(
        navigator: MochiNavigator,
        modifier: Modifier,
        onRemoved: (MochiNavEntry) -> Unit,
        page: @Composable (MochiNavEntry) -> Unit,
    ) {
        val scope = rememberCoroutineScope()
        val stack = remember(navigator) { NavStack(navigator, scope) }
        val outer = currentCompositionLocalContext
        val reduce = mochiReduceMotion()
        val swipe = LocalMochiPredictiveBack.current
        SideEffect {
            stack.outer = outer
            stack.page = page
            stack.onRemoved = onRemoved
            stack.animated = !reduce
            stack.swipeEnabled = swipe
        }
        LaunchedEffect(stack) {
            snapshotFlow { navigator.entries.filter { !it.closing } }.collect { stack.show(it) }
        }
        DisposableEffect(stack) { onDispose { stack.dispose() } }
        UIKitViewController(
            factory = { stack.controller },
            modifier = modifier.fillMaxSize(),
            properties = UIKitInteropProperties(interactionMode = UIKitInteropInteractionMode.NonCooperative),
        )
    }
}

private class NavStack(private val navigator: MochiNavigator, private val scope: CoroutineScope) {
    var outer: CompositionLocalContext? by mutableStateOf(null)
    var page: (@Composable (MochiNavEntry) -> Unit)? by mutableStateOf(null)
    var onRemoved: (MochiNavEntry) -> Unit = {}
    var animated = true
    var swipeEnabled = true

    val controller = UINavigationController(nibName = null, bundle = null)
    private val pages = LinkedHashMap<MochiNavEntry, UIViewController>()
    private var shown = emptyList<MochiNavEntry>()
    private val delegate = StackDelegate(this)
    private var zoomSource: UIView? = null

    init {
        controller.setNavigationBarHidden(true, animated = false)
        controller.delegate = delegate
        // 隐藏系统顶栏后系统会停用左滑返回，改由代理决定
        controller.interactivePopGestureRecognizer?.delegate = delegate
    }

    val canSwipeBack: Boolean get() = swipeEnabled && shown.size > 1 && navigator.canPop

    suspend fun show(target: List<MochiNavEntry>) {
        if (target == shown || target.isEmpty()) return
        target.forEach { it.settle() }
        val before = shown
        shown = target
        val moves = animated && before.isNotEmpty()
        when {
            target.size == before.size + 1 && target.subList(0, before.size) == before ->
                controller.pushViewController(controllerFor(target.last(), before.lastOrNull()), animated = moves)

            target.size < before.size && before.subList(0, target.size) == target ->
                controller.popToViewController(controllerFor(target.last(), null), animated = moves)

            else -> controller.setViewControllers(target.map { controllerFor(it, null) }, animated = moves)
        }
        if (!moves) clean()
    }

    /** 一次切换完成。用户左滑返回时，系统先换了页面，这里再通知页面列表。 */
    fun settled() {
        val count = controller.viewControllers.size
        zoomSource?.removeFromSuperview()
        zoomSource = null
        val swiped = shown.size - count
        if (swiped > 0 && count > 0) {
            val kept = shown.take(count)
            shown = kept
            repeat(swiped) { navigator.pop() }
            // 应用拦下了返回时，页面还在列表里，放回去
            val open = navigator.entries.filter { !it.closing }
            if (navigator.external == null && open != kept) scope.launch { show(open) }
        }
        clean()
    }

    private fun clean() {
        val live = shown.toSet()
        navigator.entries.filter { it.closing }.forEach {
            navigator.remove(it)
            onRemoved(it)
            navigator.onClosed()
        }
        pages.keys.filter { it !in live }.forEach { pages.remove(it) }
    }

    fun dispose() {
        controller.delegate = null
        controller.setViewControllers(emptyList<UIViewController>(), animated = false)
        pages.clear()
    }

    private fun controllerFor(entry: MochiNavEntry, from: MochiNavEntry?): UIViewController = pages.getOrPut(entry) {
        ComposeUIViewController(configure = { onFocusBehavior = OnFocusBehavior.DoNothing }) {
            val context = outer
            if (context != null) {
                WithOuterLocals(context) { SystemGlassPage { page?.invoke(entry) } }
            }
        }.also { created ->
            if (hasSystemGlass && entry.source != null && from != null) {
                created.setPreferredTransition(UIViewControllerTransition.zoomWithOptions(null, sourceViewProvider = { sourceView(entry, from) }))
            }
        }
    }

    /** 从卡片打开时，系统把这张卡片的画面放大成整页，返回时再缩回去。 */
    private fun sourceView(entry: MochiNavEntry, from: MochiNavEntry): UIView? {
        val source = entry.source?.let { navigator.source(it) } ?: return null
        val place = source.coords?.takeIf { it.isAttached } ?: return null
        val under = pages[from]?.view ?: return null
        val density = under.window?.screen?.scale ?: return null
        val origin = place.localToRoot(Offset.Zero)
        val rect = CGRectMake(origin.x / density, origin.y / density, place.size.width / density, place.size.height / density)
        val view = under.resizableSnapshotViewFromRect(rect, afterScreenUpdates = false, withCapInsets = UIEdgeInsetsMake(0.0, 0.0, 0.0, 0.0))
            ?: UIView(frame = rect)
        view.setFrame(rect)
        view.layer.cornerRadius = source.radius / density
        view.clipsToBounds = true
        zoomSource?.removeFromSuperview()
        under.addSubview(view)
        zoomSource = view
        return view
    }
}

/** 页面已经由系统摆好，跳过 Mochi 自己的打开动画。 */
private suspend fun MochiNavEntry.settle() {
    if (started && progress.value == 1f) return
    started = true
    progress.snapTo(1f)
    move.snapTo(1f)
    clip.snapTo(1f)
}

private class StackDelegate(private val stack: NavStack) :
    NSObject(),
    UINavigationControllerDelegateProtocol,
    UIGestureRecognizerDelegateProtocol {
    override fun navigationController(
        navigationController: UINavigationController,
        didShowViewController: UIViewController,
        animated: Boolean,
    ) = stack.settled()

    override fun gestureRecognizerShouldBegin(gestureRecognizer: UIGestureRecognizer): Boolean = stack.canSwipeBack
}

/**
 * 每页是独立的画面，主题和应用自己提供的值要从外面带进来；窗口尺寸、焦点、键盘这些属于每个画面自己的值保持不变。
 */
@Composable
private fun WithOuterLocals(outer: CompositionLocalContext, content: @Composable () -> Unit) {
    val own = currentCompositionLocalContext
    val merged = remember(outer, own) {
        val builder = outer.compositionLocals.builder()
        own.compositionLocals.forEach { (key: CompositionLocal<Any?>, value: ValueHolder<Any?>) -> builder[key] = value }
        CompositionLocalContext(builder.build())
    }
    CompositionLocalProvider(merged) { content() }
}
