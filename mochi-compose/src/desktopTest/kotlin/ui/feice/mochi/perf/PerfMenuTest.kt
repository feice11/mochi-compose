// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.perf

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.sun.management.ThreadMXBean
import java.lang.management.ManagementFactory
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiContextMenu
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiDropdownDefaults
import ui.feice.mochi.basic.MochiIconDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiOpenMode
import ui.feice.mochi.basic.MochiPopoverBox
import ui.feice.mochi.basic.MochiReactionBar
import ui.feice.mochi.basic.MochiReactionItem
import ui.feice.mochi.basic.MochiTrigger
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.liquid
import ui.feice.mochi.basic.liquidMotion
import ui.feice.mochi.basic.menu.AnchorTracker
import ui.feice.mochi.basic.menu.Overlay
import ui.feice.mochi.basic.menu.rememberMochiEngine
import ui.feice.mochi.basic.mochiStyle
import ui.feice.mochi.effect.glass.GlassSource
import ui.feice.mochi.effect.glass.GlassSources
import ui.feice.mochi.effect.glass.LocalGlassSources
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.WindowBackdropDemand
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.mochiWindowBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

@OptIn(ExperimentalComposeUiApi::class)
class PerfMenuTest {
    private val threadBean: ThreadMXBean = (ManagementFactory.getThreadMXBean() as ThreadMXBean).apply {
        if (isThreadAllocatedMemorySupported && !isThreadAllocatedMemoryEnabled) {
            isThreadAllocatedMemoryEnabled = true
        }
    }

    private data class PerfMetrics(
        val name: String,
        val frames: Int,
        val meanMs: Double,
        val p50Ms: Double,
        val p95Ms: Double,
        val totalRecompositions: Int,
        val recompPerFrame: Double,
        val allocBytesPerFrame: Long,
    )

    // 测速要渲染几百帧，平时跳过；设置环境变量 MOCHI_PERF=1 时才跑。
    @org.junit.Before
    fun requirePerfFlag() = org.junit.Assume.assumeTrue(System.getenv("MOCHI_PERF") == "1")

    @Test
    fun benchmarkAllMenuInteractions() {
        val results = listOf(
            measureSolidCoverMorphOpenClose(),
            measureSolidDetachMetaballOpenClose(),
            measureLiquidGlassDropdownAndSubmenu(),
            measureLiquidMenuLensOpenClose(),
            measureLongMenuScrollAndHoverSlide(),
            measureContextMenuStageAndPopover(),
        )
        for (r in results) {
            assertTrue("Expected positive frame time for ${r.name}", r.meanMs > 0.0)
            assertTrue("Expected >= 300 frames for ${r.name}", r.frames >= 300)
        }
    }

