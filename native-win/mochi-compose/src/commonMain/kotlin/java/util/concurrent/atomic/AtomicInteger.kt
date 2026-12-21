// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package java.util.concurrent.atomic

import kotlin.concurrent.AtomicInt

/** 公共源码用到的 AtomicInteger 子集，底层是 Kotlin/Native 的原子整数。 */
public class AtomicInteger(initialValue: Int = 0) {
    private val value = AtomicInt(initialValue)

    public fun get(): Int = value.value
    public fun set(newValue: Int) {
        value.value = newValue
    }
    public fun getAndIncrement(): Int = value.getAndIncrement()
    public fun incrementAndGet(): Int = value.incrementAndGet()
    public fun getAndAdd(delta: Int): Int = value.getAndAdd(delta)
    public fun addAndGet(delta: Int): Int = value.addAndGet(delta)
}
