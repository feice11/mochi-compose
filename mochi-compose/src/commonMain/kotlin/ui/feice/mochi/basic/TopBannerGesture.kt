// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.Dp
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.effect.elastic.rubberBand
import ui.feice.mochi.effect.glass.engine.GlassGlowState

/** 横幅和胶囊共用手势。下拉允许跟手，上滑只改变显示目标，位移与缩放由进出场进度统一驱动。 */
internal class TopBannerGesture {
    val drag = Animatable(0f).apply { updateBounds(lowerBound = 0f) }
    val press = Animatable(1f)
    var held by mutableStateOf(false)
        private set

    private var swipedId: Long? = null

    suspend fun retract(id: Long, presence: MochiSpringState) {
        if (swipedId == id) {
            // 展开途中也能直接反向收起，不继承向下的展开速度或手指甩动速度。
            presence.animateTo(0f, TopBannerEnterSpring, initialVelocity = 0f)
        } else {
            presence.animateTo(0f, TopBannerExitSpec)
        }
    }

    suspend fun detect(
        input: PointerInputScope,
        scope: CoroutineScope,
        id: Long,
        reduceMotion: Boolean,
        glow: GlassGlowState?,
        pressScale: Float,
        pullLimit: Dp,
        translationY: () -> Float,
        onTap: () -> Unit,
        onDismiss: () -> Unit,
    ) {
        input.awaitEachGesture {
            val down = awaitFirstDown()
            if (swipedId == id) return@awaitEachGesture
            held = true
            glow?.press(down.position + Offset(0f, translationY()))
            if (!reduceMotion) scope.launch { press.animateTo(pressScale, TopBannerPressDownSpring) }
            val tracker = VelocityTracker()
            tracker.addPosition(down.uptimeMillis, down.position)
            val slop = viewConfiguration.touchSlop
            var moved = false
            var pull = 0f
            var released = false
            try {
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed) break
                    val delta = change.position - down.position
                    change.consume()
                    if (delta.y < -slop && -delta.y > abs(delta.x)) {
                        swipedId = id
                        onDismiss()
                        return@awaitEachGesture
                    }
                    if (delta.getDistance() > slop) moved = true
                    tracker.addPosition(change.uptimeMillis, change.position)
                    if (!reduceMotion && (delta.y > 0f || pull > 0f)) {
                        val y = rubberBand(delta.y.coerceAtLeast(0f), size.height.coerceAtLeast(1) * 3f, pullLimit.toPx())
                        pull = y
                        scope.launch { drag.snapTo(y) }
                    }
                    glow?.drag(change.position + Offset(0f, translationY()))
                    if (!change.pressed) {
                        released = true
                        break
                    }
                }
            } finally {
                held = false
                glow?.release()
                if (!reduceMotion) scope.launch { press.animateTo(1f, TopBannerPressReleaseSpring) }
                if (pull > 0f) {
                    val velocity = if (released) tracker.calculateVelocity().y else 0f
                    scope.launch {
                        if (released && moved) {
                            drag.animateTo(0f, MochiMotionTokens.Control, initialVelocity = velocity)
                        } else {
                            drag.snapTo(0f)
                        }
                    }
                }
            }
            if (released && !moved) {
                onTap()
                onDismiss()
            }
        }
    }
}
