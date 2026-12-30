// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.nativelab

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ObjCAction
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSRunLoop
import platform.Foundation.NSRunLoopCommonModes
import platform.Foundation.NSSelectorFromString
import platform.QuartzCore.CADisplayLink
import platform.QuartzCore.CAFrameRateRangeMake
import platform.UIKit.NSTextAlignmentCenter
import platform.UIKit.UIApplication
import platform.UIKit.UIColor
import platform.UIKit.UIFont
import platform.UIKit.UILabel
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.darwin.NSObject

/** 在所有页面上方显示主线程的帧率和最慢一帧，用来找卡顿。 */
internal object FrameMeter {
    var shown by mutableStateOf(false)
        private set
    var locked by mutableStateOf(false)
        private set

    private var link: CADisplayLink? = null
    private var label: UILabel? = null
    private val ticker = Ticker { report(it) }

    fun show(visible: Boolean) {
        if (visible == shown) return
        if (!visible) {
            shown = false
            link?.invalidate()
            link = null
            label?.removeFromSuperview()
            label = null
            return
        }
        val window = keyWindow() ?: return
        shown = true
        val width = window.bounds.useContents { size.width }
        val top = window.safeAreaInsets.useContents { top }
        label = UILabel(frame = CGRectMake((width - 210) / 2, top - 6, 210.0, 20.0)).apply {
            textAlignment = NSTextAlignmentCenter
            font = UIFont.monospacedDigitSystemFontOfSize(11.0, 0.0)
            textColor = UIColor.whiteColor
            backgroundColor = UIColor.blackColor.colorWithAlphaComponent(0.7)
            layer.cornerRadius = 10.0
            clipsToBounds = true
            layer.zPosition = 10_000.0
            window.addSubview(this)
        }
        ticker.reset()
        link = CADisplayLink.displayLinkWithTarget(ticker, NSSelectorFromString("tick:")).also {
            it.addToRunLoop(NSRunLoop.mainRunLoop, NSRunLoopCommonModes)
        }
        applyRate()
    }

    /** 要求屏幕一直以最高刷新率运行，对比它和系统自动调节时的手感。 */
    fun lock(value: Boolean) {
        locked = value
        applyRate()
    }

    private fun applyRate() {
        link?.preferredFrameRateRange = if (locked) CAFrameRateRangeMake(120f, 120f, 120f) else CAFrameRateRangeMake(0f, 0f, 0f)
    }

    private fun report(text: String) {
        label?.text = text
        label?.let { it.superview?.bringSubviewToFront(it) }
    }

    private fun keyWindow(): UIWindow? = UIApplication.sharedApplication.connectedScenes
        .filterIsInstance<UIWindowScene>()
        .flatMap { it.windows }
        .filterIsInstance<UIWindow>()
        .firstOrNull { it.isKeyWindow() }
}

@OptIn(BetaInteropApi::class)
private class Ticker(private val report: (String) -> Unit) : NSObject() {
    private var start = 0.0
    private var last = 0.0
    private var frames = 0
    private var worst = 0.0
    private var late = 0

    fun reset() {
        start = 0.0
        last = 0.0
    }

    @ObjCAction
    fun tick(link: CADisplayLink) {
        val now = link.timestamp
        if (start == 0.0) {
            start = now
            last = now
            return
        }
        val gap = now - last
        last = now
        frames++
        worst = maxOf(worst, gap)
        // 比这一帧应有的时长多出一半以上，就是掉帧
        if (gap > link.duration * 1.5) late++
        if (now - start < 1.0) return
        report("${(frames / (now - start)).toInt()} 帧，最慢 ${(worst * 1000).toInt()} 毫秒，掉帧 $late")
        start = now
        frames = 0
        worst = 0.0
        late = 0
    }
}
