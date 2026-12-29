// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.stress

import android.os.SystemClock
import android.os.Trace
import android.util.Log
import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.MochiSheetState
import ui.feice.mochi.navigation.MochiNavigator

internal enum class Scenario(val id: String, val title: String) {
    HomeScroll("home", "首页长页滑动"),
    ListScroll("list", "长列表滑动"),
    Push("push", "连续切页"),
    Card("card", "共享元素"),
    Sheet("sheet", "底部面板"),
    Dropdown("dropdown", "选择列表"),
}

/** 压测页面交给驱动器控制的状态。 */
internal class StressTargets(val navigator: MochiNavigator, val sheet: MochiSheetState, val setDropdown: (index: Int) -> Unit)

/**
 * 依次跑完各个项目。滑动用真实的触摸事件，其余直接触发打开和关闭，
 * 间隔故意有长有短，长的等动画停稳，短的在动画中途打断。
 */
internal class StressDriver(private val view: View, private val recorder: FrameRecorder, private val targets: StressTargets) {
    val outcomes = mutableStateListOf<Outcome>()

    suspend fun run(scenarios: List<Scenario>, rounds: Int) {
        outcomes.clear()
        for (s in scenarios) {
            delay(700)
            recorder.begin()
            Trace.beginAsyncSection("stress:${s.id}", s.ordinal)
            repeat(rounds) { round -> play(s, round) }
            delay(500)
            Trace.endAsyncSection("stress:${s.id}", s.ordinal)
            val o = recorder.end(s.title)
            outcomes += o
            log(s, o)
        }
        Log.i(Tag, "DONE")
    }

    private suspend fun play(scenario: Scenario, round: Int) {
        val nav = targets.navigator
        when (scenario) {
            Scenario.HomeScroll -> scroll(round)

            Scenario.ListScroll -> {
                nav.push("list")
                delay(700)
                scroll(round)
                nav.pop()
                delay(600)
            }

            Scenario.Push -> {
                // 一页一页，停稳再返回
                nav.push("page-$round")
                delay(650)
                nav.pop()
                delay(650)
                // 前一页还在动时就推下一页，再连续返回
                for (i in 0 until 6) {
                    nav.push("page-$round-$i")
                    delay(140)
                }
                delay(600)
                repeat(6) {
                    nav.pop()
                    delay(160)
                }
                delay(650)
                // 刚推进去就返回
                repeat(3) { i ->
                    nav.push("page-$round-x$i")
                    delay(110)
                    nav.pop()
                    delay(130)
                }
                delay(650)
            }

            Scenario.Card -> for (i in 0 until 4) {
                val key = "card-0-$i"
                nav.push(key, from = key)
                delay(if (i % 2 == 0) 700 else 170)
                nav.pop()
                delay(if (i % 2 == 0) 700 else 260)
            }

            Scenario.Sheet -> {
                for (wait in longArrayOf(700, 220, 700)) {
                    targets.sheet.show()
                    delay(wait)
                    targets.sheet.hide()
                    delay(wait)
                }
                targets.sheet.show()
                delay(700)
                // 拉到全屏，滚动里面的长列表，再甩下来
                swipe(0.75f, 0.2f, 160)
                delay(600)
                swipe(0.75f, 0.35f, 120)
                delay(500)
                targets.sheet.hide()
                delay(700)
            }

            Scenario.Dropdown -> for (i in 0 until 6) {
                targets.setDropdown(i % 3)
                delay(if (i < 4) 600 else 150)
                targets.setDropdown(-1)
                delay(if (i < 4) 500 else 150)
            }
        }
    }

    private suspend fun scroll(round: Int) {
        repeat(5) {
            swipe(0.8f, 0.2f, 90 + 20L * (it % 3))
            delay(260)
        }
        delay(500)
        repeat(6) {
            swipe(0.25f, 0.85f, 90)
            delay(if (round % 2 == 0) 260 else 90)
        }
        delay(700)
    }

    /** 从屏幕高度的 [from] 滑到 [to]，每帧发一个触摸点。 */
    private suspend fun swipe(from: Float, to: Float, durationMs: Long) {
        val x = view.width * 0.5f
        val h = view.height
        val down = SystemClock.uptimeMillis()
        fun send(action: Int, y: Float, at: Long) {
            val e = MotionEvent.obtain(down, at, action, x, y, 0)
            view.dispatchTouchEvent(e)
            e.recycle()
        }
        send(MotionEvent.ACTION_DOWN, h * from, down)
        while (true) {
            withFrameNanos {}
            val now = SystemClock.uptimeMillis()
            val t = ((now - down).toFloat() / durationMs).coerceAtMost(1f)
            send(MotionEvent.ACTION_MOVE, h * (from + (to - from) * t), now)
            if (t >= 1f) break
        }
        send(MotionEvent.ACTION_UP, h * to, SystemClock.uptimeMillis())
    }

    private fun log(s: Scenario, o: Outcome) {
        Log.i(
            Tag,
            "%s %s 帧%d 中位%.1f 99%%线%.1f 最大%.1f 超线%d 漏记%d"
                .format(s.id, o.name, o.frames.size, o.median, o.p99, o.max, o.over.size, o.droppedReports),
        )
        for (f in o.over.take(12)) Log.i(Tag, "  ${s.id} $f")
    }

    companion object {
        const val Tag = "MOCHI_STRESS"
    }
}
