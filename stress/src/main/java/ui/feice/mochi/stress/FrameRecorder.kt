// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.stress

import android.app.Activity
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.Window

/** 黄线：开发者选项里绘制条的 16 毫秒参考线。 */
internal const val LineMs = 16f

/** 一帧各阶段的耗时，单位毫秒。 */
internal class Frame(
    val atMs: Float,
    val total: Float,
    val delay: Float,
    val animation: Float,
    val layout: Float,
    val draw: Float,
    val sync: Float,
    val command: Float,
    val swap: Float,
    val gpu: Float,
) {
    override fun toString(): String = "@%.0f 共%.1f 等%.1f 动画%.1f 排版%.1f 绘制%.1f 同步%.1f 指令%.1f 交换%.1f 显卡%.1f"
        .format(atMs, total, delay, animation, layout, draw, sync, command, swap, gpu)
}

/** 一个项目的统计结果。 */
internal class Outcome(val name: String, val frames: List<Frame>, val droppedReports: Int) {
    private val sorted = frames.map { it.total }.sorted()
    val over: List<Frame> = frames.filter { it.total > LineMs }.sortedByDescending { it.total }
    val median: Float get() = sorted.getOrElse(sorted.size / 2) { 0f }
    val p99: Float get() = sorted.getOrElse((sorted.size * 0.99f).toInt()) { 0f }
    val max: Float get() = sorted.lastOrNull() ?: 0f
}

/** 读取系统记录的逐帧耗时，和绘制条是同一套数据。 */
internal class FrameRecorder(private val activity: Activity) {
    private val thread = HandlerThread("frame-recorder").apply { start() }
    private val lock = Any()
    private var frames = ArrayList<Frame>()
    private var dropped = 0
    private var origin = 0L
    private var lastVsync = 0L

    private val listener = Window.OnFrameMetricsAvailableListener { _, m, drop ->
        synchronized(lock) {
            dropped += drop
            val vsync = m.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP)
            // 同一帧偶尔会报告两次
            if (vsync == lastVsync) return@synchronized
            lastVsync = vsync
            if (origin == 0L) origin = vsync
            fun ms(id: Int) = m.getMetric(id) / 1_000_000f
            frames += Frame(
                atMs = (vsync - origin) / 1_000_000f,
                total = ms(FrameMetrics.TOTAL_DURATION),
                delay = ms(FrameMetrics.UNKNOWN_DELAY_DURATION),
                animation = ms(FrameMetrics.INPUT_HANDLING_DURATION) + ms(FrameMetrics.ANIMATION_DURATION),
                layout = ms(FrameMetrics.LAYOUT_MEASURE_DURATION),
                draw = ms(FrameMetrics.DRAW_DURATION),
                sync = ms(FrameMetrics.SYNC_DURATION),
                command = ms(FrameMetrics.COMMAND_ISSUE_DURATION),
                swap = ms(FrameMetrics.SWAP_BUFFERS_DURATION),
                gpu = if (Build.VERSION.SDK_INT >= 31) ms(FrameMetrics.GPU_DURATION) else 0f,
            )
        }
    }

    fun attach() = activity.window.addOnFrameMetricsAvailableListener(listener, Handler(thread.looper))

    fun detach() {
        activity.window.removeOnFrameMetricsAvailableListener(listener)
        thread.quitSafely()
    }

    fun begin() = synchronized(lock) {
        frames = ArrayList(4096)
        dropped = 0
        origin = 0L
    }

    fun end(name: String): Outcome = synchronized(lock) { Outcome(name, frames, dropped).also { begin() } }
}
