// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.nativelab

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.viewinterop.UIKitViewController
import androidx.compose.ui.window.ComposeUIViewController
import platform.CoreGraphics.CGRectMake
import platform.UIKit.UIBlurEffect
import platform.UIKit.UIBlurEffectStyle
import platform.UIKit.UICornerConfiguration
import platform.UIKit.UIGlassEffect
import platform.UIKit.UIGlassEffectStyle
import platform.UIKit.UILabel
import platform.UIKit.UIViewController
import platform.UIKit.UIVisualEffect
import platform.UIKit.UIVisualEffectView
import platform.UIKit.addChildViewController
import platform.UIKit.didMoveToParentViewController
import platform.UIKit.setCornerConfiguration

/** 几种接法摆在同一片条纹上，截图比较哪种能取到背景。 */
internal fun glassCheck(parallel: Boolean): UIViewController {
    val overlay = UIKitInteropProperties(interactionMode = null, placedAsOverlay = true)
    val page = ComposeUIViewController(configure = { parallelRendering = parallel }) {
        Box(Modifier.fillMaxSize()) {
            Column {
                repeat(60) { Box(Modifier.fillMaxWidth().height(16.dp).background(if (it % 2 == 0) Color(0xFF0050FF) else Color(0xFFFFC400))) }
            }
            val pill = Modifier.padding(horizontal = 40.dp).fillMaxWidth().height(64.dp)
            UIKitViewController(
                factory = { glassHost { BasicText("1 玻璃加 Compose 文字", style = TextStyle(fontSize = 20.sp)) } },
                modifier = Modifier.offset(y = 100.dp).then(pill),
                properties = overlay,
            )
            UIKitView(factory = { plain(glass(), "2 玻璃加系统文字") }, modifier = Modifier.offset(y = 200.dp).then(pill), properties = overlay)
            UIKitView(
                factory = { plain(UIBlurEffect.effectWithStyle(UIBlurEffectStyle.UIBlurEffectStyleSystemThinMaterial), "3 毛玻璃") },
                modifier = Modifier.offset(y = 300.dp).then(pill),
                properties = overlay,
            )
            UIKitView(factory = { MaskedBlurView() }, modifier = Modifier.offset(y = 500.dp).fillMaxWidth().height(100.dp), properties = overlay)
            UIKitView(
                factory = { variableBlurView(18.0) ?: UILabel().apply { text = "没有私有模糊" } },
                modifier = Modifier.offset(y = 620.dp).fillMaxWidth().height(100.dp),
                properties = overlay,
            )
        }
    }
    val root = UIViewController(nibName = null, bundle = null)
    root.addChildViewController(page)
    root.view.addSubview(page.view)
    page.view.setFrame(root.view.bounds)
    page.view.autoresizingMask = 18uL
    page.didMoveToParentViewController(root)
    root.view.addSubview(plain(glass(), "4 直接放在页面外").apply { setFrame(CGRectMake(40.0, 400.0, 300.0, 64.0)) })
    return root
}

private fun glass(): UIVisualEffect = UIGlassEffect.effectWithStyle(UIGlassEffectStyle.UIGlassEffectStyleRegular)

private fun plain(effect: UIVisualEffect, name: String) = UIVisualEffectView(effect = effect).apply {
    setCornerConfiguration(UICornerConfiguration.capsuleConfiguration())
    contentView.addSubview(UILabel(frame = CGRectMake(20.0, 12.0, 240.0, 40.0)).apply { text = name })
}
