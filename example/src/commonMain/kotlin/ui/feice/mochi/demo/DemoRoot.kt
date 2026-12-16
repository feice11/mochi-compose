// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import ui.feice.mochi.demo.onboarding.OnboardingLayer
import ui.feice.mochi.effect.content.MochiThemeRevealHost
import ui.feice.mochi.effect.content.rememberMochiThemeRevealState

@Composable
internal fun DemoRoot(startRoute: String? = null, blurSection: Int = -1) {
    val appearance = rememberDemoAppearance()
    if (startRoute != null && appearance.onboarding) {
        appearance.onboarding = false
        appearance.hideNotice = true
    }
    val reveal = rememberMochiThemeRevealState()
    appearance.reveal = reveal
    // 揭开转场包在主题外面，换主题时整屏（含引导层）一起揭开
    MochiThemeRevealHost(reveal, Modifier.fillMaxSize()) {
        DemoTheme(appearance) {
            Box(Modifier.fillMaxSize()) {
                key(DemoLanguage.locale) {
                    DemoApp(
                        controller = appearance.controller,
                        initialRoute = startRoute ?: "home",
                        initialBlurSection = blurSection,
                    )
                    if (startRoute == null) {
                        OnboardingLayer(appearance)
                        DemoNotice(appearance)
                    }
                }
            }
        }
    }
}
