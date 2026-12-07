// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ui.feice.mochi.demo.onboarding.OnboardingLayer
import ui.feice.mochi.effect.content.MochiThemeRevealHost
import ui.feice.mochi.effect.content.rememberMochiThemeRevealState
import ui.feice.mochi.icons.MochiLucide
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.utils.mochiEnableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(DemoLanguage.localizedContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        mochiEnableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val appContext = applicationContext
        PreloadScope.launch { MochiLucide.preload(appContext) }
        setContent {
            val appearance = rememberDemoAppearance()
            val startRoute = intent?.getStringExtra("start_route")
            val blurSection = intent?.getIntExtra("blur_section", -1) ?: -1
            if (startRoute != null && appearance.onboarding) {
                appearance.onboarding = false
                appearance.hideNotice = true
            }
            var noticeDismissed by rememberSaveable { mutableStateOf(false) }
            val reveal = rememberMochiThemeRevealState()
            appearance.reveal = reveal
            // 揭开转场包在主题外面，换主题时整屏（含引导层）一起揭开
            MochiThemeRevealHost(reveal, Modifier.fillMaxSize()) {
                DemoTheme(appearance) {
                    Box(Modifier.fillMaxSize().background(MochiDefaults.groupedBackground())) {
                        key(DemoLanguage.locale) {
                            DemoApp(
                                controller = appearance.controller,
                                initialRoute = startRoute ?: "home",
                                initialBlurSection = blurSection,
                                startupReady = startRoute == null && (noticeDismissed || appearance.hideNotice),
                            )
                            if (startRoute == null) {
                                OnboardingLayer(appearance)
                                DemoNotice(appearance, onCloseNotice = { noticeDismissed = true })
                            }
                        }
                    }
                }
            }
        }
    }
}

private val PreloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
