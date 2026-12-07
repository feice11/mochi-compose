// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

internal val demoStringsAdditions = mapOf(
    "按住左侧的箭头试试。右侧的分享和新建按钮是另一组。" to
        "Press and hold an arrow on the left. Share and Add form a separate group on the right.",
    "轻点最右侧的箭头打开菜单。选择一项或轻点菜单外即可关闭。" to
        "Tap the rightmost chevron to open the menu. Choose an item or tap outside to close it.",
    "轻点「全选」选中三项，再轻点「取消」或「删除」清除选择。" to
        "Tap All to select three items. Tap Cancel or Delete to clear the selection.",
    "在底部搜索框中输入文字，轻点清除按钮即可清空。" to
        "Type in the search field at the bottom. Tap the clear button to erase your text.",
    "轻点任一输入框打开键盘。用箭头切换输入框，轻点「完成」收起键盘。" to
        "Tap either field to open the keyboard. Use the arrows to switch fields and tap Done to dismiss the keyboard.",
    "直接使用当前源码" to "Use the merged source",
    "合并拉取请求后，可以立即在这个仓库中测试。在本仓库的 app 模块的 build.gradle.kts 中引用这两个项目模块，然后同步 Gradle。仓库内的 example 模块已使用这种方式。" to
        "After merging the pull request, you can test directly in this checkout. Add these project dependencies to your app module’s build.gradle.kts and sync Gradle. The example module in this repository already uses this setup.",
    "应用接入指南" to "Integration Guide",
    "依赖配置" to "Set up dependencies",
    "在应用的 Gradle 配置中添加这两个模块。在 gradle.properties 中，将 mochiVersion 设为包含这些改动的已发布版本。从源码构建时，可参考仓库中的 MochiAppStarter.kt。" to
        "Add these modules to your app’s Gradle dependencies. In gradle.properties, set mochiVersion to a published version containing these changes. For a source build, see MochiAppStarter.kt in the repository.",
    "按下时的玻璃拇指" to "Glass on press",
    "在应用根部设置一次 iOS 主题。在 Android 13 及更高版本中，启用液态玻璃与折射后，按住开关或滑块即可透过拇指看到轨道，松手后恢复实色。" to
        "Apply the iOS theme once at the app root. On Android 13 or newer with liquid glass and refraction enabled, press a switch or slider to see the track through its thumb. Release to restore the solid thumb.",
    "页面间共享操作" to "Share an action across pages",
    "在两个页面的顶栏中，为同一操作使用相同的 navId。MochiNavHost 在推入与返回时连接这两个按钮。MochiBackButton 自动使用当前导航栈。" to
        "Give the same action the same navId in both top bars. MochiNavHost connects the buttons when pushing a page or going back. MochiBackButton uses the current navigation stack.",
    "可搜索的列表与网格" to "Searchable list and grid",
    "目录数据与筛选逻辑属于你的应用。为每个项目提供稳定的 ID、本地化标题和搜索别名。列表与网格共享查询和结果，点按时把 ID 交给导航。" to
        "Your app supplies the catalog and its search logic. Give each item a stable ID, a localized title and search aliases. Both layouts use the same results and pass the selected ID to your navigation.",
    "Siri 风格边缘光" to "Siri edge glow",
    "把光效放在页面或面板内容的上方，使其与容器同宽同高。visible 控制发光的时间，Siri 调色板提供边缘颜色。" to
        "Place the glow above the content of a page or sheet and match its size to the container. Use visible to control when the glow appears and the Siri palette for its colors.",
    "显示代码" to "Show code",
    "隐藏代码" to "Hide code",
    "毛玻璃" to "Frosted",
    "渐变模糊" to "Progressive blur",
    "实色渐隐" to "Solid fade",
    "半透明渐隐" to "Translucent fade",
    "顶栏样式" to "Top bar style",
    "形状与变形" to "Shapes and Morphing",
    "原图" to "Original",
    "已选择分享原图" to "Original selected for sharing",
    "缩略图" to "Thumbnail",
    "已选择分享缩略图" to "Thumbnail selected for sharing",
    "排序" to "Sort",
    "系统尚未报告可用的 HDR 亮度余量，高光可能和普通白色一样亮。" to "The system hasn’t reported HDR headroom yet. Highlights may look as bright as ordinary white.",
    "亮度余量是屏幕当前报告的 HDR 与 SDR 白色亮度比。" to "Headroom is the ratio between the display’s current HDR and SDR white levels.",
    "示例笔记已全部删除。" to "All sample notes were deleted.",
    "恢复示例" to "Restore samples",
    "打开下一页" to "Open next page",
    "打开侧边栏" to "Open sidebar",
    "后退" to "Back",
    "前进" to "Forward",
    "更多" to "More",
    "折射" to "Refraction",
    "仅显示悬浮控件" to "Floating controls only",
    "Nothing 配色" to "Nothing colors",
    "玻璃光学" to "Glass optics",
    "iOS 26 菜单（估计）" to "iOS 26 menu (approx.)",
    "iOS 27 玻璃菜单" to "iOS 27 glass menu",
    "M3E 表现力（快）" to "M3E Expressive (fast)",
    "M3E 表现力（默认）" to "M3E Expressive (default)",
    "M3E 表现力（慢）" to "M3E Expressive (slow)",
    "M3 标准" to "M3 Standard",
    "果冻" to "Jelly",
    "M3 Emphasized 缓动" to "M3 Emphasized easing",
    "iOS smooth" to "iOS smooth",
    "iOS snappy" to "iOS snappy",
    "iOS bouncy" to "iOS bouncy",
    "Tonal" to "Tonal",
    "Expressive" to "Expressive",
    "Vibrant" to "Vibrant",
    "Neutral" to "Neutral",
    "更新内容" to "What’s New",
    "按钮组调节" to "Button group playground",
    "在按钮组实验区调节玻璃选择器的按压缩放与折射，按住已选标签并拖动，然后复制 Kotlin 代码。" to
        "In the button group playground, tune the glass selector’s press scale and refraction. Hold the selected tab and drag, then copy the Kotlin code.",
    "浏览与搜索" to "Browse and search",
    "轻点搜索旁的视图按钮，选择列表或网格。试着搜索 Siri。" to
        "Tap the view button beside Search to choose List or Grid. Try searching for Siri.",
    "可选主题" to "Themes",
    "试试 Studio 的金色，或选择 Mochi、Nothing 和 iOS。" to "Try Studio’s gold accents, or choose Mochi, Nothing or iOS.",
    "三种界面语言" to "Three languages",
    "在英语、西班牙语和简体中文之间切换。" to "Switch between English, Spanish and Simplified Chinese.",
    "玻璃滑块" to "Glass handles",
    "在 iOS 外观开启液态玻璃与折射，按住开关或拖动滑条。" to "In iOS, turn on Liquid Glass and choose Refraction. Hold a switch or drag a slider.",
    "灵动的图标" to "Animated icon previews",
    "轻点图标预览，在描边和实心之间切换。" to "Tap an icon preview to switch between outline and filled.",
    "清晰的按钮文字" to "Button contrast",
    "试试染色玻璃按钮，文字会根据底色调整。" to "Try Tinted. Its label adapts to the color behind it.",
    "悬浮顶栏控件" to "Floating toolbar controls",
    "在外观中开启仅显示悬浮控件。" to "In Appearance, turn on Floating controls only.",
    "照片融入相册" to "Photo merging",
    "将照片拖近相册后松手，照片随即缩入相册。" to "Drag a photo near the album and release to merge it.",
    "开发者寄语" to "Developer note",
    "谢谢你试用 Mochi。打开上面的示例就能亲手体验，在自己的 Compose 应用中也能使用同一套控件。" to
        "Thanks for trying Mochi. Open any example above to try it, then use the same controls in your own Compose app.",
    "在应用根部启用 iOS 玻璃主题。开关和滑条会自动继承按压效果。" to "Set the iOS glass theme at the app root. Switches and sliders inherit the press effect.",
    "目录列表视图" to "Catalog list view",
    "目录网格视图" to "Catalog grid view",
    "使用目录顶部的视图按钮切换列表与网格，也可以在此搜索。" to
        "Use the view button at the top of the catalog to switch between List and Grid, or search for either view here.",
)
