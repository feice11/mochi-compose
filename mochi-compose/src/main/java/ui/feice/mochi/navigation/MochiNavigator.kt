// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import kotlinx.coroutines.CompletableDeferred
import ui.feice.mochi.utils.smoothstep

/**
 * 页面返回栈。路由是 String，保存在 rememberSaveable 里（旋转屏幕、进程重建后还在）。
 * 配合 [MochiNavHost] 显示；用 [rememberMochiNavigator] 创建。
 *
 * ```kotlin
 * val nav = rememberMochiNavigator("home")
 * MochiNavHost(nav) { route -> … }
 * nav.push("detail", from = "card-1")   // 从带 mochiNavSource("card-1") 的卡片「打开应用」式展开
 * nav.pop()
 * ```
 */
@Stable
public class MochiNavigator internal constructor(root: String, restored: List<MochiNavEntry>?, nextId: Int) {
    internal val entries = mutableStateListOf<MochiNavEntry>()

    /** 被 popTo 等直接移出栈的页面 id，由 MochiNavHost 统一清理 SaveableStateHolder，防止状态泄漏 */
    internal val orphanedIds = mutableStateListOf<Int>()
    internal var nextId: Int = nextId
        private set

    init {
        if (restored.isNullOrEmpty()) {
            entries += MochiNavEntry(this.nextId++, root, null, opened = true)
        } else {
            for (i in restored.indices) {
                restored[i].parentEntry = restored.getOrNull(i - 1)
            }
            entries += restored
        }
    }

    /** 当前返回栈（不含正在关闭的页） */
    public val backStack: List<String> get() = entries.filter { !it.closing }.map { it.route }

    /** 最上面（没在关闭）的路由 */
    public val current: String get() = entries.last { !it.closing }.route

    /** 能不能返回（栈里除了根还有页） */
    public val canPop: Boolean get() = entries.count { !it.closing } > 1

    /** 有页面正在打开、拖动返回或关闭 */
    public val isTransitioning: Boolean get() = entries.any { it.inTransition }

    /**
     * 打开一页。
     * @param from 来源元素的 key（[mochiNavSource]）。给了就从那个元素「打开应用」式地长成整页，关闭时缩回去；
     *   不给就是 iOS 的侧推转场（新页从右边推进来，下层页往左退一点）
     */
    public fun push(route: String, from: String? = null) {
        pendingPops = 0
        // 正在退出的同一页（同一个来源且未转侧滑/丢失目标）：直接原地掉头重开，位置与速度连续
        val leaving = entries.asReversed().takeWhile { it.closing }.firstOrNull {
            it.source == from && it.route == route && it.callerSideExit == null && !it.callerTargetLost
        }
        if (leaving != null) {
            if (from != null) {
                val openTop = entries.lastOrNull { !it.closing }
                if (openTop != null && openTop !== leaving) {
                    leaving.parentEntry = openTop
                }
                leaving.callerSnapshot?.resumeOpen(leaving.move.value)
                leaving.callerReturnStarted = false
                leaving.callerTargetLost = false
                if (entries.lastOrNull() !== leaving) {
                    entries.remove(leaving)
                    entries.add(leaving)
                }
            }
            leaving.closing = false
            return
        }
        // 允许旧卡片缩回与新卡片展开并行过渡；若推入无来源侧推页，则先收尾挂在同一父页上的残余缩回卡片，
        // 避免长尾缩回条目把侧推链误判成来源形态转场并铺满黑底（普通正在退出的侧推页仍保留以维持底页平滑偏移）
        val parent = entries.lastOrNull { !it.closing }
        if (from == null && parent != null) {
            finishSourceReturnsTo(parent)
        }
        entries += MochiNavEntry(nextId++, route, from, opened = false).also {
            it.parentEntry = parent
        }
    }

