// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.uikit.OnFocusBehavior
import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIStatusBarStyle
import platform.UIKit.UIStatusBarStyleDarkContent
import platform.UIKit.UIStatusBarStyleLightContent
import platform.UIKit.UIViewAutoresizingFlexibleHeight
import platform.UIKit.UIViewAutoresizingFlexibleWidth
import platform.UIKit.UIViewController
import platform.UIKit.addChildViewController
import platform.UIKit.didMoveToParentViewController
import ui.feice.mochi.navigation.LocalSystemNavHost

/**
 * 创建显示 Compose 界面的页面控制器，用作应用的根页面。状态栏文字的深浅跟随 Mochi 主题。
 * 键盘弹出时，留白由界面自己处理，系统不会再移动整个页面。
 *
 * @param content 界面内容。
 */
@Suppress("ktlint:standard:function-naming") // 按 UIKit 的习惯命名
public fun MochiViewController(content: @Composable () -> Unit): UIViewController = MochiHostController(
    ComposeUIViewController(configure = { onFocusBehavior = OnFocusBehavior.DoNothing }) {
        CompositionLocalProvider(LocalSystemNavHost provides IosNavHost, content = content)
    },
)

/** 主题与全屏图片等页面共同决定状态栏文字的深浅。 */
internal object SystemBarStyle {
    var onChange: (() -> Unit)? = null

    var darkTheme: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            onChange?.invoke()
        }

    /** 需要浅色文字的页面数量。 */
    var forcedDark: Int = 0
        set(value) {
            field = value
            onChange?.invoke()
        }

    val lightContent: Boolean get() = darkTheme || forcedDark > 0
}

private class MochiHostController(private val content: UIViewController) : UIViewController(nibName = null, bundle = null) {
    override fun viewDidLoad() {
        super.viewDidLoad()
        addChildViewController(content)
        content.view.setFrame(view.bounds)
        content.view.autoresizingMask = UIViewAutoresizingFlexibleWidth or UIViewAutoresizingFlexibleHeight
        view.addSubview(content.view)
        content.didMoveToParentViewController(this)
        SystemBarStyle.onChange = { setNeedsStatusBarAppearanceUpdate() }
    }

    override fun preferredStatusBarStyle(): UIStatusBarStyle =
        if (SystemBarStyle.lightContent) UIStatusBarStyleLightContent else UIStatusBarStyleDarkContent
}
