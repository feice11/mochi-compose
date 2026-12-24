// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.overscroll

import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventType

/** iPad 外接的触控板与妙控鼠标都连续滚动，没有按格的滚轮。 */
internal actual fun isDiscreteWheelScroll(event: PointerEvent): Boolean = false

internal actual fun isPanGestureEvent(event: PointerEvent): Boolean = event.type == PointerEventType.PanStart ||
    event.type == PointerEventType.PanMove ||
    event.type == PointerEventType.PanEnd
