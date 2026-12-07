// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:standard:max-line-length", "ktlint:standard:binary-expression-wrapping")

package ui.feice.mochi.demo

internal val demoStringsPagesC: Map<String, String> = mapOf(
    // theme/ThemeTab.kt
    "丰富" to "Rich",
    "触感档位" to "Haptic Level",
    "融合张力" to "Liquid Tension",
    "控件粘连或拉断时反馈" to "Feedback when controls stick or snap apart",
    "交互音效" to "Interaction Sounds",
    "随系统触摸提示音与静音状态启停" to "Follows system touch sounds and silent mode",
    "音效音量" to "Sound Volume",
    "触感与音效实验室" to "Haptics & Sound Lab",
    "小米高清" to "Xiaomi HD",
    "Android 16 包络" to "Android 16 Envelope",
    "组合原语" to "Composition Primitives",
    "系统视图" to "System View",
    "关闭所有控件的触感反馈。" to "Turns off haptic feedback for all controls.",
    "滚动触底、无刻度滑块和轻点展开也会有轻微震动。" to "Also adds light vibrations when scrolling hits an edge, moving sliders without ticks, and tapping to expand.",
    "只在切换开关、拨动滚筒和越过阈值时震动。" to "Vibrates only when toggling switches, turning wheels, and crossing thresholds.",
    // about/AboutPage.kt
    "内置矢量图标" to "Built-in vector icons",
    // about/WhatsNewSheet.kt
    "在按钮组实验区调节玻璃选择器的按压缩放与折射，按住已选标签并拖动，然后复制 Kotlin 代码。" to "Tune the glass selector's press scale and refraction in the button group playground. Hold and drag the selected label, then copy the Kotlin code.",
    "轻点搜索旁的视图按钮，选择列表或网格。试着搜索 Siri。" to "Tap the view button next to Search to choose List or Grid. Try searching for Siri.",
    "谢谢你试用 Mochi。打开上面的示例就能亲手体验，在自己的 Compose 应用中也能使用同一套控件。" to "Thanks for trying Mochi. Open any example above to try it, then use the same controls in your own Compose app.",
    // about/ImplementationGuide.kt
    "合并拉取请求后，可以立即在这个仓库中测试。在本仓库的 app 模块的 build.gradle.kts 中引用这两个项目模块，然后同步 Gradle。仓库内的 example 模块已使用这种方式。" to "Once the pull request is merged, you can test it right away in this repository. Reference both project modules in the app module's build.gradle.kts, then sync Gradle. The example module in this repository already works this way.",
    "在应用的 Gradle 配置中添加这两个模块。在 gradle.properties 中，将 mochiVersion 设为包含这些改动的已发布版本。从源码构建时，可参考仓库中的 MochiAppStarter.kt。" to "Add both modules to your app's Gradle configuration. In gradle.properties, set mochiVersion to a published release that includes these changes. When building from source, see MochiAppStarter.kt in the repository.",
    "在应用根部设置一次 iOS 主题。在 Android 13 及更高版本中，启用液态玻璃与折射后，按住开关或滑块即可透过拇指看到轨道，松手后恢复实色。" to "Set the iOS theme once at the app root. On Android 13 and later, with Liquid Glass and refraction on, holding a switch or slider shows the track through the thumb, which turns solid again on release.",
    "在两个页面的顶栏中，为同一操作使用相同的 navId。MochiNavHost 在推入与返回时连接这两个按钮。MochiBackButton 自动使用当前导航栈。" to "Use the same navId for the same action in both pages' toolbars. MochiNavHost connects the two buttons on push and back. MochiBackButton uses the current navigation stack automatically.",
    "目录数据与筛选逻辑属于你的应用。为每个项目提供稳定的 ID、本地化标题和搜索别名。列表与网格共享查询和结果，点按时把 ID 交给导航。" to "Your app owns the catalog data and filtering logic. Give each item a stable ID, a localized title, and search aliases. The list and grid share the query and results, and pass the ID to navigation on tap.",
    "把光效放在页面或面板内容的上方，使其与容器同宽同高。visible 控制发光的时间，Siri 调色板提供边缘颜色。" to "Place the glow above the page or panel content, sized to match its container. visible controls when it glows, and the Siri palette provides the edge colors.",
    // DemoNotice.kt
    "Mochi 还在早期，这个应用用来展示组件库。部分页面可能卡顿、掉帧或显示不正确。" to "Mochi is in early development. This app showcases its components. Some screens may stutter, drop frames, or display incorrectly.",
    // catalog/CatalogSearch.kt
    "使用目录顶部的视图按钮切换列表与网格，也可以在此搜索。" to "Use the view button at the top of the catalog to switch between List and Grid, or search for either view here.",
    // pages/PopoverPage.kt
    "已用 46.2 GB，共 128 GB。照片占得最多，可以在设置里打开「优化存储」。" to "46.2 GB used of 128 GB. Photos use the most space. Enable Optimize Storage in Settings.",
    // pages/SidebarPage.kt
    "可以考虑近郊的湿地公园：路程一小时内，步道平缓，适合老人小孩。" to "Try a nearby wetland park within an hour's drive, with gentle trails suitable for kids and older adults.",
    "先定「多久停稳」，再定「要不要回弹」：不回弹用 1，轻微回弹用 0.8 左右。" to "First decide how quickly it should settle, then whether it should bounce: use 1 for no bounce or about 0.8 for a little bounce.",
    // pages/TextInputPage.kt
    "12 KB，今天 09:41" to "12 KB, Today 9:41 AM",
    // pages/ToolbarPage.kt
    "按住左侧的箭头试试。右侧的分享和新建按钮是另一组。" to "Press and hold an arrow on the left. Share and Add form a separate group on the right.",
    "轻点最右侧的箭头打开菜单。选择一项或轻点菜单外即可关闭。" to "Tap the rightmost chevron to open the menu. Choose an item or tap outside to close it.",
    "轻点「全选」选中三项，再轻点「取消」或「删除」清除选择。" to "Tap All to select three items. Tap Cancel or Delete to clear the selection.",
    "在底部搜索框中输入文字，轻点清除按钮即可清空。" to "Type in the search field at the bottom. Tap the clear button to erase your text.",
    "轻点任一输入框打开键盘。用箭头切换输入框，轻点「完成」收起键盘。" to "Tap either field to open the keyboard. Use the arrows to switch fields and tap Done to dismiss the keyboard.",
    "清晨从山脚出发，雾还没散，石阶两边的竹林滴着水。走到半山腰的茶亭歇了一会儿，老板泡了一壶今年的明前龙井，山风一吹，整个人都醒了。下山时太阳出来，林子里全是光斑。" to "We set out from the foot of the mountain at dawn. Mist lingered, and the bamboo beside the stone steps dripped with water. We rested at a tea pavilion halfway up, where the owner brewed fresh Longjing tea. The mountain breeze woke us up. As we descended, sunlight dappled the forest.",
)
