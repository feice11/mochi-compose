// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.uikit.LocalUIViewController
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSData
import platform.Foundation.NSProcessInfo
import platform.Foundation.create
import platform.UIKit.UIAction
import platform.UIKit.UIButton
import platform.UIKit.UIImage
import platform.UIKit.UIImageRenderingMode
import platform.UIKit.UIMenu
import platform.UIKit.UIMenuElement
import platform.UIKit.UIMenuElementAttributesDestructive
import platform.UIKit.UIMenuElementAttributesDisabled
import platform.UIKit.UIMenuElementState
import platform.UIKit.UIMenuOptionsDestructive
import platform.UIKit.UIMenuOptionsDisplayInline
import platform.UIKit.UIView
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.addChildViewController
import platform.UIKit.didMoveToParentViewController
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.platform.LocalMochiSystemMenu

/** 液态玻璃和按钮主动弹出菜单都需要 iOS 26，更早的系统继续自己画。 */
private val available: Boolean = NSProcessInfo.processInfo.operatingSystemVersion.useContents { majorVersion } >= 26

@Composable
internal actual fun systemMenuHost(): SystemMenuHost? = if (available && LocalMochiSystemMenu.current) IosMenuHost else null

private object IosMenuHost : SystemMenuHost {
    /** 弹出菜单时用来定位的透明按钮，每次弹出换一个新的。 */
    private var anchor: UIButton? = null
    private var round = 0
    private var holder: UIWindow? = null

    @Composable
    override fun Present(request: SystemMenuRequest?, onPresented: () -> Unit) {
        if (request == null) return
        val icons = remember(request.items) { request.items.withIcons() }
        val layers = icons.associateWith { rememberGraphicsLayer() }
        icons.forEach { item -> IconCapture(item, layers.getValue(item)) }
        val controller = LocalUIViewController.current
        val density = LocalDensity.current.density
        val current by rememberUpdatedState(request)
        val finish by rememberUpdatedState(onPresented)
        LaunchedEffect(Unit) {
            // 等图标画出第一帧再取图
            if (layers.isNotEmpty()) repeat(2) { withFrameNanos {} }
            val images = layers.mapNotNull { (item, layer) -> layer.toMenuImage(density)?.let { item to it } }.toMap()
            val window = controller.view.window
            platform.Foundation.NSLog("MOCHI round=$round os=${NSProcessInfo.processInfo.operatingSystemVersionString} vc=${controller}")
            val home = when (round % 4) {
                1 -> window?.windowScene?.let { scene ->
                    val top = MenuWindow(scene)
                    top.rootViewController = UIViewController(nibName = null, bundle = null)
                    top.windowLevel = window.windowLevel + 1.0
                    top.hidden = false
                    holder = top
                    top.rootViewController?.view
                }
                2 -> window?.rootViewController?.let { root ->
                    val child = IsolatedController()
                    root.addChildViewController(child)
                    child.view.setFrame(root.view.bounds)
                    root.view.addSubview(child.view)
                    child.didMoveToParentViewController(root)
                    child.view
                }
                else -> window?.rootViewController?.view
            }
            home?.let { show(it, current, images, density) }
            finish()
        }
    }

    private fun show(window: UIView, request: SystemMenuRequest, images: Map<MochiItem, UIImage>, density: Float) {
        anchor?.removeFromSuperview()
        val rect = request.anchor()
        val button = UIButton(
            frame = CGRectMake(
                (rect.left / density).toDouble(),
                (rect.top / density).toDouble(),
                (rect.width / density).toDouble(),
                (rect.height / density).toDouble(),
            ),
        )
        button.menu = UIMenu.menuWithTitle(
            request.header.orEmpty(),
            children = request.items.toElements(images, request.selectedIndex, request.onItemClick),
        )
        button.showsMenuAsPrimaryAction = true
        val way = round % 4
        round++
        window.addSubview(button)
        button.layoutIfNeeded()
        button.performPrimaryAction()
        platform.darwin.dispatch_after(
            platform.darwin.dispatch_time(platform.darwin.DISPATCH_TIME_NOW, 600_000_000L),
            platform.darwin.dispatch_get_main_queue(),
        ) {
            fun find(view: UIView): UIView? = if (view.isFirstResponder()) view else view.subviews.firstNotNullOfOrNull { find(it as UIView) }
            val windows = platform.UIKit.UIApplication.sharedApplication.connectedScenes.filterIsInstance<platform.UIKit.UIWindowScene>().flatMap { it.windows }
            val first = windows.firstNotNullOfOrNull { find(it as UIView) }
            platform.Foundation.NSLog("MOCHI way=$way first=$first")
            platform.Foundation.NSLog("MOCHI way=$way parents=${generateSequence(first?.superview) { it.superview }.take(6).map { it.toString().take(40) }.toList()}")
            if (way == 3) first?.resignFirstResponder()
            button.userInteractionEnabled = false
        }
        anchor = button
    }
}

