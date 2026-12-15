// Copyright 2026, mochi-compose contributors

package me.earzuchan.hiro.compose

import android.app.Activity
import android.view.View
import androidx.compose.runtime.Composable

fun Activity.setHiroComposeContent(content: @Composable () -> Unit) = setHiroComposeContent(HiroComposeConfiguration.DEFAULT, content)

fun Activity.setHiroComposeContent(configuration: HiroComposeConfiguration, content: @Composable () -> Unit): HiroComposeView {
    val composeView = HiroComposeView(this, configuration, ACTIVITY_CONTENT_SAVED_STATE_KEY)
    // 重定位后没有 AAR 的 R 类。恢复状态仍使用上面的固定 key。
    composeView.id = View.generateViewId()
    composeView.setContent(content)
    setContentView(composeView)
    return composeView
}
private const val ACTIVITY_CONTENT_SAVED_STATE_KEY = "activity-content"
