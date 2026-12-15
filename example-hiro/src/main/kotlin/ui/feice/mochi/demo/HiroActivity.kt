// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import me.earzuchan.hiro.compose.setHiroComposeContent

class HiroActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        DemoLanguage.initialize(this, languageOverride = intent.getStringExtra("language"))
        val start = intent.getStringExtra("start") ?: "home"
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        setHiroComposeContent {
            EffectsDemo(start) { dark ->
                runOnUiThread {
                    bars.isAppearanceLightStatusBars = !dark
                    bars.isAppearanceLightNavigationBars = !dark
                }
            }
        }
    }
}

internal fun routeTitle(route: String): String = if (route == "home") tr("效果") else route
