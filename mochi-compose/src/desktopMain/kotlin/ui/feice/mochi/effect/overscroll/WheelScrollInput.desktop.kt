// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.overscroll

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.awt.awtEventOrNull
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventType
import java.awt.event.MouseWheelEvent
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalComposeUiApi::class)
internal actual fun isDiscreteWheelScroll(event: PointerEvent): Boolean {
    if (event.type != PointerEventType.Scroll) return false
    val awt = event.awtEventOrNull
    if (awt is MouseWheelEvent) {
        return abs(awt.preciseWheelRotation - awt.wheelRotation.toDouble()) <= 0.001
    }
    if (event.changes.isEmpty()) return true
    return event.changes.all { change ->
        val d = change.scrollDelta
        abs(d.x - d.x.roundToInt()) <= 0.001f && abs(d.y - d.y.roundToInt()) <= 0.001f
    }
}

@OptIn(ExperimentalComposeUiApi::class)
internal actual fun isPanGestureEvent(event: PointerEvent): Boolean = event.type == PointerEventType.PanStart ||
    event.type == PointerEventType.PanMove ||
    event.type == PointerEventType.PanEnd
