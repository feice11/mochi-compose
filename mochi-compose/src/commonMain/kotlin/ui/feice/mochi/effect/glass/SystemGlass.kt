// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import ui.feice.mochi.effect.glass.engine.GlassMergeBuffer
import ui.feice.mochi.theme.MochiGlass

/**
 * 由系统绘制玻璃和顶栏模糊的平台提供，目前只有 iOS。系统玻璃叠在整页画面上方，
 * 所以玻璃上的图标和文字要登记成 [Region]，由系统玻璃之上的另一层画面来画。
 */
@Stable
internal interface SystemGlassHost {
    /** 登记一块画在系统玻璃上方的内容。 */
    @Composable
    fun rememberRegion(alpha: () -> Float): Region

    /** 滚动内容上方的系统模糊，[alpha] 每帧读取。[owner] 离开界面时用 [removeEdge] 撤掉。 */
    fun edge(owner: Any, coordinates: LayoutCoordinates?, height: Float, alpha: () -> Float, gradient: Boolean, dark: Boolean)

    fun removeEdge(owner: Any)

    /** 一整块画在系统玻璃上方的内容。手势和读屏仍由原来的位置负责。 */
    @Stable
    interface Region {
        /** 加在这块内容的最外层。 */
        val modifier: Modifier

        @Composable
        fun Glass(spec: SystemGlassSpec, modifier: Modifier, contentAlignment: Alignment, content: @Composable BoxScope.() -> Unit)
    }
}

/** 一块系统玻璃的样子，返回值每帧读取，单位为像素。 */
internal class SystemGlassSpec(
    val glass: MochiGlass,
    val dark: Boolean,
    val cornerRadius: (() -> Float)?,
    val scaleX: () -> Float,
    val scaleY: () -> Float,
    val alpha: () -> Float,
    val fill: ((GlassMergeBuffer) -> Boolean)?,
) {
    private val buffer = GlassMergeBuffer()

    /** 玻璃在组件里的位置，没有要画的内容时返回 `null`。 */
    fun bounds(width: Float, height: Float): Rect? {
        val fill = fill ?: return Rect(0f, 0f, width, height)
        if (!fill(buffer)) return null
        return Rect(buffer.mainLeft, buffer.mainTop, buffer.mainRight, buffer.mainBottom)
    }

    /** `null` 表示胶囊形。 */
    fun radius(): Float? = if (fill != null) buffer.mainRadius else cornerRadius?.invoke()
}

internal val LocalSystemGlassHost = staticCompositionLocalOf<SystemGlassHost?> { null }

/** 不为空时，里面的玻璃交给系统画。 */
internal val LocalSystemGlassRegion = staticCompositionLocalOf<SystemGlassHost.Region?> { null }

/** 标签页切换时整页淡入淡出，画在另一层的内容要跟着淡。 */
internal val LocalSystemGlassFade = staticCompositionLocalOf<() -> Float> { { 1f } }

/** [enabled] 且平台支持时，把 [content] 画到系统玻璃上方；否则原样显示。[content] 要把收到的 Modifier 加在最外层。 */
@Composable
internal fun SystemGlassRegion(enabled: Boolean, content: @Composable (Modifier) -> Unit) {
    val host = LocalSystemGlassHost.current
    if (!enabled || host == null || LocalSystemGlassRegion.current != null) {
        content(Modifier)
        return
    }
    val region = host.rememberRegion(LocalSystemGlassFade.current)
    CompositionLocalProvider(LocalSystemGlassRegion provides region) { content(region.modifier) }
}
