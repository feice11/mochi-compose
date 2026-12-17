// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package ui.feice.mochi.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.FontHinting
import androidx.compose.ui.text.FontRasterizationSettings
import androidx.compose.ui.text.FontSmoothing
import androidx.compose.ui.text.PlatformParagraphStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextMotion
import com.sun.jna.Native
import com.sun.jna.Platform
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions
import org.jetbrains.skia.PixelGeometry

/**
 * 探测宿主操作系统的物理 LCD 次像素排列与 ClearType 开关状态：
 * - Windows：通过 `SystemParametersInfoW` 读取系统字体平滑总开关（`SPI_GETFONTSMOOTHING`）、
 *   平滑类型（`SPI_GETFONTSMOOTHINGTYPE == FE_FONTSMOOTHINGCLEARTYPE`）及显示器 RGB/BGR 排列（`SPI_GETFONTSMOOTHINGORIENTATION`）；
 * - macOS：系统自 Mojave 起统一使用灰度平滑，返回 [PixelGeometry.UNKNOWN]；
 * - Linux 等其他桌面：默认采用标准水平 RGB 排列 [PixelGeometry.RGB_H]。
 */
@Suppress("ktlint:standard:function-naming", "ktlint:standard:property-naming")
internal object DesktopClearTypeConfig {
    private const val SPI_GETFONTSMOOTHING = 0x004A
    private const val SPI_GETFONTSMOOTHINGTYPE = 0x200A
    private const val SPI_GETFONTSMOOTHINGORIENTATION = 0x2012
    private const val FE_FONTSMOOTHINGCLEARTYPE = 0x0002
    private const val FE_FONTSMOOTHINGORIENTATIONBGR = 0x0000

    private interface ClearTypeUser32 : StdCallLibrary {
        fun SystemParametersInfoW(uiAction: Int, uiParam: Int, pvParam: IntByReference, fWinIni: Int): Boolean
    }

    private val user32: ClearTypeUser32? by lazy {
        if (Platform.isWindows()) {
            runCatching {
                Native.load("user32", ClearTypeUser32::class.java, W32APIOptions.DEFAULT_OPTIONS)
            }.getOrNull()
        } else {
            null
        }
    }

    val systemPixelGeometry: PixelGeometry by lazy {
        querySystemPixelGeometry()
    }

    val isSubpixelSupported: Boolean
        get() = systemPixelGeometry != PixelGeometry.UNKNOWN

    internal fun querySystemPixelGeometry(): PixelGeometry {
        if (Platform.isMac()) return PixelGeometry.UNKNOWN
        if (!Platform.isWindows()) return PixelGeometry.RGB_H
        val api = user32 ?: return PixelGeometry.RGB_H
        return runCatching {
            val smoothing = IntByReference(1)
            if (api.SystemParametersInfoW(SPI_GETFONTSMOOTHING, 0, smoothing, 0) && smoothing.value == 0) {
                return@runCatching PixelGeometry.UNKNOWN
            }
            val type = IntByReference(FE_FONTSMOOTHINGCLEARTYPE)
            if (api.SystemParametersInfoW(SPI_GETFONTSMOOTHINGTYPE, 0, type, 0) && type.value != FE_FONTSMOOTHINGCLEARTYPE) {
                return@runCatching PixelGeometry.UNKNOWN
            }
            val orient = IntByReference(1)
            if (api.SystemParametersInfoW(SPI_GETFONTSMOOTHINGORIENTATION, 0, orient, 0) &&
                orient.value == FE_FONTSMOOTHINGORIENTATIONBGR
            ) {
                PixelGeometry.BGR_H
            } else {
                PixelGeometry.RGB_H
            }
        }.getOrDefault(PixelGeometry.RGB_H)
    }
}

@OptIn(ExperimentalTextApi::class)
private val clearTypeStaticParagraphStyle: PlatformParagraphStyle by lazy {
    PlatformParagraphStyle(
        FontRasterizationSettings(
            smoothing = FontSmoothing.SubpixelAntiAlias,
            hinting = if (Platform.isWindows()) FontHinting.Normal else FontHinting.Slight,
            subpixelPositioning = true,
            autoHintingForced = false,
        ),
    )
}

@OptIn(ExperimentalTextApi::class)
private val clearTypeAnimatedParagraphStyle: PlatformParagraphStyle by lazy {
    PlatformParagraphStyle(
        FontRasterizationSettings(
            smoothing = FontSmoothing.SubpixelAntiAlias,
            hinting = FontHinting.Slight,
            subpixelPositioning = true,
            autoHintingForced = false,
        ),
    )
}

