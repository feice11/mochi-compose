// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nativecompat

import kotlin.native.identityHashCode
import kotlin.native.ref.WeakReference
import kotlinx.cinterop.toKString
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarIdentifierGregorian
import platform.Foundation.NSCalendarUnitDay
import platform.Foundation.NSCalendarUnitHour
import platform.Foundation.NSCalendarUnitMinute
import platform.Foundation.NSCalendarUnitMonth
import platform.Foundation.NSCalendarUnitSecond
import platform.Foundation.NSCalendarUnitYear
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSDateFormatterNoStyle
import platform.Foundation.NSDateFormatterShortStyle
import platform.Foundation.NSLocale
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterDecimalStyle
import platform.Foundation.NSString
import platform.Foundation.decomposedStringWithCanonicalMapping
import platform.Foundation.decomposedStringWithCompatibilityMapping
import platform.Foundation.precomposedStringWithCanonicalMapping
import platform.Foundation.precomposedStringWithCompatibilityMapping
import platform.Foundation.preferredLanguages
import platform.posix.CLOCK_UPTIME_RAW
import platform.posix.clock_gettime_nsec_np
import platform.posix.getenv

public actual fun userLocaleTag(): String = NSLocale.preferredLanguages.firstOrNull() as? String ?: "en-US"

/** 兼容代码以 Win32 的 `LOCALE_*` 常量区分要读的内容，这里换成 iOS 的格式化器。 */
public actual fun localeInfo(tag: String, type: Int): String {
    val dates = NSDateFormatter().apply { locale = NSLocale(tag) }
    return when (type) {
        LocaleInfo.Decimal -> numberFormatter(tag).decimalSeparator

        LocaleInfo.Thousand -> numberFormatter(tag).groupingSeparator

        LocaleInfo.ShortDate -> dates.pattern(date = true)

        LocaleInfo.ShortTime -> dates.pattern(date = false)

        LocaleInfo.Am -> dates.AMSymbol

        LocaleInfo.Pm -> dates.PMSymbol

        // Win32 以 0 表示周一，iOS 以 1 表示周日
        LocaleInfo.FirstDayOfWeek -> {
            val calendar = NSCalendar(NSCalendarIdentifierGregorian).apply { locale = NSLocale(tag) }
            ((calendar.firstWeekday.toInt() + 5) % 7).toString()
        }

        in LocaleInfo.AbbreviatedMonday until LocaleInfo.AbbreviatedMonday + 7 ->
            dates.shortStandaloneWeekdaySymbols[(type - LocaleInfo.AbbreviatedMonday + 1) % 7] as String

        in LocaleInfo.January until LocaleInfo.January + 12 ->
            dates.standaloneMonthSymbols[type - LocaleInfo.January] as String

        in AbbreviatedJanuary until AbbreviatedJanuary + 12 ->
            dates.shortMonthSymbols[type - AbbreviatedJanuary] as String

        else -> ""
    }
}

private const val AbbreviatedJanuary = 0x44

private fun numberFormatter(tag: String) = NSNumberFormatter().apply {
    locale = NSLocale(tag)
    numberStyle = NSNumberFormatterDecimalStyle
}

private fun NSDateFormatter.pattern(date: Boolean): String {
    dateStyle = if (date) NSDateFormatterShortStyle else NSDateFormatterNoStyle
    timeStyle = if (date) NSDateFormatterNoStyle else NSDateFormatterShortStyle
    return dateFormat
}

public actual fun localDateTime(): IntArray {
    val units = NSCalendarUnitYear or NSCalendarUnitMonth or NSCalendarUnitDay or
        NSCalendarUnitHour or NSCalendarUnitMinute or NSCalendarUnitSecond
    val now = NSCalendar(NSCalendarIdentifierGregorian).components(units, fromDate = NSDate())
    return intArrayOf(
        now.year.toInt(),
        now.month.toInt(),
        now.day.toInt(),
        now.hour.toInt(),
        now.minute.toInt(),
        now.second.toInt(),
    )
}

/** 与屏幕刷新回调使用同一个时钟。 */
public actual fun monotonicNanos(): Long = clock_gettime_nsec_np(CLOCK_UPTIME_RAW.toUInt()).toLong()

public actual fun identityOf(value: Any): Int = value.identityHashCode()

public actual class WeakRef<T : Any> actual constructor(value: T) {
    private val reference = WeakReference(value)
    actual val value: T? get() = reference.value
}

@Suppress("CAST_NEVER_SUCCEEDS") // Kotlin 字符串与 NSString 可以直接互转
public actual fun normalizeText(text: String, form: Int): String = with(text as NSString) {
    when (form) {
        1 -> precomposedStringWithCanonicalMapping
        2 -> decomposedStringWithCanonicalMapping
        5 -> precomposedStringWithCompatibilityMapping
        6 -> decomposedStringWithCompatibilityMapping
        else -> text
    }
}

public actual fun environmentVariable(name: String): String? = getenv(name)?.toKString()
