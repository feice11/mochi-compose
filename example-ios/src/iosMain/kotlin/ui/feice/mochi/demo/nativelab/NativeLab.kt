// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.nativelab

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitInteropInteractionMode
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.viewinterop.UIKitViewController
import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIAction
import platform.UIKit.UIApplication
import platform.UIKit.UIButton
import platform.UIKit.UIButtonConfiguration
import platform.UIKit.UIGestureRecognizer
import platform.UIKit.UIGestureRecognizerDelegateProtocol
import platform.UIKit.UIImage
import platform.UIKit.UIMenu
import platform.UIKit.UIMenuElementState
import platform.UIKit.UIModalPresentationFullScreen
import platform.UIKit.UINavigationController
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.darwin.NSObject
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.DemoAppearance
import ui.feice.mochi.demo.DemoTheme
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/** 页面由系统导航承载，每页是一块独立的 Compose 画面。用来在真机上比较系统效果，不是应用模板。 */
internal class NativeLab(private val appearance: DemoAppearance) {
    private var tab by mutableIntStateOf(0)
    private var sort by mutableIntStateOf(0)
    private var privateBlur by mutableStateOf(true)
    private val swipe = SwipeBack()
    private lateinit var navigation: UINavigationController

    fun open() {
        navigation = UINavigationController(rootViewController = page { RootPage() })
        navigation.setNavigationBarHidden(true, animated = false)
        // 隐藏系统顶栏后，系统会停用左滑返回，需要自己接管判断
        swipe.navigation = navigation
        navigation.interactivePopGestureRecognizer?.delegate = swipe
        if (hasSystemGlass) navigation.interactiveContentPopGestureRecognizer?.delegate = swipe
        navigation.modalPresentationStyle = UIModalPresentationFullScreen
        opened = this
        topController()?.presentViewController(navigation, animated = true, completion = null)
    }

    private fun page(content: @Composable BoxScope.() -> Unit): UIViewController = ComposeUIViewController {
        DemoTheme(appearance) {
            Box(Modifier.fillMaxSize().background(MochiDefaults.groupedBackground())) { content() }
        }
    }

    private fun push(depth: Int) = navigation.pushViewController(page { DetailPage(depth) }, animated = true)

    private fun close() = navigation.dismissViewControllerAnimated(true) { opened = null }

