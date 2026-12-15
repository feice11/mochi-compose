// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** Skiko 不提供 WebView。不创建视图，也不发起网络请求。 */
@Composable
public fun MochiWebPreviewCard(
    url: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    html: String? = null,
    baseUrl: String? = null,
    width: Dp = MochiWebPreviewDefaults.Width,
    viewportHeight: Dp = MochiWebPreviewDefaults.ViewportHeight,
    colors: MochiWebPreviewColors = MochiWebPreviewDefaults.colors(),
    leadingIcon: (@Composable () -> Unit)? = null,
): Unit = Unit

/** Skiko 不创建浏览器窗口。 */
public class MochiBrowserState(public val sheetState: MochiSheetState, initialUrl: String? = null) {
    public val isVisible: Boolean get() = false

    public fun open(url: String): Unit = Unit

    public fun dismiss(): Unit = Unit
}

/** 返回不加载网页的浏览器状态。 */
@Composable
public fun rememberMochiBrowserState(
    initialUrl: String? = null,
    detents: ImmutableList<MochiSheetDetent> = persistentListOf(MochiSheetDetent.Large),
    initialDetent: MochiSheetDetent = detents.firstOrNull() ?: MochiSheetDetent.Large,
): MochiBrowserState {
    val resolvedDetents = detents.ifEmpty { persistentListOf(MochiSheetDetent.Large) }
    val resolvedInitial = if (initialDetent in resolvedDetents) initialDetent else resolvedDetents.first()
    return remember { MochiBrowserState(MochiSheetState(resolvedDetents, resolvedInitial), initialUrl) }
}

/** Skiko 不提供内置浏览器面板。 */
@Composable
public fun MochiBrowserSheet(state: MochiBrowserState, modifier: Modifier = Modifier, onDismiss: () -> Unit = {}): Unit = Unit

/** 保留宿主的 URI 处理器。 */
@Composable
public fun ProvideMochiBrowserUriHandler(state: MochiBrowserState, content: @Composable () -> Unit) {
    content()
}
