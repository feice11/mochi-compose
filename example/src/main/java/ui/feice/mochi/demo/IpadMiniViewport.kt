// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import ui.feice.mochi.utils.LocalMochiIgnoreStatusBarInsets
import ui.feice.mochi.utils.LocalMochiViewportBounds

internal const val supportsTabletPreview = true

/** 系统开发者选项中的最小宽度。输入法弹出时不根据键盘剩余高度重新判断。 */
@Composable
internal fun systemSmallestWidth(): Int {
    val config = LocalConfiguration.current
    if (config.smallestScreenWidthDp > 0) return config.smallestScreenWidthDp
    val size = LocalWindowInfo.current.containerSize
    return (minOf(size.width, size.height) / LocalDensity.current.density).roundToInt()
}

@Composable
internal fun DemoViewport(layout: DemoLayout, widthOverride: Int?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    // 分开两套导航状态，避免把手机路由栈当成平板卡片栈。
    key(layout) {
        if (layout == DemoLayout.Simulated) {
            IpadMiniViewport(modifier, content)
        } else {
            val config = LocalConfiguration.current
            val density = LocalDensity.current
            val size = LocalWindowInfo.current.containerSize
            val custom = widthOverride?.takeIf { it in SmallestWidthRange && size.width > 0 && size.height > 0 }
            val scale = if (custom != null) minOf(size.width, size.height).toFloat() / custom else density.density
            val effectiveDensity = remember(density, scale) { Density(scale, density.fontScale) }
            val effectiveConfig = remember(config, custom, size, scale) {
                if (custom == null) {
                    config
                } else {
                    Configuration(config).apply {
                        screenWidthDp = (size.width / scale).roundToInt()
                        screenHeightDp = (size.height / scale).roundToInt()
                        smallestScreenWidthDp = custom
                        densityDpi = (scale * 160f).roundToInt()
                    }
                }
            }
            CompositionLocalProvider(
                LocalDensity provides effectiveDensity,
                LocalConfiguration provides effectiveConfig,
            ) {
                Box(modifier.fillMaxSize()) { content() }
            }
        }
    }
}

private const val IpadMiniLongPt = 1133f
private const val IpadMiniShortPt = 744f

/**
 * 强制以 iPad mini 第 6 代比例（横屏 `1133 × 744 dp`、竖屏 `744 × 1133 dp`，平板最小宽度 `744 dp`）居中渲染应用，
 * 超出比例的区域留纯黑边（在 16:9 / 20:9 手机横屏及模拟器上左右留黑边），并同步缩放 [LocalDensity]、
 * [LocalConfiguration]、[LocalWindowInfo] 与窗口级浮层边界 [LocalMochiViewportBounds]，保证在手机上也能 1:1 验收平板布局。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun IpadMiniViewport(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val hostDensity = LocalDensity.current
    val baseConfig = LocalConfiguration.current
    val hostWindowInfo = LocalWindowInfo.current

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        val hostW = constraints.maxWidth.coerceAtLeast(1)
        val hostH = constraints.maxHeight.coerceAtLeast(1)
        // 模拟视口内没有第二条状态栏。先在宿主像素坐标中为真实系统栏留出位置。
        val safe = WindowInsets.statusBars.union(WindowInsets.navigationBars).union(WindowInsets.displayCutout)
        val top = safe.getTop(hostDensity)
        val bottom = safe.getBottom(hostDensity)
        val availableH = (hostH - top - bottom).coerceAtLeast(1)
        val isLandscape = hostW >= hostH
        val targetWDp = if (isLandscape) IpadMiniLongPt else IpadMiniShortPt
        val targetHDp = if (isLandscape) IpadMiniShortPt else IpadMiniLongPt

        val scale = minOf(hostW / targetWDp, availableH / targetHDp).coerceAtLeast(0.1f)
        val vpW = (targetWDp * scale).roundToInt().coerceIn(1, hostW)
        val vpH = (targetHDp * scale).roundToInt().coerceIn(1, availableH)
        val vpX = ((hostW - vpW) / 2).coerceAtLeast(0)
        val vpY = top + (availableH - vpH) / 2
        val rightBarPx = (hostW - vpX - vpW).coerceAtLeast(0)
        val bottomBarPx = (hostH - vpY - vpH).coerceAtLeast(0)

        val consumedHostPadding = with(hostDensity) {
            PaddingValues(
                start = vpX.toDp(),
                top = vpY.toDp(),
                end = rightBarPx.toDp(),
                bottom = bottomBarPx.toDp(),
            )
        }
        val virtualDensity = remember(scale, hostDensity.fontScale) {
            Density(density = scale, fontScale = hostDensity.fontScale)
        }
        val ipadConfig = remember(baseConfig, isLandscape, scale) {
            Configuration(baseConfig).apply {
                screenWidthDp = targetWDp.roundToInt()
                screenHeightDp = targetHDp.roundToInt()
                smallestScreenWidthDp = IpadMiniShortPt.roundToInt()
                densityDpi = (scale * 160f).roundToInt().coerceAtLeast(72)
                orientation = if (isLandscape) Configuration.ORIENTATION_LANDSCAPE else Configuration.ORIENTATION_PORTRAIT
            }
        }
        val viewportBounds = remember(vpX, vpY, vpW, vpH) {
            IntRect(vpX, vpY, vpX + vpW, vpY + vpH)
        }
        val viewportWindowInfo = remember(hostWindowInfo, vpW, vpH) {
            object : WindowInfo by hostWindowInfo {
                override val containerSize: IntSize
                    get() = IntSize(vpW, vpH)
            }
        }

        Box(
            Modifier
                .offset { IntOffset(vpX, vpY) }
                .size(with(hostDensity) { vpW.toDp() }, with(hostDensity) { vpH.toDp() })
                .consumeWindowInsets(consumedHostPadding)
                .consumeWindowInsets(
                    WindowInsets.statusBars
                        .union(WindowInsets.statusBarsIgnoringVisibility)
                        .union(WindowInsets.displayCutout),
                )
                .clipToBounds(),
        ) {
            CompositionLocalProvider(
                LocalDensity provides virtualDensity,
                LocalConfiguration provides ipadConfig,
                LocalWindowInfo provides viewportWindowInfo,
                LocalMochiViewportBounds provides viewportBounds,
                LocalMochiIgnoreStatusBarInsets provides true,
            ) {
                Box(Modifier.size(targetWDp.dp, targetHDp.dp)) {
                    content()
                }
            }
        }
    }
}
