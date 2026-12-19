// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nativecompat

import java.util.Locale
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract
import kotlin.math.PI
import kotlinx.atomicfu.locks.reentrantLock

// 公共源码里少量默认导入的 JVM 接口，在原生版按相同语义提供。

internal object Math {
    fun toRadians(degrees: Double): Double = degrees * PI / 180.0
    fun toDegrees(radians: Double): Double = radians * 180.0 / PI

    /** 有限正数与下一个可表示浮点数的间距。 */
    fun ulp(value: Float): Float = Float.fromBits(value.toRawBits() + 1) - value
}

internal object System {
    fun nanoTime(): Long = monotonicNanos()
    fun identityHashCode(value: Any?): Int = value?.let(::identityOf) ?: 0
}

internal val globalLock = reentrantLock()

/** 只保护几张小缓存表，共用一把可重入锁即可。 */
@OptIn(ExperimentalContracts::class)
internal inline fun <R> synchronized(@Suppress("UNUSED_PARAMETER") lock: Any, block: () -> R): R {
    contract { callsInPlace(block, InvocationKind.EXACTLY_ONCE) }
    globalLock.lock()
    try {
        return block()
    } finally {
        globalLock.unlock()
    }
}

/** 原生版只有一个界面线程，绘制与取样都在上面，所以一份值就够。 */
internal open class ThreadLocal<T> {
    private var value: T? = null
    private var ready = false

    protected open fun initialValue(): T? = null

    open fun get(): T? {
        if (!ready) {
            value = initialValue()
            ready = true
        }
        return value
    }

    fun set(value: T) {
        this.value = value
        ready = true
    }

    companion object {
        fun <T : Any> withInitial(create: () -> T): InitializedThreadLocal<T> = InitializedThreadLocal(create)
    }
}

internal class InitializedThreadLocal<T : Any>(private val create: () -> T) : ThreadLocal<T>() {
    override fun initialValue(): T = create()
    override fun get(): T = checkNotNull(super.get())
}

internal fun FloatArray.binarySearch(element: Float): Int {
    var low = 0
    var high = size - 1
    while (low <= high) {
        val mid = (low + high) ushr 1
        val order = this[mid].compareTo(element)
        when {
            order < 0 -> low = mid + 1
            order > 0 -> high = mid - 1
            else -> return mid
        }
    }
    return -(low + 1)
}

/** 支持按访问顺序排列与淘汰最旧项的 LinkedHashMap。 */
internal open class LinkedHashMap<K, V>(
    @Suppress("UNUSED_PARAMETER") initialCapacity: Int = 16,
    @Suppress("UNUSED_PARAMETER") loadFactor: Float = 0.75f,
    private val accessOrder: Boolean = false,
) : AbstractMutableMap<K, V>() {
    private val inner = kotlin.collections.LinkedHashMap<K, V>()

    override val entries: MutableSet<MutableMap.MutableEntry<K, V>> get() = inner.entries
    override val size: Int get() = inner.size
    override fun containsKey(key: K): Boolean = inner.containsKey(key)

    override fun get(key: K): V? {
        val value = inner[key]
        if (accessOrder && value != null) {
            inner.remove(key)
            inner[key] = value
        }
        return value
    }

    override fun put(key: K, value: V): V? {
        val old = if (accessOrder) inner.remove(key) else null
        val previous = inner.put(key, value) ?: old
        val eldest = inner.entries.first()
        if (removeEldestEntry(eldest)) inner.remove(eldest.key)
        return previous
    }

    override fun remove(key: K): V? = inner.remove(key)
    override fun clear() = inner.clear()

    protected open fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = false
}

internal object Character {
    const val NON_SPACING_MARK: Byte = 6
    const val ENCLOSING_MARK: Byte = 7
    const val COMBINING_SPACING_MARK: Byte = 8

    fun getType(codePoint: Int): Int = when {
        codePoint > 0xFFFF -> if (codePoint in 0xE0100..0xE01EF) NON_SPACING_MARK.toInt() else 0

        else -> when (codePoint.toChar().category) {
            CharCategory.NON_SPACING_MARK -> NON_SPACING_MARK.toInt()
            CharCategory.ENCLOSING_MARK -> ENCLOSING_MARK.toInt()
            CharCategory.COMBINING_SPACING_MARK -> COMBINING_SPACING_MARK.toInt()
            else -> 0
        }
    }

    fun charCount(codePoint: Int): Int = if (codePoint > 0xFFFF) 2 else 1
}

internal fun String.codePointAt(index: Int): Int {
    val high = this[index]
    if (high.isHighSurrogate() && index + 1 < length) {
        val low = this[index + 1]
        if (low.isLowSurrogate()) return ((high.code - 0xD800) shl 10) + (low.code - 0xDC00) + 0x10000
    }
    return high.code
}

internal fun String.uppercase(@Suppress("UNUSED_PARAMETER") locale: Locale): String = uppercase()

internal fun String.format(vararg args: Any?): String = formatPattern(this, args)

internal fun String.format(@Suppress("UNUSED_PARAMETER") locale: Locale, vararg args: Any?): String = formatPattern(this, args)

internal fun String.Companion.format(@Suppress("UNUSED_PARAMETER") locale: Locale, pattern: String, vararg args: Any?): String =
    formatPattern(pattern, args)

private val FormatToken = Regex("""%(?:(\d+)\$)?(0?)(\d*)([dsxX%])""")

/** 库内只用到 `%d %s %x %X` 及其补零宽度与参数序号。 */
private fun formatPattern(pattern: String, args: Array<out Any?>): String {
    var next = 0
    return FormatToken.replace(pattern) { match ->
        val (index, zero, width, kind) = match.destructured
        if (kind == "%") return@replace "%"
        val value = args[if (index.isEmpty()) next++ else index.toInt() - 1]
        val text = when (kind) {
            "x" -> hex(value)
            "X" -> hex(value).uppercase()
            else -> value.toString()
        }
        if (width.isEmpty()) text else text.padStart(width.toInt(), if (zero.isEmpty()) ' ' else '0')
    }
}

private fun hex(value: Any?): String = when (value) {
    is Int -> value.toUInt().toString(16)
    is Long -> value.toULong().toString(16)
    else -> value.toString()
}

/** 原生版没有按名字查类的能力，一律当作查不到，调用方都有兜底。 */
internal class Class private constructor() {
    fun getField(@Suppress("UNUSED_PARAMETER") name: String): Field = Field()

    class Field {
        fun get(@Suppress("UNUSED_PARAMETER") receiver: Any?): Any? = null
    }

    companion object {
        fun forName(name: String): Class = error("class lookup is unavailable: $name")
    }
}