    /**
     * 返回上一页（带转场）。栈里只剩根时返回 false。
     */
    public fun pop(): Boolean {
        val open = entries.filter { !it.closing }
        if (open.size <= 1) return false
        val target = open.last()
        finishReturnsTo(target)
        target.closing = true
        return true
    }

    private fun finishSourceReturnsTo(parent: MochiNavEntry) {
        for (i in entries.lastIndex downTo 0) {
            val child = entries[i]
            if (child.closing && child.source != null && under(child) === parent) {
                finishReturnsTo(child)
                val removed = entries.removeAt(i)
                removed.callerSnapshot?.dispose()
                orphanedIds += removed.id
            }
        }
    }

    private fun finishReturnsTo(parent: MochiNavEntry) {
        for (i in entries.lastIndex downTo 0) {
            val child = entries[i]
            if (child.closing && under(child) === parent) {
                finishReturnsTo(child)
                val removed = entries.removeAt(i)
                removed.callerSnapshot?.dispose()
                orphanedIds += removed.id
            }
        }
    }

    /** 排队中的返回次数（保留内部兼容） */
    internal var pendingPops = 0

    /** 一页关完后调用：有排队的返回就接着执行 */
    internal fun onClosed() {
        if (pendingPops > 0) {
            pendingPops--
            pop()
        }
    }

    /**
     * [entry] 被上面那页盖住了多少：0 = 上面没页或没打开，1 = 完全盖住。跟着转场进度和返回手势走
     */
    internal fun coverOf(entry: MochiNavEntry): Float {
        val directAbove = above(entry) ?: return 0f
        if (directAbove.source == null) {
            return slideCoverOf(entry)
        }
        var maxCover = 0f
        for (i in 0 until entries.size) {
            val page = entries[i]
            if (page !== entry && page.source != null && !page.callerTargetLost && under(page) === entry) {
                val side = page.callerSideExit
                val base = if (side != null) {
                    side.clipProgress * (1f - side.progress.value)
                } else {
                    effectiveClip(page)
                }
                val c = (base.coerceIn(0f, 1f) * (1f - CoverBackReveal * page.back.value)).coerceIn(0f, 1f)
                if (c > maxCover) maxCover = c
            }
        }
        return maxCover
    }

    /** Keep the exposed page's offset continuous when an outgoing slide is removed. */
    internal fun slideCoverOf(entry: MochiNavEntry): Float {
        val index = entries.indexOf(entry)
        if (index < 0) return 0f
        var cover = 0f
        for (i in index + 1 until entries.size) {
            val page = entries[i]
            if (page.source != null) break
            cover = maxOf(cover, slideProgress(page))
            if (cover >= 1f) return 1f
        }
        return cover
    }

    /** 栈里从这一页打开的最顶层子页面 */
    internal fun above(entry: MochiNavEntry): MochiNavEntry? {
        for (i in entries.lastIndex downTo 0) {
            val candidate = entries[i]
            if (candidate !== entry && under(candidate) === entry) return candidate
        }
        return null
    }

    /**
     * 返回到栈里第 [index] 页（0 = 根，按 [backStack] 的顺序）。侧推页面从各自当前位置一起退出。
     * 返回 false：index 不在栈里，或者已经在那一页
     */
    public fun popTo(index: Int): Boolean {
        val open = entries.filter { !it.closing }
        if (index < 0 || index >= open.lastIndex) return false
        pendingPops = 0
        val destination = open[index]
        val destIdx = entries.indexOf(destination)
        val exiting = entries.subList(destIdx + 1, entries.size)
        if (exiting.all { it.source == null }) {
            exiting.forEach { it.closing = true }
            return true
        }
        for (i in entries.lastIndex downTo destIdx + 1) {
            if (entries[i].closing) {
                val removed = entries.removeAt(i)
                removed.callerSnapshot?.dispose()
                orphanedIds += removed.id
            }
        }
        val top = entries.last()
        while (entries.size > destIdx + 2) {
            val removed = entries.removeAt(destIdx + 1)
            removed.callerSnapshot?.dispose()
            orphanedIds += removed.id
        }
        top.parentEntry = destination
        top.closing = true
        return true
    }

