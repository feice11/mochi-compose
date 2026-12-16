// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

internal val demoSans by lazy {
    FontFamily(
        Font(R.font.noto_sans_400, FontWeight.Normal),
        Font(R.font.noto_sans_500, FontWeight.Medium),
        Font(R.font.noto_sans_600, FontWeight.SemiBold),
        Font(R.font.noto_sans_700, FontWeight.Bold),
    )
}

internal val demoSerif by lazy {
    FontFamily(
        Font(R.font.noto_serif_400, FontWeight.Normal),
        Font(R.font.noto_serif_700, FontWeight.Bold),
    )
}

internal val demoMono by lazy { FontFamily(Font(R.font.noto_mono)) }
