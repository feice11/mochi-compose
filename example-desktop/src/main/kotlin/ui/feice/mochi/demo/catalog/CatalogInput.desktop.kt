// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.catalog

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.dp
import ui.feice.mochi.shape.mochiBorder
import ui.feice.mochi.theme.MochiTheme

/** 窗口尚未聚焦任何子节点时，根窗口按键回调通过此注册点转发快捷键。 */
internal object DesktopWindowShortcuts {
    private var enabled: Boolean = false
    private var searchAction: (() -> Unit)? = null
    private var backAction: (() -> Boolean)? = null

    fun update(isEnabled: Boolean, onSearch: () -> Unit, onBack: () -> Boolean) {
        enabled = isEnabled
        searchAction = onSearch
        backAction = onBack
    }

    fun clear() {
        enabled = false
        searchAction = null
        backAction = null
    }

    fun onPreviewKeyEvent(event: KeyEvent): Boolean {
        if (!enabled) return false
        val action = searchAction ?: return false
        if (isSearchShortcut(event)) {
            action()
            return true
        }
        return false
    }

    fun onKeyEvent(event: KeyEvent): Boolean {
        if (!enabled) return false
        val action = backAction ?: return false
        return if (isBackShortcut(event)) action() else false
    }
}

private fun isSearchShortcut(event: KeyEvent): Boolean = event.type == KeyEventType.KeyDown &&
    event.key == Key.F &&
    (event.isCtrlPressed || event.isMetaPressed) &&
    !event.isAltPressed &&
    !event.isShiftPressed

private fun isBackShortcut(event: KeyEvent): Boolean = event.type == KeyEventType.KeyDown &&
    event.key == Key.DirectionLeft &&
    event.isAltPressed &&
    !event.isCtrlPressed &&
    !event.isMetaPressed &&
    !event.isShiftPressed

/** 网格和栏按钮已有 clickable。目录行只处理指针，需要补上键盘入口。 */
@Composable
internal fun Modifier.catalogTarget(shape: Shape? = null, onActivate: (() -> Unit)? = null): Modifier {
    var focused by remember { mutableStateOf(false) }
    val target = pointerHoverIcon(PointerIcon.Hand)
        .onFocusChanged { focused = it.isFocused }
        .then(
            if (focused) {
                Modifier.mochiBorder(2.dp, MochiTheme.colorScheme.primary, shape ?: MochiTheme.shapes.medium)
            } else {
                Modifier
            },
        )
    if (onActivate == null) return target
    return target.onKeyEvent { event ->
        when (event.key) {
            Key.Enter, Key.NumPadEnter, Key.Spacebar -> {
                if (event.type == KeyEventType.KeyUp) onActivate()
                true
            }

            else -> false
        }
    }.focusable()
}

@Composable
internal fun Modifier.catalogSearchFocus(): Modifier {
    val requester = remember { FocusRequester() }
    LaunchedEffect(requester) { requester.requestFocus() }
    return focusRequester(requester)
}

@Composable
internal fun Modifier.catalogShortcuts(enabled: Boolean, onSearch: () -> Unit, onBack: () -> Boolean): Modifier {
    SideEffect {
        DesktopWindowShortcuts.update(enabled, onSearch, onBack)
    }
    DisposableEffect(Unit) {
        onDispose { DesktopWindowShortcuts.clear() }
    }
    if (!enabled) return this
    return onPreviewKeyEvent { event ->
        if (isSearchShortcut(event)) {
            onSearch()
            true
        } else {
            false
        }
    }.onKeyEvent { event ->
        if (isBackShortcut(event)) onBack() else false
    }
}