/**
 * 桌面端次像素锐利文字（ClearType）的平台默认开关：Windows 默认开启（`true`），macOS、Linux 等其他系统默认关闭（`false`）。
 */
public val isMochiDesktopSubpixelTextDefault: Boolean
    get() = Platform.isWindows()

/**
 * 控制当前组合树是否启用桌面端 ClearType 次像素文字光栅化；运行时切换即时重排文本样式。
 */
public val LocalMochiDesktopSubpixelText: ProvidableCompositionLocal<Boolean> = compositionLocalOf {
    isMochiDesktopSubpixelTextDefault
}

internal fun TextStyle.withDesktopRasterization(subpixelEnabled: Boolean): TextStyle {
    // 尊重调用方已显式传入的自定义 PlatformParagraphStyle；关闭次像素开关时保持 Compose 默认灰度抗锯齿样式
    if (platformStyle?.paragraphStyle != null || !subpixelEnabled) return this
    val targetParagraph = if (textMotion == TextMotion.Animated) {
        clearTypeAnimatedParagraphStyle
    } else {
        clearTypeStaticParagraphStyle
    }
    return copy(
        platformStyle = PlatformTextStyle(
            spanStyle = platformStyle?.spanStyle,
            paragraphStyle = targetParagraph,
        ),
    )
}

internal fun MochiTextStyles.withDesktopRasterization(subpixelEnabled: Boolean): MochiTextStyles {
    if (!subpixelEnabled) return this
    return copy(
        displayLarge = displayLarge.withDesktopRasterization(true),
        displayMedium = displayMedium.withDesktopRasterization(true),
        displaySmall = displaySmall.withDesktopRasterization(true),
        headlineLarge = headlineLarge.withDesktopRasterization(true),
        headlineMedium = headlineMedium.withDesktopRasterization(true),
        headlineSmall = headlineSmall.withDesktopRasterization(true),
        titleLarge = titleLarge.withDesktopRasterization(true),
        titleMedium = titleMedium.withDesktopRasterization(true),
        titleSmall = titleSmall.withDesktopRasterization(true),
        bodyLarge = bodyLarge.withDesktopRasterization(true),
        bodyMedium = bodyMedium.withDesktopRasterization(true),
        bodySmall = bodySmall.withDesktopRasterization(true),
        labelLarge = labelLarge.withDesktopRasterization(true),
        labelMedium = labelMedium.withDesktopRasterization(true),
        labelSmall = labelSmall.withDesktopRasterization(true),
        largeTitle = largeTitle.withDesktopRasterization(true),
        navTitle = navTitle.withDesktopRasterization(true),
        body = body.withDesktopRasterization(true),
        subhead = subhead.withDesktopRasterization(true),
        footnote = footnote.withDesktopRasterization(true),
    )
}

/**
 * 桌面端文字光栅化主题入口：
 * - [subpixelText] 默认在 Windows 开启、其他系统关闭；开启且窗口不透明、系统支持 ClearType 时注入 LCD 次像素抗锯齿与字阶 Hinting；
 * - [subpixelText] 为 `false`、透明窗口或系统关闭 ClearType 时回退至 Compose 默认灰度抗锯齿，运行时切换即时生效。
 */
@Composable
public fun ProvideMochiDesktopTypography(
    subpixelText: Boolean = LocalMochiDesktopSubpixelText.current,
    windowTransparent: Boolean = false,
    content: @Composable () -> Unit,
) {
    val effectiveSubpixel = subpixelText && !windowTransparent && DesktopClearTypeConfig.isSubpixelSupported
    val baseStyles = LocalMochiTextStyles.current
    val baseDefaultText = LocalTextStyle.current
    val desktopStyles = remember(baseStyles, effectiveSubpixel) {
        baseStyles.withDesktopRasterization(effectiveSubpixel)
    }
    val desktopDefaultText = remember(baseDefaultText, effectiveSubpixel) {
        baseDefaultText.withDesktopRasterization(effectiveSubpixel)
    }
    CompositionLocalProvider(
        LocalMochiDesktopSubpixelText provides subpixelText,
        LocalMochiTextStyles provides desktopStyles,
        LocalTextStyle provides desktopDefaultText,
        content = content,
    )
}