    internal fun remove(entry: MochiNavEntry) {
        entry.callerSnapshot?.dispose()
        entries.remove(entry)
    }

    internal fun under(entry: MochiNavEntry): MochiNavEntry? {
        val parent = entry.parentEntry
        if (parent != null && parent in entries) return parent
        val i = entries.indexOf(entry)
        return if (i > 0) entries[i - 1] else null
    }

    // —— 来源登记（布局 / 绘制时读，不需要在静止态触发重组）——

    private val sources = HashMap<String, SourceHandle>()

    internal fun registerSource(h: SourceHandle) {
        sources[h.key] = h
        for (i in entries.lastIndex downTo 0) {
            val e = entries[i]
            if (e.source == h.key && (h.entry == null || under(e) === h.entry)) {
                e.callerSnapshot?.let { it.liveHandle = h }
            }
        }
    }

    internal fun unregisterSource(h: SourceHandle) {
        if (sources[h.key] === h) sources.remove(h.key)
    }

    internal fun source(key: String): SourceHandle? = sources[key]?.takeIf { it.shown() }

    internal fun activeSourceEntryFor(h: SourceHandle): MochiNavEntry? {
        for (i in entries.lastIndex downTo 0) {
            val e = entries[i]
            if (e.source == h.key && !e.callerTargetLost && e.callerSideExit == null) {
                if (h.entry == null || under(e) === h.entry) return e
            }
        }
        return null
    }

    internal fun isSourceActive(key: String): Boolean =
        entries.any { it.source == key && !it.callerTargetLost && it.callerSideExit == null }

    internal fun hasReturningSourceEntry(key: String): Boolean = entries.any {
        it.source == key && (it.closing || it.backActive) && !it.callerTargetLost && it.callerSideExit == null
    }

    // —— 共享元素与遮挡物/隐藏栏的响应式版本（严格单向无环：placement 与 layer 拆开避免 draw 自激）——

    internal var sharedPlacementVersion by mutableIntStateOf(0)
        private set

    internal fun notifySharedPlacementChanged() {
        sharedPlacementVersion++
    }

    internal var overlayLayerVersion by mutableIntStateOf(0)
        private set

    internal fun notifyOverlayLayerReady() {
        overlayLayerVersion++
    }

    internal var carriedLayerVersion by mutableIntStateOf(0)
        private set

    internal fun notifyCarriedLayerUpdated() {
        carriedLayerVersion++
    }

    // —— 共享元素（mochiNavSharedElement）——

    private val shared = ArrayList<SharedHandle>()

    internal val sharedHandles: List<SharedHandle>
        get() {
            sharedPlacementVersion
            overlayLayerVersion
            return shared
        }

    internal fun registerShared(h: SharedHandle) {
        shared += h
        sharedPlacementVersion++
        overlayLayerVersion++
    }

    internal fun unregisterShared(h: SharedHandle) {
        shared -= h
        sharedPlacementVersion++
        overlayLayerVersion++
    }

    internal fun sharedOf(entry: MochiNavEntry): List<SharedHandle> = shared.filter { it.entry === entry }

    internal fun sharedFor(key: String, entry: MochiNavEntry): SharedHandle? {
        for (i in 0 until shared.size) {
            val h = shared[i]
            if (h.entry === entry && h.key == key) return h
        }
        return null
    }

    internal fun isSharedActive(h: SharedHandle): Boolean {
        sharedPlacementVersion
        val ownerEntry = h.entry ?: return false
        for (idx in entries.lastIndex downTo 0) {
            val morph = entries[idx]
            if (morph.source == null || !morph.inTransition || morph.callerTargetLost || morph.callerSideExit != null) {
                continue
            }
            val under = under(morph) ?: continue
            val other = when (ownerEntry) {
                morph -> under
                under -> morph
                else -> continue
            }
            for (i in 0 until shared.size) {
                val item = shared[i]
                if (item !== h && item.entry === other && item.key == h.key && item.placed && item.coords?.isAttached == true) {
                    return true
                }
            }
        }
        return false
    }