    /**
     * 场景 1：纯色包裹模式（MochiIconDropdown / Cover）连续开合动画（360 帧 = 6 轮展开+收起）。
     * 覆盖：morphOpen / morphClose 水滴托盘融球、内容与按钮 morphBlur 高斯模糊、Oklab 颜色插值、阴影插值、G2 面板裁剪、列表项重组。
     */
    private fun measureSolidCoverMorphOpenClose(): PerfMetrics {
        var expanded by mutableStateOf(false)
        var recompositions = 0
        val items = buildPerfItems(count = 10) { recompositions++ }

        val scene = ImageComposeScene(width = 420, height = 640, density = Density(1.5f)) {
            PerfHost(glass = false, onHostRecompose = { recompositions++ }) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.TopEnd) {
                    SideEffect { recompositions++ }
                    MochiIconDropdown(
                        expanded = expanded,
                        onExpandedChange = { expanded = it },
                        items = items,
                        selectedIndex = 2,
                        onItemClick = {},
                    ) {
                        SideEffect { recompositions++ }
                        Box(Modifier.size(18.dp).background(Color(0xFF1F6FEB), CircleShape))
                    }
                }
            }
        }
        try {
            var clock = 16_666_667L
            Snapshot.sendApplyNotifications()
            scene.render(clock).close()

            // 预热 2 轮（120 帧）
            repeat(2) {
                expanded = true
                repeat(30) {
                    clock += 16_666_667L
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                }
                expanded = false
                repeat(34) {
                    clock += 16_666_667L
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                }
            }

            val totalFrames = 360
            val samplesNs = LongArray(totalFrames)
            var frameIdx = 0
            recompositions = 0
            val tid = Thread.currentThread().id
            val allocStart = threadBean.getThreadAllocatedBytes(tid)

            repeat(6) {
                expanded = true
                repeat(28) {
                    clock += 16_666_667L
                    val t0 = System.nanoTime()
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                    samplesNs[frameIdx++] = System.nanoTime() - t0
                }
                expanded = false
                repeat(32) {
                    clock += 16_666_667L
                    val t0 = System.nanoTime()
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                    samplesNs[frameIdx++] = System.nanoTime() - t0
                }
            }

            val allocBytes = threadBean.getThreadAllocatedBytes(tid) - allocStart
            return recordMetrics("solid_cover_morph_360f", samplesNs, recompositions, allocBytes)
        } finally {
            scene.close()
        }
    }

    /**
     * 场景 2：纯色分离留原位模式（MochiDropdown / Detach）连续开合动画（360 帧 = 6 轮展开+收起）。
     * 覆盖：detachedMorphFrame 多弹簧冲量、anchorEdgeSeed、containedBlend / proximityFuse 融球颈连接与掐断、drawMochiMetaball。
     */
    private fun measureSolidDetachMetaballOpenClose(): PerfMetrics {
        var expanded by mutableStateOf(false)
        var recompositions = 0
        val items = buildPerfItems(count = 10) { recompositions++ }

        val scene = ImageComposeScene(width = 420, height = 680, density = Density(1.5f)) {
            PerfHost(glass = false, onHostRecompose = { recompositions++ }) {
                Box(Modifier.fillMaxSize().padding(24.dp)) {
                    SideEffect { recompositions++ }
                    MochiDropdown(
                        expanded = expanded,
                        onExpandedChange = { expanded = it },
                        items = items,
                        selectedIndex = 1,
                        behavior = MochiDropdownDefaults.behavior(openMode = MochiOpenMode.Detach),
                        onItemClick = {},
                    ) {
                        SideEffect { recompositions++ }
                        Text("排序与过滤")
                    }
                }
            }
        }
        try {
            var clock = 16_666_667L
            Snapshot.sendApplyNotifications()
            scene.render(clock).close()

            repeat(2) {
                expanded = true
                repeat(30) {
                    clock += 16_666_667L
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                }
                expanded = false
                repeat(34) {
                    clock += 16_666_667L
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                }
            }

            val totalFrames = 360
            val samplesNs = LongArray(totalFrames)
            var frameIdx = 0
            recompositions = 0
            val tid = Thread.currentThread().id
            val allocStart = threadBean.getThreadAllocatedBytes(tid)

            repeat(6) {
                expanded = true
                repeat(28) {
                    clock += 16_666_667L
                    val t0 = System.nanoTime()
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                    samplesNs[frameIdx++] = System.nanoTime() - t0
                }
                expanded = false
                repeat(32) {
                    clock += 16_666_667L
                    val t0 = System.nanoTime()
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                    samplesNs[frameIdx++] = System.nanoTime() - t0
                }
            }

            val allocBytes = threadBean.getThreadAllocatedBytes(tid) - allocStart
            return recordMetrics("solid_detach_metaball_360f", samplesNs, recompositions, allocBytes)
        } finally {
            scene.close()
        }
    }

    /**
     * 场景 3：液态玻璃下拉菜单 + 二级子菜单连续开合动画（360 帧 = 6 轮「一级展开 -> 二级子菜单展开 -> 整体收起」）。
     * 覆盖：LiquidPanelGlass 金字塔折射、LiquidRow 列表布局、SubmenuSurface 父级退后缩放压暗与子菜单水滴生长收起。
     */
    private fun measureLiquidGlassDropdownAndSubmenu(): PerfMetrics {
        var expanded by mutableStateOf(false)
        var recompositions = 0
        val subItems = buildPerfItems(count = 5, prefix = "子项") { recompositions++ }
        val rootItems = persistentListOf(
            perfItem("新建文稿", divider = false) { recompositions++ },
            perfItem("分享协作", divider = false) { recompositions++ },
            MochiItem(
                label = "排序方式",
                icon = { tint ->
                    SideEffect { recompositions++ }
                    Box(Modifier.size(16.dp).background(tint, CircleShape))
                },
                submenu = subItems,
            ),
            perfItem("导出 PDF", divider = true) { recompositions++ },
            perfItem("归档项目", divider = false) { recompositions++ },
            perfItem("移到废纸篓", destructive = true, divider = true) { recompositions++ },
        )

        val scene = ImageComposeScene(width = 440, height = 680, density = Density(1.5f)) {
            PerfHost(glass = true, onHostRecompose = { recompositions++ }) {
                Box(Modifier.fillMaxSize().padding(24.dp)) {
                    SideEffect { recompositions++ }
                    MochiDropdown(
                        expanded = expanded,
                        onExpandedChange = { expanded = it },
                        items = rootItems,
                        selectedIndex = 0,
                        onItemClick = {},
                    ) {
                        SideEffect { recompositions++ }
                        Text("液态菜单")
                    }
                }
            }
        }
        try {
            var clock = 16_666_667L
            Snapshot.sendApplyNotifications()
            scene.render(clock).close()

            fun runCycle(record: ((Long) -> Unit)?) {
                expanded = true
                repeat(20) {
                    clock += 16_666_667L
                    val t0 = System.nanoTime()
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                    record?.invoke(System.nanoTime() - t0)
                }
                val sortNode = scene.findNodeByText("排序方式")
                if (sortNode != null) {
                    scene.clickAt(sortNode.boundsInWindow.center, clock / 1_000_000L)
                }
                repeat(18) {
                    clock += 16_666_667L
                    val t0 = System.nanoTime()
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                    record?.invoke(System.nanoTime() - t0)
                }
                expanded = false
                repeat(22) {
                    clock += 16_666_667L
                    val t0 = System.nanoTime()
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                    record?.invoke(System.nanoTime() - t0)
                }
            }

            // 预热 2 轮（120 帧）
            repeat(2) { runCycle(null) }
            // 确保完全静止收起
            repeat(12) {
                clock += 16_666_667L
                Snapshot.sendApplyNotifications()
                scene.render(clock).close()
            }

            val totalFrames = 360
            val samplesNs = LongArray(totalFrames)
            var frameIdx = 0
            recompositions = 0
            val tid = Thread.currentThread().id
            val allocStart = threadBean.getThreadAllocatedBytes(tid)

            repeat(6) {
                runCycle { dt -> samplesNs[frameIdx++] = dt }
            }

            val allocBytes = threadBean.getThreadAllocatedBytes(tid) - allocStart
            return recordMetrics("liquid_glass_submenu_360f", samplesNs, recompositions, allocBytes)
        } finally {
            scene.close()
        }
    }

    /**
     * 场景 4：液态玻璃 MenuLens 透镜 SDF 位移折射与模糊开合动画（360 帧 = 6 轮展开+收起）。
     * 覆盖：MenuLens 5 通道弹簧时间线、DISPLACEMENT_AGSL 圆角矩形 SDF 位移着色器 + BlurEffect 链式合成、kickOffset、computeFrame。
     */
    private fun measureLiquidMenuLensOpenClose(): PerfMetrics {
        var expanded by mutableStateOf(false)
        var recompositions = 0
        val items = buildPerfItems(count = 8) { recompositions++ }

        val scene = ImageComposeScene(width = 440, height = 640, density = Density(1.5f)) {
            PerfHost(glass = true, onHostRecompose = { recompositions++ }) {
                Box(Modifier.fillMaxSize().padding(24.dp)) {
                    val anchor = remember { AnchorTracker() }
                    val colors = MochiDropdownDefaults.dropdownColors()
                    val behavior = MochiDropdownDefaults.behavior(openMode = MochiOpenMode.Cover)
                    val physics = MochiDropdownDefaults.physics()
                    val dark = MochiTheme.colorScheme.isDark
                    val onSurface = MochiTheme.colorScheme.onSurface
                    val style = remember(colors, behavior, physics, dark, onSurface) {
                        mochiStyle(colors, behavior, physics, MochiDropdownDefaults.MenuWidth)
                            .liquid(cover = true, dark = dark, defaultContent = onSurface)
                    }
                    val menuMotion = liquidMotion(liquid = true, motion = MochiTheme.motionScheme.menu)
                    val engine = rememberMochiEngine(
                        expanded = expanded,
                        onExpandedChange = { expanded = it },
                        items = items,
                        onItemClick = {},
                        style = style,
                        motion = menuMotion,
                        dismissDelayMillis = behavior.dismissDelayMillis,
                        anchorSize = { anchor.rect.size },
                        morph = false,
                    )
                    Box(
                        Modifier
                            .size(120.dp, 44.dp)
                            .background(Color.White, MochiCapsule)
                            .onGloballyPositioned {
                                anchor.update(Rect(it.positionInWindow(), it.size.toSize()))
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        SideEffect { recompositions++ }
                        Text("透镜菜单")
                    }
                    anchor.tracking = expanded || engine.overlayVisible
                    engine.Overlay(
                        anchorOnScreen = { anchor.observed() },
                        trigger = MochiTrigger.Press,
                        items = items,
                        selectedIndex = 0,
                        motion = menuMotion,
                        anchorShape = MochiCapsule,
                        anchorPadding = PaddingValues(horizontal = 16.dp),
                    ) {
                        SideEffect { recompositions++ }
                        Text("透镜菜单")
                    }
                }
            }
        }
        try {
            var clock = 16_666_667L
            Snapshot.sendApplyNotifications()
            scene.render(clock).close()

            repeat(2) {
                expanded = true
                repeat(30) {
                    clock += 16_666_667L
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                }
                expanded = false
                repeat(34) {
                    clock += 16_666_667L
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                }
            }

            val totalFrames = 360
            val samplesNs = LongArray(totalFrames)
            var frameIdx = 0
            recompositions = 0
            val tid = Thread.currentThread().id
            val allocStart = threadBean.getThreadAllocatedBytes(tid)

            repeat(6) {
                expanded = true
                repeat(28) {
                    clock += 16_666_667L
                    val t0 = System.nanoTime()
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                    samplesNs[frameIdx++] = System.nanoTime() - t0
                }
                expanded = false
                repeat(32) {
                    clock += 16_666_667L
                    val t0 = System.nanoTime()
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                    samplesNs[frameIdx++] = System.nanoTime() - t0
                }
            }

            val allocBytes = threadBean.getThreadAllocatedBytes(tid) - allocStart
            return recordMetrics("liquid_menu_lens_360f", samplesNs, recompositions, allocBytes)
        } finally {
            scene.close()
        }
    }

    /**
     * 场景 5：长菜单（28 项）连续滚动 + 按住滑选高亮跟随（360 帧：180 帧往返滚动 + 180 帧按住上下滑选与边缘橡皮筋）。
     * 覆盖：MochiList 虚拟化窗口切换与行进出重组、hlTop/hlBot 果冻高亮块 + itemGlow、mochiFadeMask 边缘渐隐、MenuScrollbar G2 胶囊滚动条。
     */
    private fun measureLongMenuScrollAndHoverSlide(): PerfMetrics {
        var expanded by mutableStateOf(true)
        var recompositions = 0
        val items = buildPerfItems(count = 28) { recompositions++ }

        val scene = ImageComposeScene(width = 420, height = 520, density = Density(1.5f)) {
            PerfHost(glass = false, onHostRecompose = { recompositions++ }) {
                Box(Modifier.fillMaxSize().padding(24.dp)) {
                    SideEffect { recompositions++ }
                    MochiDropdown(
                        expanded = expanded,
                        onExpandedChange = { expanded = it },
                        items = items,
                        selectedIndex = 1,
                        onItemClick = {},
                    ) {
                        SideEffect { recompositions++ }
                        Text("全部时区")
                    }
                }
            }
        }
        try {
            var clock = 16_666_667L
            repeat(45) {
                clock += 16_666_667L
                Snapshot.sendApplyNotifications()
                scene.render(clock).close()
            }
            val pane = checkNotNull(scene.findNode { it.config.getOrNull(SemanticsProperties.PaneTitle) != null })
            val bounds = pane.boundsInWindow

            // 预热滚动与滑选 60 帧
            repeat(30) { i ->
                val dy = if (i < 15) 0.45f else -0.45f
                scene.sendPointerEvent(
                    eventType = PointerEventType.Scroll,
                    position = bounds.center,
                    scrollDelta = Offset(0f, dy),
                    timeMillis = clock / 1_000_000L,
                )
                clock += 16_666_667L
                Snapshot.sendApplyNotifications()
                scene.render(clock).close()
            }
            scene.sendPointerEvent(
                PointerEventType.Press,
                position = Offset(bounds.center.x, bounds.top + 48f),
                timeMillis = clock / 1_000_000L,
                type = PointerType.Mouse,
                buttons = PointerButtons(isPrimaryPressed = true),
                button = PointerButton.Primary,
            )
            repeat(30) { i ->
                val y = bounds.top + 48f + (i % 15) * 16f
                scene.sendPointerEvent(
                    PointerEventType.Move,
                    position = Offset(bounds.center.x, y),
                    timeMillis = clock / 1_000_000L,
                    type = PointerType.Mouse,
                    buttons = PointerButtons(isPrimaryPressed = true),
                )
                clock += 16_666_667L
                Snapshot.sendApplyNotifications()
                scene.render(clock).close()
            }
            // 移出面板再释放，避免触发选中关闭菜单
            scene.sendPointerEvent(
                PointerEventType.Move,
                position = Offset(bounds.left - 32f, bounds.center.y),
                timeMillis = clock / 1_000_000L,
                type = PointerType.Mouse,
                buttons = PointerButtons(isPrimaryPressed = true),
            )
            scene.sendPointerEvent(
                PointerEventType.Release,
                position = Offset(bounds.left - 32f, bounds.center.y),
                timeMillis = (clock / 1_000_000L) + 4L,
                type = PointerType.Mouse,
                buttons = PointerButtons(isPrimaryPressed = false),
                button = PointerButton.Primary,
            )
            repeat(15) {
                clock += 16_666_667L
                Snapshot.sendApplyNotifications()
                scene.render(clock).close()
            }

            val totalFrames = 360
            val samplesNs = LongArray(totalFrames)
            var frameIdx = 0
            recompositions = 0
            val tid = Thread.currentThread().id
            val allocStart = threadBean.getThreadAllocatedBytes(tid)

            // 前 180 帧：连续滚轮往返滚动（穿过全部 28 项，触发虚拟化窗口进出、渐隐遮罩与胶囊滚动条）
            for (i in 0 until 180) {
                val phase = i % 90
                val dy = if (phase < 45) 0.55f else -0.55f
                scene.sendPointerEvent(
                    eventType = PointerEventType.Scroll,
                    position = bounds.center,
                    scrollDelta = Offset(0f, dy),
                    timeMillis = clock / 1_000_000L,
                )
                clock += 16_666_667L
                val t0 = System.nanoTime()
                Snapshot.sendApplyNotifications()
                scene.render(clock).close()
                samplesNs[frameIdx++] = System.nanoTime() - t0
            }

            // 后 180 帧：按住指针在菜单项间连续上下滑选（触发 hlTop/hlBot 双弹簧拉长高亮、itemGlow 追随与边缘橡皮筋拉扯）
            scene.sendPointerEvent(
                PointerEventType.Press,
                position = Offset(bounds.center.x, bounds.top + 40f),
                timeMillis = clock / 1_000_000L,
                type = PointerType.Mouse,
                buttons = PointerButtons(isPrimaryPressed = true),
                button = PointerButton.Primary,
            )
            val span = (bounds.height - 64f).coerceAtLeast(80f)
            for (i in 0 until 180) {
                val phase = i % 60
                val frac = if (phase < 30) phase / 30f else (60 - phase) / 30f
                val x = bounds.center.x + (if (phase in 26..34) 28f else 0f)
                val y = bounds.top + 32f + frac * span
                scene.sendPointerEvent(
                    PointerEventType.Move,
                    position = Offset(x, y),
                    timeMillis = clock / 1_000_000L,
                    type = PointerType.Mouse,
                    buttons = PointerButtons(isPrimaryPressed = true),
                )
                clock += 16_666_667L
                val t0 = System.nanoTime()
                Snapshot.sendApplyNotifications()
                scene.render(clock).close()
                samplesNs[frameIdx++] = System.nanoTime() - t0
            }
            scene.sendPointerEvent(
                PointerEventType.Move,
                position = Offset(bounds.left - 32f, bounds.center.y),
                timeMillis = clock / 1_000_000L,
                type = PointerType.Mouse,
                buttons = PointerButtons(isPrimaryPressed = true),
            )
            scene.sendPointerEvent(
                PointerEventType.Release,
                position = Offset(bounds.left - 32f, bounds.center.y),
                timeMillis = (clock / 1_000_000L) + 4L,
                type = PointerType.Mouse,
                buttons = PointerButtons(isPrimaryPressed = false),
                button = PointerButton.Primary,
            )

            val allocBytes = threadBean.getThreadAllocatedBytes(tid) - allocStart
            return recordMetrics("menu_scroll_hover_360f", samplesNs, recompositions, allocBytes)
        } finally {
            scene.close()
        }
    }

    /**
     * 场景 6：MochiContextMenu 富预览舞台（22dp 背景毛玻璃 + 回应条 + 富预览卡片 + 操作菜单）与 MochiPopoverBox 连续开合（360 帧）。
     */
    private fun measureContextMenuStageAndPopover(): PerfMetrics {
        var popoverExpanded by mutableStateOf(false)
        var selectedReaction by mutableIntStateOf(0)
        var recompositions = 0
        val contextItems = buildPerfItems(count = 5, prefix = "消息操作") { recompositions++ }
        val reactions = persistentListOf(
            MochiReactionItem("heart", "爱心", Color(0xFFFF2D55)) { sel ->
                SideEffect { recompositions++ }
                Box(Modifier.size(16.dp).background(if (sel) Color(0xFFFF2D55) else Color(0xFF475569), CircleShape))
            },
            MochiReactionItem("up", "赞同", Color(0xFF2563EB)) { sel ->
                SideEffect { recompositions++ }
                Box(Modifier.size(16.dp).background(if (sel) Color(0xFF2563EB) else Color(0xFF475569), CircleShape))
            },
            MochiReactionItem("star", "收藏", Color(0xFFF59E0B)) { sel ->
                SideEffect { recompositions++ }
                Box(Modifier.size(16.dp).background(if (sel) Color(0xFFF59E0B) else Color(0xFF475569), CircleShape))
            },
        )

        val scene = ImageComposeScene(width = 480, height = 640, density = Density(1.5f)) {
            PerfHost(glass = true, onHostRecompose = { recompositions++ }) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    MochiPopoverBox(
                        expanded = popoverExpanded,
                        onExpandedChange = { popoverExpanded = it },
                        arrow = true,
                        popover = {
                            SideEffect { recompositions++ }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("性能分析浮层说明", style = MochiTheme.textStyles.titleMedium)
                                Text("弹出层使用同一套融球果冻形变与连续曲率裁剪路径缓存。")
                            }
                        },
                    ) {
                        Box(
                            Modifier
                                .background(Color.White, MochiCapsule)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Text("弹出层锚点")
                        }
                    }

                    MochiContextMenu(
                        items = contextItems,
                        blurBackdrop = true,
                        cornerRadius = 18.dp,
                        previewCornerRadius = 24.dp,
                        shape = MochiRoundedRectangle(18.dp),
                        onPreviewClick = {},
                        modifier = Modifier.testTag("perf-ctx-trigger"),
                        accessory = { close ->
                            MochiReactionBar(
                                items = reactions,
                                selectedIndex = selectedReaction,
                                onSelect = {
                                    selectedReaction = it
                                    close()
                                },
                            )
                        },
                        preview = {
                            SideEffect { recompositions++ }
                            Column(
                                Modifier
                                    .size(260.dp, 168.dp)
                                    .background(Color.White)
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(80.dp)
                                        .clip(MochiRoundedRectangle(12.dp))
                                        .background(Brush.linearGradient(listOf(Color(0xFF3B82F6), Color(0xFF8B5CF6)))),
                                )
                                Text("富预览卡片标题")
                                Text("长按舞台弹簧时钟同步测试", color = Color(0xFF64748B))
                            }
                        },
                    ) {
                        SideEffect { recompositions++ }
                        Row(
                            Modifier
                                .background(Color.White, MochiRoundedRectangle(18.dp))
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(Modifier.size(12.dp).background(Color(0xFF2563EB), CircleShape))
                            Text("长按打开富预览菜单")
                        }
                    }
                }
            }
        }
        try {
            var clock = 16_666_667L
            repeat(4) {
                clock += 16_666_667L
                Snapshot.sendApplyNotifications()
                scene.render(clock).close()
            }

            fun runContextCycle(record: ((Long) -> Unit)?) {
                val trigger = checkNotNull(scene.findNodeByTag("perf-ctx-trigger"))
                checkNotNull(trigger.config.getOrNull(SemanticsActions.OnLongClick)?.action).invoke()
                repeat(28) {
                    clock += 16_666_667L
                    val t0 = System.nanoTime()
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                    record?.invoke(System.nanoTime() - t0)
                }
                // 点击空白遮罩关闭上下文菜单
                scene.clickAt(Offset(450f, 40f), clock / 1_000_000L)
                repeat(32) {
                    clock += 16_666_667L
                    val t0 = System.nanoTime()
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                    record?.invoke(System.nanoTime() - t0)
                }
            }

            fun runPopoverCycle(record: ((Long) -> Unit)?) {
                popoverExpanded = true
                repeat(28) {
                    clock += 16_666_667L
                    val t0 = System.nanoTime()
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                    record?.invoke(System.nanoTime() - t0)
                }
                popoverExpanded = false
                repeat(32) {
                    clock += 16_666_667L
                    val t0 = System.nanoTime()
                    Snapshot.sendApplyNotifications()
                    scene.render(clock).close()
                    record?.invoke(System.nanoTime() - t0)
                }
            }

            // 预热各 1 轮（120 帧）
            runContextCycle(null)
            runPopoverCycle(null)

            val totalFrames = 360
            val samplesNs = LongArray(totalFrames)
            var frameIdx = 0
            recompositions = 0
            val tid = Thread.currentThread().id
            val allocStart = threadBean.getThreadAllocatedBytes(tid)

            // 3 轮富预览上下文菜单（180 帧）+ 3 轮 Popover（180 帧）= 360 帧
            repeat(3) { runContextCycle { dt -> samplesNs[frameIdx++] = dt } }
            repeat(3) { runPopoverCycle { dt -> samplesNs[frameIdx++] = dt } }

            val allocBytes = threadBean.getThreadAllocatedBytes(tid) - allocStart
            return recordMetrics("context_stage_and_popover_360f", samplesNs, recompositions, allocBytes)
        } finally {
            scene.close()
        }
    }

    private fun recordMetrics(name: String, samplesNs: LongArray, totalRecompositions: Int, totalAllocBytes: Long): PerfMetrics {
        val sorted = samplesNs.sortedArray()
        val frames = samplesNs.size
        val meanMs = samplesNs.average() / 1_000_000.0
        val p50Ms = sorted[frames / 2] / 1_000_000.0
        val p95Ms = sorted[(frames * 95) / 100] / 1_000_000.0
        val recompPerFrame = totalRecompositions.toDouble() / frames
        val allocPerFrame = totalAllocBytes / frames
        println(
            "PERF_MENU [$name] frames=$frames | mean=${"%.3f".format(meanMs)}ms | " +
                "p50=${"%.3f".format(p50Ms)}ms | p95=${"%.3f".format(p95Ms)}ms | " +
                "recomp/frame=${"%.3f".format(recompPerFrame)} (total=$totalRecompositions) | " +
                "alloc/frame=${allocPerFrame}B (${"%.2f".format(allocPerFrame / 1024.0)}KB)",
        )
        return PerfMetrics(
            name = name,
            frames = frames,
            meanMs = meanMs,
            p50Ms = p50Ms,
            p95Ms = p95Ms,
            totalRecompositions = totalRecompositions,
            recompPerFrame = recompPerFrame,
            allocBytesPerFrame = allocPerFrame,
        )
    }

    @Composable
    private fun PerfHost(glass: Boolean, onHostRecompose: () -> Unit, content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalMochiReduceMotion provides false) {
            MochiTheme(
                colors = lightColorScheme(),
                materials = if (glass) {
                    mochiGlassMaterials(glass = MochiGlass(style = MochiGlassStyle.Regular))
                } else {
                    MochiMaterials()
                },
                systemBarAppearance = false,
            ) {
                val demand = remember { WindowBackdropDemand() }
                val backdrop = rememberMochiBackdrop(Color(0xFFEEF2F8))
                val source = remember(backdrop, demand) { GlassSource(backdrop.layer, backdrop.face, demand) }
                CompositionLocalProvider(
                    LocalGlassSources provides GlassSources(window = source),
                    LocalMochiBackdrop provides backdrop,
                ) {
                    Box(Modifier.fillMaxSize()) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .mochiWindowBackdropSource(backdrop, demand.hasReaders)
                                .mochiBackdropSource(backdrop)
                                .background(Color(0xFFEEF2F8))
                                .padding(16.dp),
                        ) {
                            SideEffect { onHostRecompose() }
                            PerfBackdropStripes()
                        }
                        content()
                    }
                }
            }
        }
    }

    @Composable
    private fun PerfBackdropStripes() {
        val palette = listOf(
            Color(0xFFDBEAFE) to Color(0xFF1D4ED8),
            Color(0xFFFCE7F3) to Color(0xFFBE185D),
            Color(0xFFDCFCE7) to Color(0xFF15803D),
            Color(0xFFFEF3C7) to Color(0xFFB45309),
            Color(0xFFEDE9FE) to Color(0xFF6D28D9),
            Color(0xFFE0F2FE) to Color(0xFF0369A1),
        )
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(10) { idx ->
                val (bg, accent) = palette[idx % palette.size]
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(bg, MochiRoundedRectangle(14.dp))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(Modifier.size(20.dp).background(accent, MochiRoundedRectangle(6.dp)))
                        Box(Modifier.width(120.dp).height(10.dp).background(accent.copy(alpha = 0.35f), CircleShape))
                    }
                    Box(Modifier.size(40.dp, 18.dp).background(accent.copy(alpha = 0.85f), CircleShape))
                }
            }
        }
    }

    private fun buildPerfItems(count: Int, prefix: String = "操作选项", onItemCompose: () -> Unit): ImmutableList<MochiItem> =
        (0 until count).map { idx ->
            perfItem(
                label = "$prefix #$idx",
                destructive = idx == count - 1,
                divider = idx > 0 && idx % 4 == 0,
                checked = idx == 0,
                onItemCompose = onItemCompose,
            )
        }.toImmutableList()

    private fun perfItem(
        label: String,
        destructive: Boolean = false,
        divider: Boolean = false,
        checked: Boolean = false,
        onItemCompose: () -> Unit,
    ): MochiItem = MochiItem(
        label = label,
        destructive = destructive,
        divider = divider,
        checked = checked,
        icon = { tint ->
            SideEffect { onItemCompose() }
            Box(Modifier.size(16.dp).background(tint, CircleShape))
        },
    )

    private fun ImageComposeScene.findNode(predicate: (SemanticsNode) -> Boolean): SemanticsNode? {
        for (merged in listOf(true, false)) {
            for (owner in semanticsOwners) {
                val queue = ArrayDeque<SemanticsNode>()
                queue.add(if (merged) owner.rootSemanticsNode else owner.unmergedRootSemanticsNode)
                while (queue.isNotEmpty()) {
                    val node = queue.removeFirst()
                    if (predicate(node)) return node
                    queue.addAll(node.children)
                }
            }
        }
        return null
    }

    private fun ImageComposeScene.findNodeByText(text: String): SemanticsNode? = findNode { node ->
        node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true
    }

    private fun ImageComposeScene.findNodeByTag(tag: String): SemanticsNode? = findNode { node ->
        node.config.getOrNull(SemanticsProperties.TestTag) == tag
    }

    private fun ImageComposeScene.clickAt(pos: Offset, timeMillis: Long) {
        sendPointerEvent(
            eventType = PointerEventType.Press,
            position = pos,
            timeMillis = timeMillis,
            buttons = PointerButtons(isPrimaryPressed = true),
            button = PointerButton.Primary,
        )
        sendPointerEvent(
            eventType = PointerEventType.Release,
            position = pos,
            timeMillis = timeMillis + 12L,
            buttons = PointerButtons(isPrimaryPressed = false),
            button = PointerButton.Primary,
        )
    }
}
