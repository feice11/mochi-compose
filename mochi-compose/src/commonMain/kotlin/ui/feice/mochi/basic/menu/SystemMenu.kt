// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiTrigger
import ui.feice.mochi.gesture.MochiCallbacks

/** 由系统显示的菜单。只有 iOS 提供，其他平台始终使用 Mochi 自己画的菜单。 */
internal interface SystemMenuHost {
    /** [request] 不为空时弹出系统菜单，弹出后立即调用 [onPresented]，菜单的关闭由系统负责。 */
    @Composable
    fun Present(request: SystemMenuRequest?, onPresented: () -> Unit)
}

/**
 * @param anchor 返回按钮在窗口里的位置，单位为像素。
 */
@Immutable
internal class SystemMenuRequest(
    val items: ImmutableList<MochiItem>,
    val selectedIndex: Int,
    val header: String?,
    val anchor: () -> Rect,
    val onItemClick: (Int) -> Unit,
)

/** 当前平台能用、开发者也没有关掉时返回系统菜单，否则返回 `null`。 */
@Composable
internal expect fun systemMenuHost(): SystemMenuHost?

/** 系统菜单只能显示文字、图标和下一级菜单，带自定义面板的仍然自己画。 */
internal fun List<MochiItem>.fitsSystemMenu(): Boolean = all { it.panel == null && (it.submenu?.fitsSystemMenu() ?: true) }

/** 系统菜单弹出后由系统接管手指，这里只负责识别轻点和长按，滚动列表时不会误触。 */
internal fun Modifier.systemMenuGesture(trigger: MochiTrigger, callbacks: MochiCallbacks): Modifier = pointerInput(trigger, callbacks) {
    detectTapGestures(
        onPress = {
            callbacks.pressed(true)
            try {
                tryAwaitRelease()
            } finally {
                callbacks.pressed(false)
            }
        },
        onLongPress = if (trigger == MochiTrigger.LongPress) {
            { callbacks.open(true) }
        } else {
            null
        },
        onTap = {
            val tap = callbacks.tap
            if (trigger == MochiTrigger.LongPress && tap != null) tap() else callbacks.open(false)
        },
    )
}
