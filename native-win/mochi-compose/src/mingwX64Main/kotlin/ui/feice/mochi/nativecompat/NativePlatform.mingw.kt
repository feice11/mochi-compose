// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nativecompat

import kotlin.native.identityHashCode
import kotlin.native.ref.WeakReference
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKStringFromUtf16
import platform.windows.GetLocalTime
import platform.windows.GetLocaleInfoEx
import platform.windows.GetUserDefaultLocaleName
import platform.windows.SYSTEMTIME
import platform.windows.WCHARVar
import ui.feice.mochi.nativewin.Win32MonotonicClock

private const val MaxLocaleChars = 96

internal actual fun userLocaleTag(): String = memScoped {
    val buffer = allocArray<WCHARVar>(MaxLocaleChars)
    if (GetUserDefaultLocaleName(buffer, MaxLocaleChars) > 0) buffer.toKStringFromUtf16() else "en-US"
}

internal actual fun localeInfo(tag: String, type: Int): String = memScoped {
    val buffer = allocArray<WCHARVar>(MaxLocaleChars)
    if (GetLocaleInfoEx(tag, type.toUInt(), buffer, MaxLocaleChars) > 0) buffer.toKStringFromUtf16() else ""
}

internal actual fun localDateTime(): IntArray = memScoped {
    val now = alloc<SYSTEMTIME>()
    GetLocalTime(now.ptr)
    intArrayOf(now.wYear.toInt(), now.wMonth.toInt(), now.wDay.toInt(), now.wHour.toInt(), now.wMinute.toInt(), now.wSecond.toInt())
}

internal actual fun monotonicNanos(): Long = Win32MonotonicClock.nanoTime()

internal actual fun identityOf(value: Any): Int = value.identityHashCode()

internal actual class WeakRef<T : Any> actual constructor(value: T) {
    private val reference = WeakReference(value)
    actual val value: T? get() = reference.value
}
