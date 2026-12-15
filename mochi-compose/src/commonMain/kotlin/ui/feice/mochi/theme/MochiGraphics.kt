// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ui.feice.mochi.utils.supportsBlur

/** 图形档位：中、高、超高。默认 [High]。 */
public enum class MochiGraphicsLevel {
    /** 中：模糊和柔和阴影照常；着色器关闭（融球、玻璃走纯色画法），揭开转场是硬边。省电 */
    Mid,

    /** 高：完整效果。默认 */
    High,

    /** 超高：在高的基础上模糊加强（半径 ×1.5），AndroidX 还会请求屏幕最高刷新率。更耗电 */
    Extra,
}

/**
 * 全局图形档位：库里所有「贵」的画法都按它决定画不画、画多重，同一个档位下整套界面的质感一致。
 * 改 [level] 立即生效（可观察状态），App 自己负责保存。
 *
 * Skia 支持所有图形能力。AndroidX 的 [blur] 和 [shaders] 还受系统版本限制。
 */
public object MochiGraphics {
    public var level: MochiGraphicsLevel by mutableStateOf(MochiGraphicsLevel.High)

    /** 模糊（内容变换、导航栏、出现动画）：每档都有，AndroidX 需 Android 12+ */
    public val blur: Boolean
        get() = supportsBlur

    /** 着色器（融球、玻璃、导航栏融合）：高及以上，AndroidX 需 Android 13+ */
    public val shaders: Boolean
        get() = level >= MochiGraphicsLevel.High && graphicsSupportsShaders

    /** 任意形状的柔和阴影：每档都有，AndroidX 在 Android 9 以下绘制几圈渐淡的环 */
    public val softShadows: Boolean
        get() = supportsSoftShadows

    /** 模糊半径倍数：超高档 1.5 */
    public val blurScale: Float
        get() = if (level == MochiGraphicsLevel.Extra) 1.5f else 1f

    /** 换主题的揭开转场：每档都有 */
    public val reveal: Boolean
        get() = true

    /** 揭开转场的羽化边和光晕：高及以上，中档是清楚的硬边 */
    public val softReveal: Boolean
        get() = level >= MochiGraphicsLevel.High
}