    internal fun activeSharedMaskForSource(h: SourceHandle): Int {
        sharedPlacementVersion
        val ownerEntry = h.entry ?: activeSourceEntryFor(h)?.let { under(it) } ?: return 0
        var mask = 0
        var bit = 1
        for (i in 0 until shared.size) {
            val sh = shared[i]
            if (sh.entry === ownerEntry) {
                if (isSharedActive(sh)) mask = mask or bit
                bit = bit shl 1
            }
        }
        return mask
    }

    // —— 遮挡物（顶栏、底栏、滚动边缘渐隐，见 mochiNavOccluder）——

    private val occluders = ArrayList<OccluderHandle>()

    internal val occluderHandles: List<OccluderHandle>
        get() {
            overlayLayerVersion
            return occluders
        }

    internal fun registerOccluder(h: OccluderHandle) {
        occluders += h
        overlayLayerVersion++
    }

    internal fun unregisterOccluder(h: OccluderHandle) {
        occluders -= h
        overlayLayerVersion++
    }

    internal fun occludersOf(entry: MochiNavEntry): List<OccluderHandle> = occluders.filter { it.entry === entry && it.shown() }

    // —— 收起的栏（mochiHideWhenCovered）——

    private val hidden = ArrayList<HideHandle>()

    internal val hiddenHandles: List<HideHandle>
        get() {
            overlayLayerVersion
            return hidden
        }

    internal fun registerHidden(h: HideHandle) {
        hidden += h
        overlayLayerVersion++
    }

    internal fun unregisterHidden(h: HideHandle) {
        hidden -= h
        overlayLayerVersion++
    }

    internal fun hasHiddenHandlesFor(entry: MochiNavEntry): Boolean {
        overlayLayerVersion
        for (i in 0 until hidden.size) {
            if (hidden[i].entry === entry) return true
        }
        return false
    }

    internal fun hiddenOf(entry: MochiNavEntry): List<HideHandle> = hidden.filter { it.entry === entry && it.shown() }

    internal fun isCarriedUnderSource(entry: MochiNavEntry): Boolean {
        for (i in 0 until entries.size) {
            val p = entries[i]
            if (p !== entry && p.source != null && p.inTransition && under(p) === entry) return true
        }
        return false
    }

    internal fun isMovingOrCovered(entry: MochiNavEntry): Boolean = entry.inTransition || above(entry) != null

    internal fun carriedShift(entry: MochiNavEntry, c: LayoutCoordinates): Float {
        if (!isCarriedUnderSource(entry)) return 0f
        for (i in 0 until hidden.size) {
            val h = hidden[i]
            if (h.entry !== entry || !h.shown()) continue
            val hc = h.coords ?: continue
            var p: LayoutCoordinates? = c
            while (p != null) {
                if (p === hc) return hideOffset(h)
                p = p.parentCoordinates
            }
        }
        return 0f
    }

    internal fun hideOffset(h: HideHandle): Float {
        val e = h.entry ?: return 0f
        if (above(e)?.source == null) return 0f
        return (h.height + h.below) * smoothstep(0f, HideDoneAt, coverOf(e))
    }

    // —— 跨页共享的顶栏（见 MochiNavBarItem.kt）——

    private val bars = ArrayList<BarHandle>()

    private var barsVersion by mutableIntStateOf(0)

    internal val barHandles: List<BarHandle>
        get() {
            barsVersion
            return bars
        }

    internal fun registerBar(h: BarHandle) {
        bars += h
        barsVersion++
    }

    internal fun unregisterBar(h: BarHandle) {
        bars -= h
        barsVersion++
    }

