// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.stress

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ui.feice.mochi.icons.MochiLucide
import ui.feice.mochi.utils.mochiEnableEdgeToEdge

/** 一次压测的参数。[serial] 变化时重新开始。 */
internal data class StressRequest(val serial: Int, val scenarios: List<Scenario>, val rounds: Int)

/**
 * 打开后点「开始压测」，也可以用命令直接开始：
 *
 * `adb shell am start -n ui.feice.mochi.stress/.StressActivity --es only push,sheet --ei rounds 3`
 */
class StressActivity : ComponentActivity() {
    private val request = mutableStateOf<StressRequest?>(null)
    private lateinit var recorder: FrameRecorder
    private var serial = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        mochiEnableEdgeToEdge()
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        recorder = FrameRecorder(this).also { it.attach() }
        lifecycleScope.launch(Dispatchers.IO) { MochiLucide.preload(applicationContext) }
        read(intent)
        setContent { StressApp(window.decorView, recorder, request.value, ::start) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        read(intent)
    }

    override fun onDestroy() {
        recorder.detach()
        super.onDestroy()
    }

    private fun read(intent: Intent) {
        val only = intent.getStringExtra("only") ?: return
        val ids = only.split(',')
        val picked = Scenario.entries.filter { only == "all" || it.id in ids }
        start(picked, intent.getIntExtra("rounds", 3))
    }

    private fun start(scenarios: List<Scenario>, rounds: Int) {
        request.value = StressRequest(++serial, scenarios, rounds)
    }
}
