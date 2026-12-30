// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIViewController
import platform.posix.exit
import ui.feice.mochi.demo.catalog.catalog
import ui.feice.mochi.demo.nativelab.FrameMeter
import ui.feice.mochi.icons.MochiLucide
import ui.feice.mochi.platform.LocalMochiPrivateGradientBlur
import ui.feice.mochi.platform.MochiViewController

/** 应用的根页面。启动参数 `-start_route` 可以直接打开某一页，例如 `-start_route slider`。 */
@Suppress("ktlint:standard:function-naming") // 供 Swift 调用，按 UIKit 的习惯命名
fun MainViewController(): UIViewController {
    DemoLanguage.initialize()
    val arguments = NSUserDefaults.standardUserDefaults
    if (arguments.boolForKey("print_routes")) {
        // 自动截图脚本据此逐页打开
        (listOf("home", "about", "theme/Appearance") + catalog.map { it.id }).forEach { println("route $it") }
        exit(0)
    }
    val startRoute = arguments.stringForKey("start_route")
    // 只供模拟器截图诊断
    arguments.stringForKey("glass_check")?.let { return ui.feice.mochi.demo.nativelab.glassCheck(parallel = it != "serial") }
    if (arguments.boolForKey("menu_check")) return ui.feice.mochi.demo.nativelab.menuCheck()
    return MochiViewController {
        LaunchedEffect(Unit) { MochiLucide.preload() }
        // 测试包默认显示帧率，在「iOS 原生样板」里可以关掉
        LaunchedEffect(Unit) {
            while (!FrameMeter.shown) {
                FrameMeter.show(true)
                delay(200)
            }
        }
        CompositionLocalProvider(LocalMochiPrivateGradientBlur provides true) { DemoRoot(startRoute) }
    }
}
