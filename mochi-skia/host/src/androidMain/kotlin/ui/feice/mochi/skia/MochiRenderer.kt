// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.skia

import android.app.Activity
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent

/** Rendering policy for [setMochiContent]. */
public enum class MochiRenderer {
    /** Use Skia on API 28–32 and AndroidX on all other versions. */
    Auto,

    /** Use the Android Compose runtime and platform effects. */
    AndroidX,

    /** Use the GLES renderer. Requires API 28 or newer. */
    Skia,
}

internal fun MochiRenderer.resolve(sdk: Int): MochiRenderer = when (this) {
    MochiRenderer.Auto -> if (sdk in 28..32) MochiRenderer.Skia else MochiRenderer.AndroidX

    MochiRenderer.AndroidX -> this

    MochiRenderer.Skia -> {
        require(sdk >= 28) { "Mochi Skia requires API 28 or newer" }
        this
    }
}

/**
 * Installs the selected copy of the [content] singleton and returns the active renderer.
 * Pass only shared types in [args]. The Skia composition runs off the Android main thread.
 */
public fun <T> ComponentActivity.setMochiContent(
    content: MochiContent<T>,
    args: T,
    renderer: MochiRenderer = MochiRenderer.Auto,
): MochiRenderer {
    val selected = renderer.resolve(Build.VERSION.SDK_INT)
    if (selected == MochiRenderer.Skia) {
        installSkia(this, content.javaClass.name, args)
    } else {
        setContent { content.Content(args) }
    }
    return selected
}

// 两套 Composer 的类型不同。只在启动时查找另一份单例，后续重组直接调用该端的接口。
private const val Prefix = "ui.feice.mochi.skia.shaded."

private fun installSkia(activity: Activity, entry: String, args: Any?) {
    val content = Class.forName(Prefix + entry).getField("INSTANCE").get(null)
    val contract = Class.forName(Prefix + MochiContent::class.java.name)
    Class.forName(Prefix + "ui.feice.mochi.skia.SkiaEntryKt")
        .getMethod("installSkiaContent", Activity::class.java, contract, Any::class.java)
        .invoke(null, activity, content, args)
}