    internal fun invalidateBars() {
        barsVersion++
    }

    internal fun barsOf(entry: MochiNavEntry): List<BarHandle> {
        barsVersion
        return bars.filter { it.entry === entry && it.shown() }
    }

    internal val hasSlideTransition: Boolean
        get() = entries.size >= 2 && entries.last().let { it.source == null && it.inTransition }

    internal fun slideChainStartIndex(): Int {
        val n = entries.size
        if (n < 2) return -1
        fun sliding(e: MochiNavEntry) = e.source == null && e.inTransition
        if (!sliding(entries[n - 1])) return -1
        var i = n - 1
        while (i >= 1 && sliding(entries[i])) i--
        return i
    }

    internal fun slideChain(): List<MochiNavEntry> {
        val start = slideChainStartIndex()
        return if (start < 0) emptyList() else entries.subList(start, entries.size).toList()
    }

    internal fun isBarCarried(h: BarHandle): Boolean {
        barsVersion
        val start = slideChainStartIndex()
        if (start < 0) return false
        val base = entries[start]
        if (base.contentCoords?.takeIf { it.isAttached } == null) return false
        val e = h.entry ?: return false
        var inChain = false
        for (i in start until entries.size) {
            if (entries[i] === e) {
                inChain = true
                break
            }
        }
        if (!inChain) return false
        val page = e.contentCoords?.takeIf { it.isAttached } ?: return false
        return h.restRect(page) != null
    }

    internal fun hasSharedBarGlassInSlideChain(): Boolean {
        val handles = barHandles
        if (handles.isEmpty()) return false
        val start = slideChainStartIndex()
        if (start < 0) return false
        for (i in start until entries.size) {
            val e = entries[i]
            for (j in 0 until handles.size) {
                val h = handles[j]
                if (h.entry === e && h is BarShapeHandle && h.glass != null && h.shown()) {
                    return true
                }
            }
        }
        return false
    }

    public companion object {
        public val current: MochiNavigator?
            @Composable @ReadOnlyComposable
            get() = LocalMochiNavigator.current

        internal fun saver(root: String): Saver<MochiNavigator, Any> = listSaver<MochiNavigator, String>(
            save = { nav ->
                buildList {
                    add(nav.nextId.toString())
                    nav.entries.filter { !it.closing }.forEach {
                        add(it.id.toString())
                        add(it.route)
                        add(it.source ?: "")
                    }
                }
            },
            restore = { list ->
                val next = list[0].toInt()
                val restored = list.drop(1).chunked(3).map { (id, route, source) ->
                    MochiNavEntry(id.toInt(), route, source.ifEmpty { null }, opened = true)
                }
                MochiNavigator(root, restored, next)
            },
        )
    }
}

/** 创建并记住一个导航器，root 是根路由（不能返回的那一页） */
@Composable
public fun rememberMochiNavigator(root: String): MochiNavigator =
    rememberSaveable(root, saver = MochiNavigator.saver(root)) { MochiNavigator(root, null, 0) }

internal val LocalMochiNavigator = staticCompositionLocalOf<MochiNavigator?> { null }

internal val LocalMochiNavEntry = staticCompositionLocalOf<MochiNavEntry?> { null }

/** 栈里的一页和它的转场状态 */
@Stable
internal class MochiNavEntry(val id: Int, val route: String, val source: String?, opened: Boolean) {
    /** 宿主下层页面（并发多卡片退场/进场时保持各自真实的父页面归属） */
    var parentEntry: MochiNavEntry? = null

    /** 缩放通道进度：0 = 源卡片宽，1 = 整屏宽（退场时允许微回弹 < 0f） */
    val progress = Animatable(if (opened) 1f else 0f)

