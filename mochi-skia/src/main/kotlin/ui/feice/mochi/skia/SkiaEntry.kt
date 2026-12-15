// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: MIT

package ui.feice.mochi.skia

import android.app.Activity
import me.earzuchan.hiro.compose.setHiroComposeContent

/** 由宿主在 API 28 及以上调用。content 必须来自重定位后的 desktop 产物。 */
public fun installSkiaContent(activity: Activity, content: MochiContent<Any?>, args: Any?): Unit {
    activity.setHiroComposeContent { content.Content(args) }
}
