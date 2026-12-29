// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import androidx.compose.runtime.Immutable
import ui.feice.mochi.basic.MochiControlStyle

/**
 * 一整套外观：配色、文字、列表、控件、玻璃和顶栏。交给 [MochiTheme] 后，整个应用一起换。
 *
 * 现成的整套外观在 [MochiLooks]。想在某一套上改几项，用 [customize]：
 *
 * ```kotlin
 * val look = MochiLooks.Mochi.customize {
 *     lists = MochiListStyle.Separate
 *     glass = MochiGlassDefaults.Regular
 * }
 * MochiTheme(look = look) { App() }
 * ```
 *
 * 每一项都可以单独改，互不影响。内容相同的两套外观相等。
 */
@Immutable
public class MochiLook internal constructor(
    /** 配色，连同开关、分隔线等控件的专用颜色。 */
    public val colors: MochiLookColors,
    /** 深色时背景是否使用纯黑。`null` 表示由 [colors] 决定。 */
    public val pureBlackDark: Boolean?,
    /** 文字样式。`null` 表示使用默认样式。 */
    public val textStyles: MochiTextStyles?,
    /** 列表样式。 */
    public val lists: MochiListStyle,
    /** 开关、滑块、进度条和输入框等控件的外观。`null` 表示使用 Mochi 自己的。 */
    public val controls: MochiControlStyle?,
    /** 栏、菜单、对话框和面板使用的玻璃。`null` 表示不用玻璃。 */
    public val glass: MochiGlass?,
    /** 内容滚到顶栏后面时的样式。`null` 表示没有效果。 */
    public val topBar: MochiTopBarStyle?,
) {
    /** 由 [glass] 和 [topBar] 得到的材质。 */
    public val materials: MochiMaterials = run {
        val edge = topBar?.let { MochiScrollEdge.of(it) }
        if (glass == null) MochiMaterials(scrollEdge = edge) else mochiGlassMaterials(glass, scrollEdge = edge)
    }

    /**
     * 以这套外观为基础改几项，返回新的一套。没有写的项保持不变。
     *
     * @param block 在这里修改需要的项。
     */
    public fun customize(block: MochiLookBuilder.() -> Unit): MochiLook = MochiLookBuilder(this).apply(block).build()

    /** 除了颜色以外是否都相同。只换颜色时逐帧渐变即可，不需要整页过渡。 */
    internal fun differsOnlyInColors(other: MochiLook): Boolean = textStyles == other.textStyles &&
        lists == other.lists &&
        controls == other.controls &&
        materials == other.materials

    override fun equals(other: Any?): Boolean = this === other ||
        (other is MochiLook && colors == other.colors && pureBlackDark == other.pureBlackDark && differsOnlyInColors(other))

    override fun hashCode(): Int {
        var result = colors.hashCode()
        result = 31 * result + pureBlackDark.hashCode()
        result = 31 * result + textStyles.hashCode()
        result = 31 * result + lists.hashCode()
        result = 31 * result + controls.hashCode()
        return 31 * result + materials.hashCode()
    }
}

/**
 * [MochiLook.customize] 里可以修改的项，初始值来自原来的外观。
 *
 * @property colors 配色，例如 [MochiLookColors.Wallpaper] 从壁纸取色，[MochiLookColors.seed] 使用应用的主题色。
 * @property pureBlackDark 深色时背景是否使用纯黑。`null` 表示由 [colors] 决定。
 * @property textStyles 文字样式。`null` 表示使用默认样式。
 * @property lists 列表是一整张卡片，还是每行分开。
 * @property controls 开关、滑块、进度条和输入框等控件的外观，完整范围见 [MochiControlStyle]。`null` 表示使用 Mochi 自己的。
 * @property glass 栏、菜单、对话框和面板使用的玻璃。`null` 表示不用玻璃。
 * @property topBar 内容滚到顶栏后面时的样式。`null` 表示没有效果。
 */
public class MochiLookBuilder internal constructor(look: MochiLook) {
    public var colors: MochiLookColors = look.colors
    public var pureBlackDark: Boolean? = look.pureBlackDark
    public var textStyles: MochiTextStyles? = look.textStyles
    public var lists: MochiListStyle = look.lists
    public var controls: MochiControlStyle? = look.controls
    public var glass: MochiGlass? = look.glass
    public var topBar: MochiTopBarStyle? = look.topBar

    internal fun build(): MochiLook = MochiLook(colors, pureBlackDark, textStyles, lists, controls, glass, topBar)
}

/** 列表的样式：[Grouped] 是一整张卡片，行与行之间用细线分隔；[Separate] 每行单独成块，行更高，图标更大。 */
public enum class MochiListStyle { Grouped, Separate }

/**
 * 现成的整套外观。核心库只带 [Mochi]，其余的在各自的模块里，加上依赖就会出现在这里：
 *
 * - `MochiLooks.Ios`：`mochi-ios`，iOS 系统颜色和液态玻璃。
 * - `MochiLooks.Material`：`mochi-m3`，Material 3 的配色、列表和控件。
 * - `MochiLooks.Nothing`：`mochi-nothing`，黑白灰配红色。
 */
public object MochiLooks {
    /** 默认外观：从壁纸取色，白色卡片列表，没有玻璃。与直接使用 `MochiTheme { }` 相同。 */
    public val Mochi: MochiLook = MochiLook(
        colors = MochiLookColors.Wallpaper,
        pureBlackDark = null,
        textStyles = null,
        lists = MochiListStyle.Grouped,
        controls = null,
        glass = null,
        topBar = MochiTopBarStyle.Frosted,
    )
}
