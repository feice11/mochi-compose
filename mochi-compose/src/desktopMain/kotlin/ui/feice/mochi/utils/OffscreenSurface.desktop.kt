// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import org.jetbrains.skia.Surface

/**
 * 背景取样的离屏画布。宿主能拿到显卡上下文时在这里登记，取样全程留在显存里；
 * 没有登记或显卡建不出来时用内存画布，每帧要把结果重新上传一次。
 */
internal object OffscreenSurfaces {
    var gpu: ((width: Int, height: Int) -> Surface?)? = null

    fun make(width: Int, height: Int): Surface = gpu?.invoke(width, height) ?: Surface.makeRasterN32Premul(width, height)
}
