// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.catalog

import ui.feice.mochi.demo.SupportsWebPreview
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.pages.AvatarPage
import ui.feice.mochi.demo.pages.BadgePage
import ui.feice.mochi.demo.pages.BrowserPage
import ui.feice.mochi.demo.pages.ButtonPage
import ui.feice.mochi.demo.pages.CalendarPage
import ui.feice.mochi.demo.pages.CardStackPage
import ui.feice.mochi.demo.pages.CarouselPage
import ui.feice.mochi.demo.pages.ChartPage
import ui.feice.mochi.demo.pages.ChipPage
import ui.feice.mochi.demo.pages.ColorMigrationPage
import ui.feice.mochi.demo.pages.ColorPickerPage
import ui.feice.mochi.demo.pages.ComposerBarPage
import ui.feice.mochi.demo.pages.ContentPage
import ui.feice.mochi.demo.pages.ContextMenuPage
import ui.feice.mochi.demo.pages.CornersPage
import ui.feice.mochi.demo.pages.CustomControlsPage
import ui.feice.mochi.demo.pages.DialogPage
import ui.feice.mochi.demo.pages.DropdownPage
import ui.feice.mochi.demo.pages.EditMenuPage
import ui.feice.mochi.demo.pages.EditableGridPage
import ui.feice.mochi.demo.pages.ElasticPage
import ui.feice.mochi.demo.pages.FieldEditingPage
import ui.feice.mochi.demo.pages.GaugePage
import ui.feice.mochi.demo.pages.GlowPage
import ui.feice.mochi.demo.pages.GuideHostPage
import ui.feice.mochi.demo.pages.IconsPage
import ui.feice.mochi.demo.pages.IndexBarPage
import ui.feice.mochi.demo.pages.KeyboardDemoAvailable
import ui.feice.mochi.demo.pages.KeyboardPage
import ui.feice.mochi.demo.pages.ListEditPage
import ui.feice.mochi.demo.pages.ListPage
import ui.feice.mochi.demo.pages.LoadingPage
import ui.feice.mochi.demo.pages.LogViewPage
import ui.feice.mochi.demo.pages.MaskPage
import ui.feice.mochi.demo.pages.MetaballPage
import ui.feice.mochi.demo.pages.NavBarPage
import ui.feice.mochi.demo.pages.NavigationRailPage
import ui.feice.mochi.demo.pages.OverscrollPage
import ui.feice.mochi.demo.pages.PickerPage
import ui.feice.mochi.demo.pages.PopoverPage
import ui.feice.mochi.demo.pages.PrivacyCatalogIcon
import ui.feice.mochi.demo.pages.PrivacyPage
import ui.feice.mochi.demo.pages.PushPage
import ui.feice.mochi.demo.pages.RadioButtonPage
import ui.feice.mochi.demo.pages.RefreshPage
import ui.feice.mochi.demo.pages.ScrollEffectsPage
import ui.feice.mochi.demo.pages.SegmentedPage
import ui.feice.mochi.demo.pages.ShapesPage
import ui.feice.mochi.demo.pages.ShareSheetPage
import ui.feice.mochi.demo.pages.SharedBarPage
import ui.feice.mochi.demo.pages.SheetPage
import ui.feice.mochi.demo.pages.SidebarPage
import ui.feice.mochi.demo.pages.SliderPage
import ui.feice.mochi.demo.pages.StepperPage
import ui.feice.mochi.demo.pages.SwitchPage
import ui.feice.mochi.demo.pages.SymbolEffectPage
import ui.feice.mochi.demo.pages.TabBarPage
import ui.feice.mochi.demo.pages.TabRowPage
import ui.feice.mochi.demo.pages.TextInputPage
import ui.feice.mochi.demo.pages.ToastPage
import ui.feice.mochi.demo.pages.ToolbarPage
import ui.feice.mochi.demo.pages.TooltipPage
import ui.feice.mochi.demo.pages.TransferPage
import ui.feice.mochi.demo.pages.WideScreenPage
import ui.feice.mochi.demo.pages.blurfx.BlurFxPage
import ui.feice.mochi.demo.pages.platformCatalogEntries
import ui.feice.mochi.demo.pages.vibrancy.VibrancyPage
import ui.feice.mochi.demo.supportsWallpaperColors

