// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nativecompat

internal expect fun userLocaleTag(): String

/** 读取系统区域设置；`type` 是 Win32 的 `LOCALE_*` 常量。 */
internal expect fun localeInfo(tag: String, type: Int): String

/** 本地时间：年、月（从 1 起）、日、时、分、秒。 */
internal expect fun localDateTime(): IntArray

internal expect fun monotonicNanos(): Long

internal expect fun identityOf(value: Any): Int

internal expect class WeakRef<T : Any>(value: T) {
    val value: T?
}

internal object LocaleInfo {
    const val Decimal = 0x0E
    const val Thousand = 0x0F
    const val ShortDate = 0x1F
    const val Am = 0x28
    const val Pm = 0x29
    const val AbbreviatedMonday = 0x31
    const val January = 0x38
    const val ShortTime = 0x79
    const val FirstDayOfWeek = 0x100C
}
