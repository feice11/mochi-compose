// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import ui.feice.mochi.demo.resources.Res

// 保留演示页面和 Android 基准测试使用的整数键。
internal object R {
    val drawable = Drawables

    object Drawables {
        const val avatar_feice = 0
        const val photo_blood_oranges = 1
        const val photo_blueberries = 2
        const val photo_bumblebee = 3
        const val photo_jellyfish = 4
        const val photo_kingfisher = 5
        const val photo_ladybug = 6
        const val photo_lemons = 7
        const val photo_lorikeet = 8
        const val photo_macarons = 9
        const val photo_strawberries = 10
    }
}

private val photoNames = mapOf(
    R.drawable.avatar_feice to "avatar_feice",
    R.drawable.photo_blood_oranges to "photo_blood_oranges",
    R.drawable.photo_blueberries to "photo_blueberries",
    R.drawable.photo_bumblebee to "photo_bumblebee",
    R.drawable.photo_jellyfish to "photo_jellyfish",
    R.drawable.photo_kingfisher to "photo_kingfisher",
    R.drawable.photo_ladybug to "photo_ladybug",
    R.drawable.photo_lemons to "photo_lemons",
    R.drawable.photo_lorikeet to "photo_lorikeet",
    R.drawable.photo_macarons to "photo_macarons",
    R.drawable.photo_strawberries to "photo_strawberries",
)

internal suspend fun demoPhotoBytes(resId: Int) =
    Res.readBytes("files/drawable-nodpi/${photoNames.getValue(resId)}.webp")
