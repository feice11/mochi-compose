// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.platform

import kotlinx.cinterop.interpretObjCPointer
import kotlinx.cinterop.objcPtr
import platform.CoreGraphics.CGBitmapContextCreate
import platform.CoreGraphics.CGBitmapContextCreateImage
import platform.CoreGraphics.CGColorSpaceCreateDeviceRGB
import platform.CoreGraphics.CGContextFillRect
import platform.CoreGraphics.CGContextSetRGBFillColor
import platform.CoreGraphics.CGImageAlphaInfo
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSClassFromString
import platform.Foundation.NSSelectorFromString
import platform.Foundation.setValue
import platform.QuartzCore.CAGradientLayer
import platform.UIKit.UIBlurEffect
import platform.UIKit.UIBlurEffectStyle
import platform.UIKit.UIColor
import platform.UIKit.UIView
import platform.UIKit.UIVisualEffectView
import platform.darwin.NSObject

/** 整块强度相同的系统模糊。 */
internal fun evenBlurView(): UIView = UIVisualEffectView(
    effect = UIBlurEffect.effectWithStyle(UIBlurEffectStyle.UIBlurEffectStyleSystemUltraThinMaterial),
)

/** 只用公开接口：普通模糊叠一层渐变遮罩，越往下越淡。 */
internal class MaskedBlurView : UIView(frame = CGRectMake(0.0, 0.0, 100.0, 100.0)) {
    private val layers = List(2) { evenBlurView() }
    private val masks = List(2) { index ->
        CAGradientLayer().apply {
            colors = listOf(UIColor.blackColor, UIColor.blackColor, UIColor.clearColor).map { interpretObjCPointer<Any>(it.CGColor!!.rawValue) }
            locations = if (index == 0) listOf(0.0, 0.45, 1.0) else listOf(0.0, 0.1, 0.65)
        }
    }

    init {
        userInteractionEnabled = false
        layers.forEachIndexed { index, view ->
            val mask = UIView(frame = CGRectMake(0.0, 0.0, 100.0, 100.0))
            mask.layer.addSublayer(masks[index])
            view.maskView = mask
            addSubview(view)
        }
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        layers.forEachIndexed { index, view ->
            view.setFrame(bounds)
            view.maskView?.setFrame(bounds)
            masks[index].frame = bounds
        }
    }
}

/**
 * 系统自己用的渐变模糊，每个位置的模糊强度不同。属于私有接口，上架有被拒的风险。
 * 系统里找不到它时返回 `null`，由调用方换用 [MaskedBlurView]。
 */
internal fun variableBlurView(radius: Double): UIView? {
    // 类对象也能接收消息，按普通对象看待才能调用没有公开的类方法
    val type = NSClassFromString("CAFilter")?.let { interpretObjCPointer<NSObject>(it.objcPtr()) } ?: return null
    val create = NSSelectorFromString("filterWithType:")
    if (!type.respondsToSelector(create)) return null
    val filter = type.performSelector(create, withObject = "variableBlur") as? NSObject ?: return null
    val mask = gradientMask() ?: return null
    filter.setValue(radius, forKey = "inputRadius")
    filter.setValue(mask, forKey = "inputMaskImage")
    filter.setValue(true, forKey = "inputNormalizeEdges")
    val view = UIVisualEffectView(effect = UIBlurEffect.effectWithStyle(UIBlurEffectStyle.UIBlurEffectStyleRegular))
    val parts = view.subviews.filterIsInstance<UIView>()
    val backdrop = parts.firstOrNull() ?: return null
    backdrop.layer.setValue(listOf(filter), forKey = "filters")
    parts.drop(1).forEach { it.alpha = 0.0 }
    view.userInteractionEnabled = false
    return view
}

/** 上端不透明、下端透明的窄图，系统按它的透明度决定各处的模糊强度。 */
private fun gradientMask(): Any? {
    val height = 128
    val space = CGColorSpaceCreateDeviceRGB()
    val context = CGBitmapContextCreate(null, 4u, height.toULong(), 8u, 16u, space, CGImageAlphaInfo.kCGImageAlphaPremultipliedLast.value)
        ?: return null
    for (row in 0 until height) {
        val t = row / (height - 1.0)
        // 位图原点在左下角，row 越大越靠上
        CGContextSetRGBFillColor(context, 0.0, 0.0, 0.0, t * t * (3 - 2 * t))
        CGContextFillRect(context, CGRectMake(0.0, row.toDouble(), 4.0, 1.0))
    }
    val image = CGBitmapContextCreateImage(context) ?: return null
    return interpretObjCPointer<Any>(image.rawValue)
}
