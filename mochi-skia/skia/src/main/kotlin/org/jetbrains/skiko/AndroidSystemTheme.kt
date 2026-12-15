// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:JvmName("SystemTheme_awtKt")

package org.jetbrains.skiko

import android.content.res.Configuration
import android.content.res.Resources

// Hiro 向场景提供当前窗口的主题。CMP 在场景外读取默认值时仍会调用 desktop 的这个 JVM 入口。
internal fun getCurrentSystemTheme(): SystemTheme =
    when (Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) {
        Configuration.UI_MODE_NIGHT_YES -> SystemTheme.DARK
        Configuration.UI_MODE_NIGHT_NO -> SystemTheme.LIGHT
        else -> SystemTheme.UNKNOWN
    }