    /**
     * 侧推页共享顶栏的独立临界阻尼时钟弹簧（与 [ui.feice.mochi.anim.MochiMotionTokens.Page] 同频，response = 0.42s, damping = 1.0）：
     * 保持全段单调不截断，完整驱动毛细液桥拉伸、断颈与指数回弹尾段，且快速右滑返回时由松手速度上限约束不被提前截断
     */
    val barProgress = Animatable(if (opened) 1f else 0f)
    var barIndependent by mutableStateOf(false)

    /** 位移与 0..0.3 页面显影通道进度（退场时允许微回弹 < 0f） */
    val move = Animatable(if (opened) 1f else 0f)

    /**
     * 底边揭露、圆角插值与压暗的无回弹通道（0..1）。
     * 仅在 MochiNavHost 真实动画或跟手期置 [clipIndependent] = true；
     * 未挂载宿主直接 snapTo(progress) 的单元测试通过 [effectiveClip] 自动回退读取 [progress]。
     */
    val clip = Animatable(if (opened) 1f else 0f)
    var clipIndependent by mutableStateOf(false)

    /** 来源卡片快照与几何跟随器（非快照字段，避免在布局或绘制阶段惰性绑定时污染 Snapshot 观察者） */
    var callerSnapshot: NavCallerSnapshot? = null

    /** 原卡片滚出屏幕后的侧滑退场控制器 */
    var callerSideExit: CallerSideExit? by mutableStateOf(null)
    var sideExitVelocity = 0f

    /** 退场中途原卡片滚出视口时置 true，隐藏变形容器并等待共享手势释放后销毁 */
    var callerTargetLost by mutableStateOf(false)

    /** 本轮退场是否已锚定返回起点（防止预测性返回松手提交后 LaunchedEffect 重复重置） */
    var callerReturnStarted by mutableStateOf(false)

    /** 退场中的卡片上是否有活跃指针正在共享触摸给底层页面 */
    var callerGestureActive by mutableStateOf(false)

    /** 侧推页：预测性返回松手那一刻的速度（打开进度 / 秒，往关闭方向为负） */
    var releaseVelocity = 0f

    /** 侧推页共享顶栏松手那一刻的速度（受上限约束，避免高速横扫直接跳过断颈过程） */
    var releaseBarVelocity = 0f

    /** 兼容外部单测直接驱动的预测性返回预演量 0..1 */
    val back = Animatable(0f)

    var backEdge by mutableIntStateOf(0)

    var backDy by mutableFloatStateOf(0f)

    var backActive by mutableStateOf(false)

    /**
     * 当前侧推转场是否从已打开端（1 → 0）发起：用于保持返回手势中途取消（1 → 0.5 → 1）或推入中途返回时沿着同一条
     * 分裂 / 汇合轨迹连续折返，不在松手瞬间切换轨迹跳变
     */
    var morphReverse by mutableStateOf(false)

    /** 宿主动画协程运行期计数 > 0 时使 [inTransition] O(1) 布尔短路，避免动画每帧反复唤醒下游 derivedStateOf */
    private var animatingCount by mutableIntStateOf(0)
    val animating: Boolean get() = animatingCount > 0

    internal fun beginAnimating() {
        animatingCount++
    }

    internal fun endAnimating() {
        animatingCount = (animatingCount - 1).coerceAtLeast(0)
    }

    var closing: Boolean
        get() = closingState
        set(value) {
            if (value != closingState) {
                turnVelocity = progress.velocity
                turnBarVelocity = barProgress.velocity
                turnMoveVelocity = move.velocity
                turnClipVelocity = clip.velocity
                if (value && progress.value >= 0.92f) {
                    morphReverse = true
                } else if (!value && progress.value <= 0.08f) {
                    morphReverse = false
                }
            }
            closingState = value
        }
    private var closingState by mutableStateOf(false)

    var turnVelocity = 0f
    var turnBarVelocity = 0f
    var turnMoveVelocity = 0f
    var turnClipVelocity = 0f

