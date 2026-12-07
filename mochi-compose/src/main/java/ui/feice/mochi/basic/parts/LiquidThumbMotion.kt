// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.parts

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ScaleFactor
import kotlin.math.abs
import kotlin.math.roundToLong
import ui.feice.mochi.effect.elastic.MochiFollowSpring

/** Press and signed drag response from Kyant's LiquidSlider and LiquidToggle, advanced on the control's frame clock. */
internal class LiquidThumbMotion {
    // MochiFollowSpring takes a period in seconds: 2π / √stiffness.
    private val press = MochiFollowSpring(0.199f, 1f)
    private val width = MochiFollowSpring(0.397f, 0.6f)
    private val height = MochiFollowSpring(0.397f, 0.7f)
    private val velocity = MochiFollowSpring(0.363f, 0.5f)
    private val tracker = VelocityTracker()
    private var frameMillis = 0.0
    private var lastSampleMillis = Long.MIN_VALUE
    private var previousPosition = Float.NaN
    private var previousSpeed = 0f
    private var expanded = false
    private var dimensions by mutableStateOf(ScaleFactor(1f, 1f))
    private var dragSpeed by mutableFloatStateOf(0f)

    val atRest: Boolean
        get() = !expanded && abs(width.value.x) < 0.001f && abs(height.value.x) < 0.001f &&
            abs(width.velocity.x) < 0.01f && abs(height.velocity.x) < 0.01f && abs(dragSpeed) < 0.001f

    fun scale(divisor: Float, gel: Float): ScaleFactor {
        val speed = dragSpeed / divisor * (gel / 0.6f)
        return ScaleFactor(
            dimensions.scaleX / (1f - (speed * 0.75f).coerceIn(-0.2f, 0.2f)),
            dimensions.scaleY * (1f - (speed * 0.25f).coerceIn(-0.2f, 0.2f)),
        )
    }

    fun step(held: Boolean, remaining: Float, position: Float, dt: Float): Float {
        expanded = held || (expanded && abs(remaining) > 0.025f)
        val next = if (expanded) Offset(1f, 0f) else Offset.Zero
        dimensions = ScaleFactor(1f + 0.5f * width.step(next, dt).x, 1f + 0.5f * height.step(next, dt).x)
        // A frame's velocity estimate targets the following frame, as in the reference animation callback.
        dragSpeed = velocity.step(Offset(previousSpeed, 0f), dt).x
        val previousMillis = frameMillis.roundToLong()
        frameMillis += dt * 1000.0
        previousSpeed = if (position != previousPosition && previousPosition.isFinite()) {
            if (previousMillis != lastSampleMillis) tracker.addPosition(previousMillis, Offset(previousPosition, 0f))
            lastSampleMillis = frameMillis.roundToLong()
            tracker.addPosition(lastSampleMillis, Offset(position, 0f))
            tracker.calculateVelocity().x
        } else {
            0f
        }
        previousPosition = position
        return press.step(next, dt).x.coerceIn(0f, 1f)
    }
}
