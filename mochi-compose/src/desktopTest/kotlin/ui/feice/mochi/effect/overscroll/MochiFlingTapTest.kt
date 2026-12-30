// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.overscroll

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.scene.ComposeScenePointer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.theme.MochiTheme

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class MochiFlingTapTest {
    private lateinit var scene: ImageComposeScene
    private lateinit var state: LazyListState
    private lateinit var scope: CoroutineScope
    private lateinit var behavior: FlingBehavior
    private lateinit var overscroll: MochiOverscrollEffect
    private val velocities = mutableListOf<Float>()
    private var clicks = 0
    private var touchSlop = 0f
    private var now = 0L
    private var eventTime = 0L

    @Test
    fun slightMoveWhileCatchingFlingDoesNotSwallowTheNextClick() = withScene {
        val initialFling = startFling()
        drag(400f, 395f, 390f)
        repeat(20) { frame() }
        assertFalse("the new pointer gesture should cancel the initial fling", initialFling.isActive)
        assertEquals("setup: the fling-catch itself is not a card click", 0, clicks)

        tap(400f)
        repeat(5) { frame() }
        assertEquals("the slight fling-catch must be followed by a working click", 1, clicks)
        assertEquals("the slight gesture and the following click must not start another fling", 2, velocities.size)
        assertTrue("the slight gesture must be settled with zero velocity", velocities.last() == 0f)
        assertFalse("no weak fling should remain", state.isScrollInProgress)
    }

    @Test
    fun normalDragBeyondSlopKeepsFling() = withScene {
        drag(400f, 400f - touchSlop / 2f, 400f - touchSlop - 2f, 400f - touchSlop - 12f)
        repeat(10) { frame() }
        assertEquals("a normal drag should start one fling", 1, velocities.size)
        assertTrue("a normal drag beyond slop must keep its velocity", velocities.single() != 0f)
        assertTrue("the normal fling should remain active", state.isScrollInProgress)
    }

    @Test
    fun normalDragWithZeroFirstMainAxisDeltaKeepsFling() = withScene {
        // 纵轴恰好过 slop 时，首个 post-slop 主轴 delta 为零
        drag(400f, 400f - touchSlop / 2f, 400f - touchSlop, 400f - touchSlop - 10f)
        repeat(10) { frame() }
        assertEquals("the exact-slop drag should start one fling", 1, velocities.size)
        assertTrue("a physical MOVE before the zero delta must prevent an immediate-start classification", velocities.single() != 0f)
    }

    @Test
    fun flingCatchDragBeyondSlopKeepsFling() = withScene {
        startFling()
        drag(400f, 380f, 360f)
        repeat(10) { frame() }
        assertEquals("the catch and its drag should produce two fling calls", 2, velocities.size)
        assertTrue("a drag beyond slop must not be gated", velocities.last() != 0f)
        assertTrue("the new fling should remain active", state.isScrollInProgress)
    }

    @Test
    fun nonTouchFlingIsNotGated() = withScene {
        var received: Velocity? = null
        val job = scope.launch {
            overscroll.applyToFling(Velocity(0f, 500f)) {
                received = it
                it
            }
        }
        repeat(5) { frame() }
        assertTrue("the direct fling should finish", job.isCompleted)
        assertTrue("a non-touch fling must pass through unchanged", received?.y == 500f)
    }

    @Test
    fun externalFlingWhileTouchIsDownDisablesGestureGate() = withScene {
        startFling()
        send(PointerEventType.Press, Offset(200f, 400f))
        send(PointerEventType.Move, Offset(200f, 395f))
        // 直接模拟手势仍按下时来自嵌套或其他所有者的 applyToFling
        scope.launch {
            overscroll.applyToFling(Velocity(0f, 50f)) { it }
        }
        repeat(5) { frame() }
        send(PointerEventType.Move, Offset(200f, 390f))
        send(PointerEventType.Release, Offset(200f, 390f))
        var received: Velocity? = null
        val settled = scope.launch {
            overscroll.applyToFling(Velocity(0f, 312f)) {
                received = it
                it
            }
        }
        repeat(5) { frame() }
        assertTrue("the gesture fling should finish", settled.isCompleted)
        assertTrue("an external fling must disable the current gesture gate", received?.y == 312f)
    }

    @Test
    fun multiTouchDoesNotSuppressFling() = withScene {
        startFling()
        multiTouchSlightMove(simultaneous = false)
        repeat(10) { frame() }
        assertEquals("the multi-touch gesture should produce a new fling call", 2, velocities.size)
        assertTrue("multi-touch conservatively keeps the new fling", velocities.last() != 0f)
    }

    @Test
    fun simultaneousMultiTouchDoesNotSuppressFling() = withScene {
        startFling()
        multiTouchSlightMove(simultaneous = true)
        repeat(10) { frame() }
        assertEquals("the simultaneous multi-touch gesture should produce a new fling call", 2, velocities.size)
        assertTrue("simultaneous multi-touch must also bypass the gate", velocities.last() != 0f)
    }

    private fun withScene(block: () -> Unit) {
        WheelScrollTracker.resetForTest()
        clicks = 0
        velocities.clear()
        now = 0L
        eventTime = 0L
        scene = ImageComposeScene(width = 400, height = 800, density = Density(2f)) {
            MochiTheme(systemBarAppearance = false) {
                ProvideMochiOverscroll {
                    touchSlop = LocalViewConfiguration.current.touchSlop
                    state = remember { LazyListState() }
                    scope = rememberCoroutineScope()
                    val defaultBehavior = MochiScrollDefaults.flingBehavior()
                    behavior = remember { TrackingFlingBehavior(defaultBehavior, velocities) }
                    overscroll = rememberMochiOverscrollEffect()
                    LazyColumn(
                        state = state,
                        modifier = Modifier.fillMaxSize(),
                        flingBehavior = behavior,
                        overscrollEffect = overscroll,
                    ) {
                        items(100) {
                            Box(Modifier.fillMaxWidth().height(48.dp).clickable { clicks++ })
                        }
                    }
                }
            }
        }
        scene.use {
            repeat(5) { frame() }
            block()
        }
    }

    private fun startFling(): Job {
        val job = scope.launch {
            state.scroll {
                with(behavior) { performFling(1_000f) }
            }
        }
        repeat(3) { frame() }
        assertTrue("setup: fling should be active", state.isScrollInProgress)
        assertTrue("setup: initial fling job should be active", job.isActive)
        return job
    }

    private fun frame() {
        Snapshot.sendApplyNotifications()
        now += 16_666_667L
        scene.render(now).close()
    }

    private fun send(type: PointerEventType, position: Offset) {
        eventTime = maxOf(eventTime + 16L, now / 1_000_000L)
        scene.sendPointerEvent(type, position, timeMillis = eventTime, type = PointerType.Touch)
        frame()
    }

    private fun tap(y: Float) {
        send(PointerEventType.Press, Offset(200f, y))
        send(PointerEventType.Release, Offset(200f, y))
    }

    private fun drag(vararg positions: Float) {
        send(PointerEventType.Press, Offset(200f, positions.first()))
        positions.drop(1).forEach { send(PointerEventType.Move, Offset(200f, it)) }
        send(PointerEventType.Release, Offset(200f, positions.last()))
    }

    private fun multiTouchSlightMove(simultaneous: Boolean) {
        fun pointers(y: Float, firstPressed: Boolean, secondPressed: Boolean = firstPressed) = listOf(
            ComposeScenePointer(PointerId(0L), Offset(200f, y), firstPressed, PointerType.Touch),
            ComposeScenePointer(PointerId(1L), Offset(300f, y), secondPressed, PointerType.Touch),
        )

        fun send(type: PointerEventType, pointers: List<ComposeScenePointer>) {
            eventTime = maxOf(eventTime + 16L, now / 1_000_000L)
            scene.sendPointerEvent(type, pointers, timeMillis = eventTime)
            frame()
        }

        if (!simultaneous) send(PointerEventType.Press, pointers(400f, firstPressed = true).take(1))
        send(PointerEventType.Press, pointers(400f, firstPressed = true))
        send(PointerEventType.Move, pointers(395f, firstPressed = true))
        send(PointerEventType.Move, pointers(390f, firstPressed = true))
        send(PointerEventType.Release, pointers(390f, firstPressed = false, secondPressed = true))
        send(PointerEventType.Release, pointers(390f, firstPressed = false, secondPressed = false))
    }
}

private class TrackingFlingBehavior(private val delegate: FlingBehavior, private val velocities: MutableList<Float>) : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        velocities += initialVelocity
        return with(delegate) { performFling(initialVelocity) }
    }
}
