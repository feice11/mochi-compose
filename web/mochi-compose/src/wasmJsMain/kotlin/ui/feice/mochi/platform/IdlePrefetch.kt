// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.platform

import androidx.compose.ui.platform.PlatformPrefetchRequest
import androidx.compose.ui.platform.PlatformPrefetchRequestScope
import androidx.compose.ui.platform.PlatformPrefetchScheduler
import kotlinx.browser.window

/**
 * 利用每帧画完后剩下的时间，提前搭好即将滚到的列表项。Compose 的网页版没有提供这一步，默认什么也不做。
 *
 * 每次先等下一帧开始，再排到这一帧画完之后执行，到下一帧之前停下。Safari 没有 `requestIdleCallback`，所以自己计时。
 */
internal object IdlePrefetch : PlatformPrefetchScheduler {
    private val high = ArrayDeque<PlatformPrefetchRequest>()
    private val low = ArrayDeque<PlatformPrefetchRequest>()
    private var scheduled = false
    private var frameStart = 0.0
    private var deadline = 0.0
    private var still = false

    private val scope = object : PlatformPrefetchRequestScope {
        override fun availableTimeNanos(): Long =
            if (still) Long.MAX_VALUE else ((deadline - window.performance.now()).coerceAtLeast(0.0) * 1_000_000).toLong()
    }

    override fun scheduleHighPriorityPrefetch(request: PlatformPrefetchRequest) {
        high += request
        schedule()
    }

    override fun scheduleLowPriorityPrefetch(request: PlatformPrefetchRequest) {
        low += request
        schedule()
    }

    private fun schedule() {
        if (scheduled) return
        scheduled = true
        window.requestAnimationFrame { start ->
            // 连续两帧的间隔就是屏幕的刷新间隔，中间停过就按 60 Hz 算
            val interval = (start - frameStart).takeIf { it in 4.0..FrameMs } ?: FrameMs
            frameStart = start
            window.setTimeout({
                run(interval)
                null
            }, 0)
        }
    }

    private fun run(interval: Double) {
        scheduled = false
        deadline = frameStart + interval - MarginMs
        // 这一帧几乎没有绘制，说明画面是静止的。放开时间做完一项，再重的行也不会一直等不到机会
        still = window.performance.now() - frameStart < StillMs
        while (scope.availableTimeNanos() > 0) {
            val queue = if (high.isNotEmpty()) high else low
            val request = queue.firstOrNull() ?: return
            // 返回 true 表示剩下的时间不够，留到下一帧继续
            val unfinished = with(request) { scope.execute() }
            still = false
            if (unfinished) break
            queue.remove(request)
        }
        if (high.isNotEmpty() || low.isNotEmpty()) schedule()
    }

    private const val FrameMs = 1000.0 / 60

    /** 给浏览器合成画面留的时间。 */
    private const val MarginMs = 2.0
    private const val StillMs = 2.0
}