val catalog: List<CatalogEntry> = listOf(
    // —— 组件：控件 ——
    CatalogEntry(
        id = "custom-controls",
        title = "手写组件",
        group = CatalogGroup.Components,
        glyph = DemoIcons.CUSTOM_CONTROLS,
        tone = Tone.Secondary,
        page = { CustomControlsPage(it) },
    ),
    CatalogEntry(
        id = "button",
        title = "按钮",
        group = CatalogGroup.Components,
        glyph = DemoIcons.BUTTON,
        tone = Tone.Secondary,
        page = { ButtonPage(it) },
    ),
    CatalogEntry(
        id = "chip",
        title = "选择芯片",
        group = CatalogGroup.Components,
        glyph = DemoIcons.CHIP,
        tone = Tone.Secondary,
        page = { ChipPage(it) },
    ),
    CatalogEntry(
        id = "segmented",
        title = "分段选择器",
        group = CatalogGroup.Components,
        glyph = DemoIcons.SEGMENTED,
        tone = Tone.Secondary,
        page = { SegmentedPage(it) },
    ),
    CatalogEntry(
        id = "radio-button",
        title = "单选按钮",
        group = CatalogGroup.Components,
        glyph = DemoIcons.RADIO_BUTTON,
        tone = Tone.Secondary,
        page = { RadioButtonPage(it) },
    ),
    CatalogEntry(
        id = "switch",
        title = "开关",
        group = CatalogGroup.Components,
        glyph = DemoIcons.SWITCH,
        tone = Tone.Secondary,
        page = { SwitchPage(it) },
    ),
    CatalogEntry(
        id = "slider",
        title = "滑块",
        group = CatalogGroup.Components,
        glyph = DemoIcons.SLIDER,
        tone = Tone.Secondary,
        page = { SliderPage(it) },
    ),
    CatalogEntry(
        id = "stepper",
        title = "步进器",
        group = CatalogGroup.Components,
        glyph = DemoIcons.STEPPER,
        tone = Tone.Secondary,
        page = { StepperPage(it) },
    ),
    CatalogEntry(
        id = "log-view",
        title = "日志",
        group = CatalogGroup.Components,
        glyph = DemoIcons.LOG_VIEW,
        tone = Tone.Secondary,
        page = { LogViewPage(it) },
    ),
    CatalogEntry(
        id = "textinput",
        title = "文字输入",
        group = CatalogGroup.Components,
        glyph = DemoIcons.TEXT_INPUT,
        tone = Tone.Secondary,
        page = { TextInputPage(it) },
    ),
    CatalogEntry(
        id = "field-editing",
        title = "数量与搜索",
        group = CatalogGroup.Components,
        glyph = DemoIcons.SEARCH,
        tone = Tone.Secondary,
        page = { FieldEditingPage(it) },
    ),
    CatalogEntry(
        id = "composer-bar",
        title = "消息输入栏",
        group = CatalogGroup.Components,
        glyph = DemoIcons.COMPOSER_BAR,
        tone = Tone.Secondary,
        page = { ComposerBarPage(it) },
    ),
    CatalogEntry(
        id = "keyboard",
        title = "键盘",
        group = CatalogGroup.Components,
        glyph = DemoIcons.KEYBOARD,
        tone = Tone.Secondary,
        page = { KeyboardPage(it) },
    ),
    // —— 组件：菜单与浮层 ——
    CatalogEntry(
        id = "tooltip",
        title = "工具提示",
        group = CatalogGroup.Components,
        glyph = DemoIcons.TOOLTIP,
        tone = Tone.Primary,
        page = { TooltipPage(it) },
    ),
    CatalogEntry(
        id = "dropdown",
        title = "选择列表",
        group = CatalogGroup.Components,
        glyph = DemoIcons.DROPDOWN,
        tone = Tone.Primary,
        page = { DropdownPage(it) },
    ),
    CatalogEntry(
        id = "contextmenu",
        title = "长按预览",
        group = CatalogGroup.Components,
        glyph = DemoIcons.CONTEXT,
        tone = Tone.Primary,
        page = { ContextMenuPage(it) },
    ),
    CatalogEntry(
        id = "edit-menu",
        title = "编辑菜单",
        group = CatalogGroup.Components,
        glyph = DemoIcons.EDIT_MENU,
        tone = Tone.Primary,
        page = { EditMenuPage(it) },
    ),
    CatalogEntry(
        id = "popover",
        title = "弹出层",
        group = CatalogGroup.Components,
        glyph = DemoIcons.POPOVER,
        tone = Tone.Secondary,
        page = { PopoverPage(it) },
    ),
    CatalogEntry(
        id = "share-sheet",
        title = "分享面板",
        group = CatalogGroup.Components,
        glyph = DemoIcons.SHARE_SHEET,
        tone = Tone.Primary,
        page = { ShareSheetPage(it) },
    ),
    CatalogEntry(
        id = "dialog",
        title = "对话框",
        group = CatalogGroup.Components,
        glyph = DemoIcons.DIALOG,
        tone = Tone.Secondary,
        page = { DialogPage(it) },
    ),
    CatalogEntry(
        id = "toast",
        title = "提示",
        group = CatalogGroup.Components,
        glyph = DemoIcons.TOAST,
        tone = Tone.Secondary,
        page = { ToastPage(it) },
    ),
    // —— 组件：列表 ——
    CatalogEntry(
        id = "list",
        title = "列表",
        group = CatalogGroup.Components,
        glyph = DemoIcons.LIST,
        tone = Tone.Secondary,
        page = { ListPage(it) },
    ),
    CatalogEntry(
        id = "list-edit",
        title = "列表编辑",
        group = CatalogGroup.Components,
        glyph = DemoIcons.LIST_EDIT,
        tone = Tone.Secondary,
        page = { ListEditPage(it) },
    ),
    CatalogEntry(
        id = "index-bar",
        title = "字母索引",
        group = CatalogGroup.Components,
        glyph = DemoIcons.INDEX_BAR,
        tone = Tone.Secondary,
        page = { IndexBarPage(it) },
    ),
    CatalogEntry(
        id = "refresh",
        title = "下拉刷新与空状态",
        group = CatalogGroup.Components,
        glyph = DemoIcons.REFRESH,
        tone = Tone.Secondary,
        page = { RefreshPage(it) },
    ),
    CatalogEntry(
        id = "toolbar",
        title = "工具栏",
        group = CatalogGroup.Components,
        glyph = DemoIcons.TOOLBAR,
        tone = Tone.Secondary,
        page = { ToolbarPage(it) },
    ),
    CatalogEntry(
        id = "editable-grid",
        title = "工具整理",
        group = CatalogGroup.Components,
        glyph = DemoIcons.GRID,
        tone = Tone.Secondary,
        page = { EditableGridPage(it) },
    ),
    CatalogEntry(
        id = "transfer",
        title = "文件传输",
        group = CatalogGroup.Components,
        glyph = DemoIcons.FOLDER,
        tone = Tone.Secondary,
        page = { TransferPage(it) },
    ),
    CatalogEntry(
        id = "loading",
        title = "加载",
        group = CatalogGroup.Components,
        glyph = DemoIcons.LOADING,
        tone = Tone.Secondary,
        page = { LoadingPage(it) },
    ),
    // —— 组件：选择器 ——
    CatalogEntry(
        id = "picker",
        title = "滚筒选择器",
        group = CatalogGroup.Components,
        glyph = DemoIcons.PICKER,
        tone = Tone.Secondary,
        page = { PickerPage(it) },
    ),
    CatalogEntry(
        id = "calendar",
        title = "日历",
        group = CatalogGroup.Components,
        glyph = DemoIcons.CALENDAR,
        tone = Tone.Secondary,
        page = { CalendarPage(it) },
    ),
    CatalogEntry(
        id = "color-migration",
        title = if (supportsWallpaperColors) "系统取色" else "配色",
        group = CatalogGroup.Components,
        glyph = DemoIcons.COLOR_MIGRATION,
        tone = Tone.Secondary,
        page = { ColorMigrationPage(it) },
    ),
    CatalogEntry(
        id = "color",
        title = "颜色选择",
        group = CatalogGroup.Components,
        glyph = DemoIcons.COLOR,
        tone = Tone.Secondary,
        page = { ColorPickerPage(it) },
    ),
    // —— 组件：展示 ——
    CatalogEntry(
        id = "carousel",
        title = "轮播",
        group = CatalogGroup.Components,
        glyph = DemoIcons.CAROUSEL,
        tone = Tone.Secondary,
        page = { CarouselPage(it) },
    ),
    CatalogEntry(
        id = "card-stack",
        title = "堆叠卡片",
        group = CatalogGroup.Components,
        glyph = DemoIcons.CARD_STACK,
        tone = Tone.Secondary,
        page = { CardStackPage(it) },
    ),
    CatalogEntry(
        id = "badge",
        title = "徽标",
        group = CatalogGroup.Components,
        glyph = DemoIcons.BADGE,
        tone = Tone.Secondary,
        page = { BadgePage(it) },
    ),
    CatalogEntry(
        id = "avatar",
        title = "头像",
        group = CatalogGroup.Components,
        glyph = DemoIcons.AVATAR,
        tone = Tone.Secondary,
        page = { AvatarPage(it) },
    ),
    CatalogEntry(
        id = "gauge",
        title = "仪表",
        group = CatalogGroup.Components,
        glyph = DemoIcons.GAUGE,
        tone = Tone.Secondary,
        page = { GaugePage(it) },
    ),
    CatalogEntry(
        id = "chart",
        title = "图表",
        group = CatalogGroup.Components,
        glyph = DemoIcons.CHART,
        tone = Tone.Secondary,
        page = { ChartPage(it) },
    ),
    CatalogEntry(
        id = "icons",
        title = "图标",
        group = CatalogGroup.Components,
        glyph = DemoIcons.ICONS,
        tone = Tone.Tertiary,
        page = { IconsPage(it) },
    ),
    CatalogEntry(
        id = "shapes",
        title = "形状与变形",
        group = CatalogGroup.Components,
        glyph = DemoIcons.SHAPES,
        tone = Tone.Tertiary,
        page = { ShapesPage(it) },
    ),
    // —— 导航 ——
    CatalogEntry(
        id = "navbar",
        title = "导航栏",
        group = CatalogGroup.Navigation,
        glyph = DemoIcons.NAVBAR,
        tone = Tone.Primary,
        page = { NavBarPage(it) },
    ),
    CatalogEntry(
        id = "sharedbar",
        title = "共享顶栏按钮",
        group = CatalogGroup.Navigation,
        glyph = DemoIcons.SHARED_BAR,
        tone = Tone.Primary,
        page = { SharedBarPage(it) },
    ),
    CatalogEntry(
        id = "push",
        title = "侧推",
        group = CatalogGroup.Navigation,
        glyph = DemoIcons.PUSH,
        tone = Tone.Primary,
        page = { PushPage(it) },
    ),
    CatalogEntry(
        id = "page-transitions",
        title = "页面切换",
        group = CatalogGroup.Navigation,
        glyph = DemoIcons.TRANSITION,
        tone = Tone.Primary,
        page = { ui.feice.mochi.demo.pages.PageTransitionsPage(it) },
    ),
    CatalogEntry(
        id = "tab-row",
        title = "页内标签",
        group = CatalogGroup.Navigation,
        glyph = DemoIcons.TAB_ROW,
        tone = Tone.Primary,
        page = { TabRowPage(it) },
    ),
    CatalogEntry(
        id = "tabbar",
        title = "标签栏",
        group = CatalogGroup.Navigation,
        glyph = DemoIcons.TABBAR,
        tone = Tone.Primary,
        page = { TabBarPage(it) },
    ),
    CatalogEntry(
        id = "sheet",
        title = "底部面板",
        group = CatalogGroup.Navigation,
        glyph = DemoIcons.SHEET,
        tone = Tone.Primary,
        page = { SheetPage(it) },
    ),
    CatalogEntry(
        id = "browser",
        title = if (SupportsWebPreview) "内置浏览器" else "浏览器",
        group = CatalogGroup.Navigation,
        glyph = DemoIcons.BROWSER,
        tone = Tone.Primary,
        page = { BrowserPage(it) },
    ),
    CatalogEntry(
        id = "wide-screen",
        title = "横屏与宽屏",
        group = CatalogGroup.Navigation,
        glyph = DemoIcons.WIDE_SCREEN,
        tone = Tone.Primary,
        page = { WideScreenPage(it) },
    ),
    CatalogEntry(
        id = "navigation-rail",
        title = "常驻侧栏",
        group = CatalogGroup.Navigation,
        glyph = DemoIcons.NAVIGATION_RAIL,
        tone = Tone.Primary,
        page = { NavigationRailPage(it) },
    ),
    CatalogEntry(
        id = "guide-host",
        title = "分步引导",
        group = CatalogGroup.Navigation,
        glyph = DemoIcons.IMAGE,
        tone = Tone.Primary,
        page = { GuideHostPage(it) },
    ),
    CatalogEntry(
        id = "sidebar",
        title = "侧边栏",
        group = CatalogGroup.Navigation,
        glyph = DemoIcons.SIDEBAR_ENTRY,
        tone = Tone.Primary,
        page = { SidebarPage(it) },
    ),
    // —— 效果 ——
    CatalogEntry(
        id = "glow",
        title = "按压高光",
        group = CatalogGroup.Effects,
        glyph = DemoIcons.GLOW,
        tone = Tone.Tertiary,
        page = { GlowPage(it) },
    ),
    CatalogEntry(
        id = "elastic",
        title = "形变",
        group = CatalogGroup.Effects,
        glyph = DemoIcons.ELASTIC,
        tone = Tone.Tertiary,
        page = { ElasticPage(it) },
    ),
    CatalogEntry(
        id = "metaball",
        title = "融球连接",
        group = CatalogGroup.Effects,
        glyph = DemoIcons.METABALL,
        tone = Tone.Tertiary,
        page = { MetaballPage(it) },
    ),
    CatalogEntry(
        id = "content",
        title = "内容变换",
        group = CatalogGroup.Effects,
        glyph = DemoIcons.CONTENT,
        tone = Tone.Tertiary,
        page = { ContentPage(it) },
    ),
    CatalogEntry(
        id = "symbol-effect",
        title = "符号效果",
        group = CatalogGroup.Effects,
        glyph = DemoIcons.SYMBOL_EFFECT,
        tone = Tone.Tertiary,
        page = { SymbolEffectPage(it) },
    ),
    CatalogEntry(
        id = "overscroll",
        title = "越界回弹",
        group = CatalogGroup.Effects,
        glyph = DemoIcons.BOUNCE,
        tone = Tone.Tertiary,
        page = { OverscrollPage(it) },
    ),
    CatalogEntry(
        id = "scroll-effects",
        title = "滚动效果",
        group = CatalogGroup.Effects,
        glyph = DemoIcons.SCROLL_EFFECTS,
        tone = Tone.Tertiary,
        page = { ScrollEffectsPage(it) },
    ),
    CatalogEntry(
        id = "mask",
        title = "渐变遮罩",
        group = CatalogGroup.Effects,
        glyph = DemoIcons.MASK,
        tone = Tone.Tertiary,
        page = { MaskPage(it) },
    ),
    CatalogEntry(
        id = "corners",
        title = "连续圆角",
        group = CatalogGroup.Effects,
        glyph = DemoIcons.CORNERS,
        tone = Tone.Tertiary,
        page = { CornersPage(it) },
    ),
    CatalogEntry(
        id = "blur-fx",
        title = "模糊特效",
        group = CatalogGroup.Effects,
        glyph = DemoIcons.BLUR_FX,
        tone = Tone.Tertiary,
        page = { BlurFxPage(it) },
    ),
    CatalogEntry(
        id = "privacy",
        title = "隐私保护",
        group = CatalogGroup.Effects,
        glyph = PrivacyCatalogIcon,
        tone = Tone.Tertiary,
        page = { PrivacyPage(it) },
    ),
    CatalogEntry(
        id = "vibrancy",
        title = "混合字",
        group = CatalogGroup.Effects,
        glyph = DemoIcons.VIBRANCY,
        tone = Tone.Tertiary,
        page = { VibrancyPage(it) },
    ),
).filter { it.id != "keyboard" || KeyboardDemoAvailable } + platformCatalogEntries
