// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.about

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.cinterop.useContents
import platform.CoreMotion.CMMotionManager
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplication
import platform.UIKit.UIInterfaceOrientationLandscapeLeft
import platform.UIKit.UIInterfaceOrientationLandscapeRight
import platform.UIKit.UIInterfaceOrientationPortraitUpsideDown

/**
 * 持续报告手机的受力方向，单位是重力加速度：x 向右、y 向下，跟着屏幕旋转换算。
 * 应用切到后台时系统会自动暂停。模拟器没有加速度计，返回 false。
 */
@Composable
internal fun tiltEffect(enabled: Boolean, onTilt: (x: Float, y: Float) -> Unit): Boolean {
    val report by rememberUpdatedState(onTilt)
    val manager = remember { CMMotionManager() }
    DisposableEffect(manager, enabled) {
        if (enabled && manager.accelerometerAvailable) {
            manager.accelerometerUpdateInterval = 1.0 / 60
            manager.startAccelerometerUpdatesToQueue(NSOperationQueue.mainQueue) { data, _ ->
                data?.acceleration?.useContents {
                    val dx = x.toFloat()
                    val dy = y.toFloat()
                    when (UIApplication.sharedApplication.keyWindow?.windowScene?.interfaceOrientation) {
                        UIInterfaceOrientationLandscapeRight -> report(-dy, -dx)
                        UIInterfaceOrientationLandscapeLeft -> report(dy, dx)
                        UIInterfaceOrientationPortraitUpsideDown -> report(-dx, dy)
                        else -> report(dx, -dy)
                    }
                }
            }
        }
        onDispose { manager.stopAccelerometerUpdates() }
    }
    return enabled && manager.accelerometerAvailable
}
