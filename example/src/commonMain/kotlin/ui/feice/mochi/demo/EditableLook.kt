// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ui.feice.mochi.m3.M3ControlStyle
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassDefaults
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiListStyle
import ui.feice.mochi.theme.MochiLook
import ui.feice.mochi.theme.MochiLookColors
import ui.feice.mochi.theme.MochiTextStyles
import ui.feice.mochi.theme.MochiTopBarStyle

/**
 * 一套预设，加上用户在它上面改过的项。
 *
 * 只保存改过的项，没改过的始终读预设，所以预设以后调整默认值，这些项会跟着更新。
 * 每套预设各记各的，切到别的预设再切回来，改动还在。改回预设原来的值就等于没改。
 */
@Stable
internal class EditableLook(val preset: DemoLook) {
    private val base = preset.look

    // null 表示没有改过
    private var ownColors by mutableStateOf<DemoColors?>(null)
    private var ownTonalSurfaces by mutableStateOf<Boolean?>(null)
    private var ownSeparateLists by mutableStateOf<Boolean?>(null)
    private var ownMaterialControls by mutableStateOf<Boolean?>(null)
    private var ownGlass by mutableStateOf<Boolean?>(null)
    private var ownFrosted by mutableStateOf<Boolean?>(null)
    private var ownTopBar by mutableStateOf<MochiTopBarStyle?>(null)
    private var ownPureBlack by mutableStateOf<Boolean?>(null)

    private val baseSeparateLists = base.lists == MochiListStyle.Separate
    private val baseTopBar = base.topBar ?: MochiTopBarStyle.SolidFade

    var colors: DemoColors
        get() = ownColors ?: preset.colors
        set(value) {
            ownColors = value.takeIf { it != preset.colors }
        }

    var tonalSurfaces: Boolean
        get() = ownTonalSurfaces ?: base.colors.tonalSurfaces
        set(value) {
            ownTonalSurfaces = value.takeIf { it != base.colors.tonalSurfaces }
        }

    var separateLists: Boolean
        get() = ownSeparateLists ?: baseSeparateLists
        set(value) {
            ownSeparateLists = value.takeIf { it != baseSeparateLists }
        }

    var materialControls: Boolean
        get() = ownMaterialControls ?: (base.controls != null)
        set(value) {
            ownMaterialControls = value.takeIf { it != (base.controls != null) }
        }

    var glass: Boolean
        get() = ownGlass ?: (base.glass != null)
        set(value) {
            ownGlass = value.takeIf { it != (base.glass != null) }
        }

    var frosted: Boolean
        get() = ownFrosted ?: false
        set(value) {
            ownFrosted = value.takeIf { it }
        }

    var topBar: MochiTopBarStyle
        get() = ownTopBar ?: baseTopBar
        set(value) {
            ownTopBar = value.takeIf { it != baseTopBar }
        }

    /** 没有改过时由配色决定：iOS 默认纯黑，其余默认深灰。 */
    var pureBlack: Boolean
        get() = ownPureBlack ?: (colors == DemoColors.Ios)
        set(value) {
            ownPureBlack = value
        }

    /** 栏和控件的玻璃。选择列表、警告框用库默认的厚实玻璃。 */
    val glassMaterial: MochiGlass get() = if (frosted) FrostedBarGlass else MochiGlassDefaults.Regular

    val edited: Boolean get() = stored().values.any { it != null }

    /** 清掉所有改动，回到预设原样。 */
    fun reset() = restore { null }

    /** 要保存的键和值，没有改过的项是 `null`。 */
    fun stored(): Map<String, Any?> = mapOf(
        key("colors") to ownColors?.name,
        key("tonalSurfaces") to ownTonalSurfaces,
        key("separateLists") to ownSeparateLists,
        key("materialControls") to ownMaterialControls,
        key("glass") to ownGlass,
        key("frosted") to ownFrosted,
        key("topBar") to ownTopBar?.name,
        key("pureBlack") to ownPureBlack,
    )

    fun load(prefs: DemoSettings) = restore { name ->
        val key = key(name)
        when {
            !prefs.contains(key) -> null
            name == "colors" || name == "topBar" -> prefs.getString(key, null)
            else -> prefs.getBoolean(key, false)
        }
    }

    private fun restore(read: (String) -> Any?) {
        colors = DemoColors.entries.firstOrNull { it.name == read("colors") } ?: preset.colors
        topBar = MochiTopBarStyle.entries.firstOrNull { it.name == read("topBar") } ?: baseTopBar
        ownTonalSurfaces = read("tonalSurfaces") as Boolean?
        ownSeparateLists = read("separateLists") as Boolean?
        ownMaterialControls = read("materialControls") as Boolean?
        ownGlass = read("glass") as Boolean?
        ownFrosted = read("frosted") as Boolean?
        ownPureBlack = read("pureBlack") as Boolean?
    }

    private fun key(name: String) = "look.${preset.name}.$name"

    /** 预设加上改动，得到最终的外观。 */
    fun build(palette: MochiLookColors, text: MochiTextStyles): MochiLook {
        val mine = this
        return base.customize {
            colors = palette
            pureBlackDark = ownPureBlack
            textStyles = text
            lists = if (separateLists) MochiListStyle.Separate else MochiListStyle.Grouped
            controls = if (materialControls) M3ControlStyle else null
            glass = if (mine.glass) glassMaterial else null
            topBar = mine.topBar
        }
    }
}

private val FrostedBarGlass = MochiGlass(style = MochiGlassStyle.Frosted)