    @Composable
    private fun BoxScope.RootPage() {
        val bars = WindowInsets.navigationBars.asPaddingValues()
        val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, status + 64.dp, 16.dp, bars.calculateBottomPadding() + 100.dp),
            verticalArrangement = Arrangement.spacedBy(MochiDefaults.SectionSpacing),
        ) {
            item {
                MochiListSection(header = "页面切换", footer = "切换动画和左滑返回由系统完成。") {
                    MochiListRow("打开下一页", chevron = true, onClick = { push(1) })
                    MochiListRow("关闭样板", onClick = ::close)
                }
            }
            item {
                MochiListSection(header = "系统菜单", footer = "第一行整行可点，第二行右侧是系统的玻璃按钮。") {
                    Box {
                        MochiListRow("排序方式", value = SortNames[sort])
                        MenuButton(glass = false, Modifier.matchParentSize())
                    }
                    Box {
                        MochiListRow("排序方式")
                        MenuButton(glass = true, Modifier.align(Alignment.CenterEnd).padding(end = 12.dp).width(120.dp).height(40.dp))
                    }
                }
            }
            item {
                MochiListSection(header = "顶部渐变模糊", footer = "往上滑动彩色块，比较两种做法。") {
                    MochiListRow("系统私有模糊", checked = privateBlur, onClick = { privateBlur = true })
                    MochiListRow("公开接口叠加", checked = !privateBlur, onClick = { privateBlur = false })
                }
            }
            item {
                MochiListSection(header = "帧率读数", footer = "打开后在整个示例里都会显示。") {
                    MochiListRow("显示读数", checked = FrameMeter.shown, onClick = { FrameMeter.show(!FrameMeter.shown) })
                    MochiListRow("锁定最高刷新率", checked = FrameMeter.locked, onClick = { FrameMeter.lock(!FrameMeter.locked) })
                }
            }
            items(12) { index -> Box(Modifier.fillMaxWidth().height(96.dp).background(Swatches[index % Swatches.size])) }
            item {
                MochiListSection(header = "纯色列表") {
                    repeat(24) { MochiListRow("第 ${it + 1} 行", value = "数值", chevron = true, onClick = { push(1) }) }
                }
            }
        }
        TopBlur(Modifier.fillMaxWidth().height(status + 56.dp))
        Text(
            "iOS 原生样板",
            Modifier.align(Alignment.TopCenter).padding(top = status + 14.dp),
            style = MochiTheme.textStyles.navTitle,
        )
        UIKitViewController(
            factory = { glassHost { DemoTheme(appearance) { Tabs() } } },
            modifier = Modifier.align(Alignment.BottomCenter)
                .padding(start = 24.dp, end = 24.dp, bottom = maxOf(bars.calculateBottomPadding() - 8.dp, 12.dp))
                .fillMaxWidth()
                .height(62.dp),
            properties = Overlay,
        )
    }

    @Composable
    private fun TopBlur(modifier: Modifier) {
        key(privateBlur) {
            UIKitView(
                factory = { (if (privateBlur) variableBlurView(18.0) else null) ?: MaskedBlurView() },
                modifier = modifier,
                properties = UIKitInteropProperties(interactionMode = null, placedAsOverlay = true),
            )
        }
    }

    @Composable
    private fun Tabs() {
        Row(Modifier.fillMaxSize()) {
            TabNames.forEachIndexed { index, (icon, name) ->
                val color = if (index == tab) MochiTheme.colorScheme.primary else MochiTheme.colorScheme.onSurface
                Column(
                    Modifier.weight(1f).fillMaxHeight().clickable(interactionSource = null, indication = null) { tab = index },
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    MochiLucideIcon(icon, tint = color)
                    Text(name, color = color, style = MochiTheme.textStyles.labelSmall)
                }
            }
        }
    }

    @Composable
    private fun MenuButton(glass: Boolean, modifier: Modifier) {
        UIKitView(
            factory = {
                UIButton().apply {
                    if (glass && hasSystemGlass) configuration = UIButtonConfiguration.glassButtonConfiguration()
                    showsMenuAsPrimaryAction = true
                }
            },
            modifier = modifier,
            update = { button ->
                button.menu = sortMenu(sort)
                if (glass) button.configuration = button.configuration?.apply { title = SortNames[sort] }
            },
            properties = Overlay,
        )
    }

    private fun sortMenu(selected: Int): UIMenu = UIMenu.menuWithTitle(
        "",
        children = SortNames.mapIndexed { index, name ->
            UIAction.actionWithTitle(name, image = UIImage.systemImageNamed(SortIcons[index]), identifier = null) { sort = index }
                .apply { state = if (index == selected) UIMenuElementState.UIMenuElementStateOn else UIMenuElementState.UIMenuElementStateOff }
        },
    )

    @Composable
    private fun BoxScope.DetailPage(depth: Int) {
        val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, status + 64.dp, 16.dp, 48.dp)) {
            item {
                MochiListSection(header = "第 $depth 层") {
                    MochiListRow("再打开一页", chevron = true, onClick = { push(depth + 1) })
                    MochiListRow("返回", onClick = { navigation.popViewControllerAnimated(true) })
                    repeat(18) { MochiListRow("第 ${it + 1} 行", value = "数值") }
                }
            }
        }
        Text(
            "第 $depth 页",
            Modifier.align(Alignment.TopCenter).padding(top = status + 14.dp),
            style = MochiTheme.textStyles.navTitle,
        )
    }

    private companion object {
        /** 界面关闭前保持引用，系统不会持有返回手势的代理。 */
        var opened: NativeLab? = null
        val Overlay = UIKitInteropProperties(interactionMode = UIKitInteropInteractionMode.NonCooperative, placedAsOverlay = true)
        val SortNames = listOf("最近编辑", "创建时间", "文件大小", "名称")
        val SortIcons = listOf("clock", "calendar", "internaldrive", "textformat")
        val TabNames = listOf("house" to "首页", "search" to "搜索", "settings" to "设置")
        val Swatches = listOf(Color(0xFFE5484D), Color(0xFFF2A20C), Color(0xFF30A46C), Color(0xFF0090FF), Color(0xFF8E4EC6))

        fun topController(): UIViewController? {
            var top = UIApplication.sharedApplication.connectedScenes.filterIsInstance<UIWindowScene>()
                .flatMap { it.windows }.filterIsInstance<UIWindow>().firstOrNull { it.isKeyWindow() }?.rootViewController
            while (top?.presentedViewController != null) top = top.presentedViewController
            return top
        }
    }
}

private class SwipeBack : NSObject(), UIGestureRecognizerDelegateProtocol {
    var navigation: UINavigationController? = null

    override fun gestureRecognizerShouldBegin(gestureRecognizer: UIGestureRecognizer): Boolean = (navigation?.viewControllers?.size ?: 0) > 1
}