    /** 各通道实时稳态弹簧速度缓存：[0] = progress, [1] = move, [2] = clip, [3] = barProgress；手势打断或转场收敛时即时清零 */
    val steadyVel = FloatArray(4)

    var started = false

    var contentCoords: LayoutCoordinates? by mutableStateOf(null)

    var coverReaderCount by mutableIntStateOf(0)
    var coverLayer: GraphicsLayer? by mutableStateOf(null)
    var coverCoords: LayoutCoordinates? = null

    val inTransition: Boolean by derivedStateOf {
        animating || closing || backActive || callerSideExit != null ||
            progress.isRunning || progress.value != 1f || back.value != 0f ||
            (source == null && (barProgress.isRunning || (barIndependent && barProgress.value != 1f))) ||
            (
                source != null && (
                    move.isRunning || move.value != 1f ||
                        (clipIndependent && (clip.isRunning || clip.value != 1f))
                    )
                )
    }
}

/** 读取当前条目的有效揭露进度：宿主独立驱动期读 [MochiNavEntry.clip]，否则回退 [MochiNavEntry.progress] */
internal fun effectiveClip(e: MochiNavEntry): Float = if (e.clipIndependent) e.clip.value else e.progress.value

/** 来源元素（卡片）的登记信息 */
internal class SourceHandle(var key: String) {
    var entry: MochiNavEntry? = null
    var shown: () -> Boolean = AlwaysShown
    var coords: LayoutCoordinates? = null

    /** 是否处于已放置状态（布尔去重，仅在挂载/滚出回收切换时通知观察者，彻底避免 onGloballyPositioned 重排死循环） */
    var placed by mutableStateOf(false)

    /** 仅在关联条目退场期间且根坐标真实移动超过 0.5px 时更新，唤醒底层列表滚动跟随 */
    var livePosInRoot by mutableStateOf(Offset.Unspecified)
        private set

    /** 首次离屏图层录制完成信号（零 Snapshot 写入，避免在 draw 阶段触发快照失效） */
    var layerRecorded = CompletableDeferred<Unit>()
        private set

    var layer: GraphicsLayer? = null
    var size: Size = Size.Zero
    var radius: Float = 0f
    var color: Color = Color.Transparent

    fun updatePlacement(coordinates: LayoutCoordinates, trackLiveMotion: Boolean) {
        coords = coordinates
        if (!placed) placed = true
        if (trackLiveMotion && coordinates.isAttached) {
            val pos = coordinates.positionInRoot()
            val prev = livePosInRoot
            if (prev == Offset.Unspecified || (pos - prev).getDistanceSquared() > 0.25f) {
                livePosInRoot = pos
            }
        }
    }

    fun clearPlacement() {
        coords = null
        if (placed) placed = false
        if (livePosInRoot != Offset.Unspecified) livePosInRoot = Offset.Unspecified
    }

    fun resetRecordedSignal() {
        if (layerRecorded.isCompleted) {
            layerRecorded = CompletableDeferred()
        }
    }
}

internal class HideHandle {
    var entry: MochiNavEntry? = null
    var shown: () -> Boolean = AlwaysShown
    var coords: LayoutCoordinates? = null
    var layer: GraphicsLayer? = null
    var height: Float = 0f
    var below: Float = 0f
}

internal class OccluderHandle {
    var entry: MochiNavEntry? = null
    var shown: () -> Boolean = AlwaysShown
    var coords: LayoutCoordinates? = null
    var layer: GraphicsLayer? = null
}

/**
 * 当前页面的转场是否已经结束（打开动画走完、也没在关闭）。
 */
@Composable
public fun rememberMochiNavSettled(): State<Boolean> {
    val e = LocalMochiNavEntry.current
    return remember(e) { derivedStateOf { e == null || (!e.inTransition && !e.closing) } }
}

/** 有来源的页直接改 back 预演时下面那页露出的比例（兼容回退） */
private const val CoverBackReveal = 0.6f
