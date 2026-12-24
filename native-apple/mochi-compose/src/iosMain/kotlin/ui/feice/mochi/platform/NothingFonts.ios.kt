// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nothing

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font as SkiaFont
import ui.feice.mochi.platform.readBundledResource

private val interBytes by lazy { readBundledResource("font/nothing_inter.ttf") }
private val dotBytes by lazy { readBundledResource("font/nothing_dot.otf") }

@OptIn(ExperimentalTextApi::class)
internal actual fun nothingInterFont(weight: FontWeight, settings: FontVariation.Settings): Font = SkiaFont(
    identity = "mochi-nothing-inter-${weight.weight}",
    getData = { interBytes },
    weight = weight,
    variationSettings = settings,
)

@OptIn(ExperimentalTextApi::class)
internal actual fun nothingDotFont(): Font = SkiaFont(
    identity = "mochi-nothing-dot",
    getData = { dotBytes },
    variationSettings = FontVariation.Settings(),
)
