// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.auto

import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import ui.feice.mochi.demo.EffectsApp
import ui.feice.mochi.skia.MochiRenderer
import ui.feice.mochi.skia.setMochiContent

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val requested = when {
            BuildConfig.ANDROIDX_ONLY -> MochiRenderer.AndroidX
            intent.getStringExtra("renderer").equals("androidx", ignoreCase = true) -> MochiRenderer.AndroidX
            Build.VERSION.SDK_INT >= 28 && intent.getStringExtra("renderer").equals("skia", ignoreCase = true) -> MochiRenderer.Skia
            else -> MochiRenderer.Auto
        }
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        val start = intent.getStringExtra("start") ?: "home"
        val onDarkChange: (Boolean) -> Unit = { dark ->
            Log.i("MochiAuto", "scene=$start thread=${Thread.currentThread().name}")
            runOnUiThread {
                bars.isAppearanceLightStatusBars = !dark
                bars.isAppearanceLightNavigationBars = !dark
            }
        }
        val active = setMochiContent(EffectsApp, start to onDarkChange, requested)
        Log.i("MochiAuto", "sdk=${Build.VERSION.SDK_INT} requested=$requested active=$active")
    }
}
