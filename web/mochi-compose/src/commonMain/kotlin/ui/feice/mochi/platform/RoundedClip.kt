// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.platform

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip as clipToShape
import androidx.compose.ui.graphics.Shape

/**
 * 网页版的圆角裁切，构建时替换各处的 `Modifier.clip`。浏览器里的 Skia 按连续圆角的曲线裁切时，每一帧都要用处理器
 * 重画整块遮罩再上传，手机上滚动列表会明显掉帧。圆角矩形的裁切由显卡直接完成，
 * 代价是裁切处的圆角按普通圆弧画，曲率不再连续。
 */
public fun Modifier.clip(shape: Shape): Modifier = clipToShape(
    if (shape is CornerBasedShape && shape !is RoundedCornerShape) {
        RoundedCornerShape(shape.topStart, shape.topEnd, shape.bottomEnd, shape.bottomStart)
    } else {
        shape
    },
)
