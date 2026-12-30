// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.Foundation.NSUserDefaults

internal val supportsWallpaperColors = false
internal val supportsLegacyLiquidGlass = false
internal val supportsForceGlsl = false
internal const val fadesColorChanges = false

@Composable
internal fun rememberDemoSettings(name: String): DemoSettings = remember(name) { DemoSettings(name) }

/** 存在系统的用户设置里，每个设置文件用名字作前缀。 */
internal class DemoSettings(private val name: String) {
    private val store = NSUserDefaults.standardUserDefaults

    private fun read(key: String): String? = store.stringForKey("$name.$key")

    fun contains(key: String): Boolean = read(key) != null
    fun getString(key: String, default: String?): String? = read(key) ?: default
    fun getBoolean(key: String, default: Boolean): Boolean = read(key)?.toBooleanStrictOrNull() ?: default
    fun getInt(key: String, default: Int): Int = read(key)?.toIntOrNull() ?: default
    fun getLong(key: String, default: Long): Long = read(key)?.toLongOrNull() ?: default

    fun edit() = Editor()

    inner class Editor {
        private val changes = LinkedHashMap<String, String?>()

        fun putString(key: String, value: String) = apply { changes[key] = value }
        fun putBoolean(key: String, value: Boolean) = putString(key, value.toString())
        fun putInt(key: String, value: Int) = putString(key, value.toString())
        fun putLong(key: String, value: Long) = putString(key, value.toString())
        fun remove(key: String) = apply { changes[key] = null }

        fun apply() {
            changes.forEach { (key, value) ->
                if (value == null) store.removeObjectForKey("$name.$key") else store.setObject(value, forKey = "$name.$key")
            }
        }
    }
}
