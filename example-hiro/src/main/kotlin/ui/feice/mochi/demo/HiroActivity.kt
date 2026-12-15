// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import me.earzuchan.hiro.compose.setHiroComposeContent

class HiroActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        DemoLanguage.initialize(this)
        val start = intent.getStringExtra("start") ?: "home"
        setHiroComposeContent { EffectsDemo(start) }
    }
}

internal fun routeTitle(route: String): String = if (route == "home") tr("效果") else route
