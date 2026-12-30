// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // LocalStagedBuild：让页面里的列表知道要不要分帧搭建

package ui.feice.mochi.anim

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt

/**
 * 新页面和面板在开始动画之前分几帧搭建：先搭外壳，再让懒加载列表的视口逐帧变高，每帧只新建几行。
 * 一屏内容全部挤在一帧里，会占掉好几帧的时间，正在进行的其他动画也会跟着卡住。
 *
 * 只在内容还看不见时使用，结束后 [fraction] 恒为 1。
 */
internal class StagedBuild(initial: Float) {
    /** 懒加载列表此刻可用的视口高度比例。 */
    var fraction by mutableFloatStateOf(initial)
        private set

    /** 内容是否已经放进来。外壳先单独占一帧，内容晚一帧再建。 */
    var mounted by mutableStateOf(initial >= 1f)
        private set

    /** 里面有列表接入。没有时不必逐帧等待。 */
    var attached = false

    fun finish() {
        if (!mounted) mounted = true
        if (fraction < 1f) fraction = 1f
    }

    /**
     * 逐帧长到完整高度。中途取消时立即补齐。
     *
     * 补齐的那一刻就返回，不再多等一帧：调用方可以让补齐和预画落在同一帧，点按到开始动画的时间不会变长。
     *
     * @param gentle 此刻别处是否正在播动画。是的话步子减半，给动画留出时间。
     */
    suspend fun grow(framePeriodNanos: Long, delayFrames: Int = 1, gentle: () -> Boolean = { false }) {
        if (fraction >= 1f) return
        try {
            // 刷新率越低，每帧的时间越宽裕，步子相应变大，总等待时间不变
            val step = (StagedStep * framePeriodNanos / StagedStepNanos).coerceIn(StagedStep, 1f)
            repeat(delayFrames) { withFrameNanos {} }
            mounted = true
            withFrameNanos {}
            while (attached) {
                val next = fraction + if (gentle()) step / 2f else step
                if (next >= 1f) break
                fraction = next
                withFrameNanos {}
            }
        } finally {
            finish()
        }
    }
}

internal val LocalStagedBuild = staticCompositionLocalOf<StagedBuild?> { null }

/** 接在懒加载列表上。自身仍占满原来的高度，只有列表的视口随 [StagedBuild.fraction] 变高。 */
@Composable
internal fun Modifier.stagedViewport(): Modifier {
    val build = LocalStagedBuild.current ?: return this
    return this.layout { measurable, constraints ->
        build.attached = true
        val f = build.fraction
        if (f >= 1f || !constraints.hasBoundedHeight) {
            val p = measurable.measure(constraints)
            layout(p.width, p.height) { p.place(0, 0) }
        } else if (f <= 0f && constraints.hasBoundedWidth) {
            // 外壳那一帧先占好位置，列表下一帧再建
            layout(constraints.maxWidth, constraints.maxHeight) {}
        } else {
            val h = (constraints.maxHeight * f).roundToInt().coerceAtLeast(1)
            val p = measurable.measure(constraints.copy(minHeight = minOf(constraints.minHeight, h), maxHeight = h))
            layout(p.width, constraints.maxHeight) { p.place(0, 0) }
        }
    }
}

private const val StagedStep = 0.25f
private const val StagedStepNanos = 8_333_333f
