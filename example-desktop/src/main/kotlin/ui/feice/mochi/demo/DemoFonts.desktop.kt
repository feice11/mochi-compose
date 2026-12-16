// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import kotlinx.coroutines.runBlocking
import ui.feice.mochi.demo.resources.Res

private fun bundledFont(name: String, weight: FontWeight) =
    Font(identity = name, getData = { runBlocking { Res.readBytes("files/font/$name.ttf") } }, weight = weight)

internal val demoSans by lazy {
    FontFamily(
        bundledFont("noto_sans_400", FontWeight.Normal),
        bundledFont("noto_sans_500", FontWeight.Medium),
        bundledFont("noto_sans_600", FontWeight.SemiBold),
        bundledFont("noto_sans_700", FontWeight.Bold),
    )
}

internal val demoSerif by lazy {
    FontFamily(
        bundledFont("noto_serif_400", FontWeight.Normal),
        bundledFont("noto_serif_700", FontWeight.Bold),
    )
}

internal val demoMono by lazy {
    FontFamily(Font(identity = "noto_mono", getData = { runBlocking { Res.readBytes("files/font/noto_mono.otf") } }))
}