private class MenuWindow(scene: platform.UIKit.UIWindowScene) : UIWindow(windowScene = scene) {
    override fun hitTest(point: kotlinx.cinterop.CValue<platform.CoreGraphics.CGPoint>, withEvent: platform.UIKit.UIEvent?): UIView? =
        super.hitTest(point, withEvent)?.takeIf { it != rootViewController?.view }
}

private class IsolatedController : UIViewController(nibName = null, bundle = null) {
    override fun nextResponder(): platform.UIKit.UIResponder? = view.window
}

/** 按分隔线分成几组，系统会在组之间画线。 */
private fun List<MochiItem>.toElements(images: Map<MochiItem, UIImage>, selectedIndex: Int, onClick: (Int) -> Unit): List<UIMenuElement> {
    val groups = mutableListOf(mutableListOf<UIMenuElement>())
    forEachIndexed { index, item ->
        if (item.divider && index > 0) groups += mutableListOf<UIMenuElement>()
        groups.last() += item.toElement(images, item.checked || index == selectedIndex) { onClick(index) }
    }
    if (groups.size == 1) return groups.single()
    return groups.map { UIMenu.menuWithTitle("", image = null, identifier = null, options = UIMenuOptionsDisplayInline, children = it) }
}

private fun MochiItem.toElement(images: Map<MochiItem, UIImage>, selected: Boolean, onSelect: () -> Unit): UIMenuElement {
    val children = submenu
    if (children != null) {
        return UIMenu.menuWithTitle(
            label,
            image = images[this],
            identifier = null,
            options = if (destructive) UIMenuOptionsDestructive else 0uL,
            children = children.toElements(images, -1) {},
        )
    }
    return UIAction.actionWithTitle(label, image = images[this], identifier = null) {
        onClick?.invoke()
        onSelect()
    }.apply {
        state = if (selected) UIMenuElementState.UIMenuElementStateOn else UIMenuElementState.UIMenuElementStateOff
        attributes = (if (destructive) UIMenuElementAttributesDestructive else 0uL) or
            (if (itemEnabled) 0uL else UIMenuElementAttributesDisabled)
    }
}

private fun List<MochiItem>.withIcons(): List<MochiItem> = flatMap { item ->
    listOf(item).filter { it.icon != null } + item.submenu?.withIcons().orEmpty()
}

/** 把图标画进 [layer]，页面上看不到，也不占位置。 */
@Composable
private fun IconCapture(item: MochiItem, layer: GraphicsLayer) {
    Box(
        Modifier
            .layout { measurable, _ ->
                val placeable = measurable.measure(androidx.compose.ui.unit.Constraints())
                layout(0, 0) { placeable.place(0, 0) }
            }
            .drawWithContent { layer.record { this@drawWithContent.drawContent() } },
    ) { item.icon?.invoke(Color.Black) }
}

/** 转成系统图标。只取形状，颜色由系统决定。 */
private suspend fun GraphicsLayer.toMenuImage(scale: Float): UIImage? {
    if (size.width <= 0 || size.height <= 0) return null
    val bytes = Image.makeFromBitmap(toImageBitmap().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)?.bytes ?: return null
    val data = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
    return UIImage.imageWithData(data, scale.toDouble())?.imageWithRenderingMode(UIImageRenderingMode.UIImageRenderingModeAlwaysTemplate)
}
