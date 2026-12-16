// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.demo.about.AboutPage
import ui.feice.mochi.demo.catalog.CatalogGrid
import ui.feice.mochi.demo.catalog.CatalogGroup
import ui.feice.mochi.demo.catalog.CatalogSearchPage
import ui.feice.mochi.demo.catalog.CatalogSearchRoute
import ui.feice.mochi.demo.catalog.catalog
import ui.feice.mochi.demo.catalog.catalogSearchTitle
import ui.feice.mochi.demo.catalog.catalogShortcuts
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.pages.PushStepPage
import ui.feice.mochi.demo.pages.SharedBarRoutePage
import ui.feice.mochi.demo.pages.StretchyHeaderDemoPage
import ui.feice.mochi.demo.pages.StretchyHeaderRoute
import ui.feice.mochi.demo.pages.StretchyHeaderTitle
import ui.feice.mochi.demo.pages.blurfx.BlurFxPage
import ui.feice.mochi.demo.pages.sharedBarRouteTitle
import ui.feice.mochi.demo.theme.GlassPresetPage
import ui.feice.mochi.demo.theme.GlassPresetRoute
import ui.feice.mochi.demo.theme.ThemeSection
import ui.feice.mochi.demo.theme.ThemeTab
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.navigation.MochiTabScaffoldState
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.navigation.rememberMochiTabScaffoldState
import ui.feice.mochi.theme.ThemeController

/** 演示 app。路由：目录条目的 id；侧推演示是 "push/页码"，共享顶栏演示是 "bar/序号" 或 "bar/folder/深度"。 */
@Composable
fun DemoApp(
    controller: ThemeController,
    modifier: Modifier = Modifier,
    initialRoute: String = "home",
    initialBlurSection: Int = -1,
    shortcutsEnabled: Boolean = true,
) {
    val prefs = rememberDemoSettings("demo_catalog")
    var listMode by remember(prefs) { mutableStateOf(prefs.getBoolean("list_view", false)) }
    val changeView: (Boolean) -> Unit = remember(prefs) {
        { list ->
            listMode = list
            prefs.edit().putBoolean("list_view", list).apply()
        }
    }
    val homeTabs = rememberMochiTabScaffoldState()
    val nav = rememberMochiNavigator(initialRoute)
    ProvideMochiOverscroll {
        MochiNavHost(
            nav,
            modifier.catalogShortcuts(
                enabled = shortcutsEnabled,
                onSearch = { if (nav.current != CatalogSearchRoute) nav.push(CatalogSearchRoute) },
                onBack = { nav.pop() },
            ),
            predictiveBack = LocalDemoAppearance.current?.predictiveBack ?: true,
        ) { route ->
            when {
                route == "home" -> HomeScreen(controller, homeTabs, listMode, changeView)

                route == "about" -> AboutPage()

                route == CatalogSearchRoute -> CatalogSearchPage { list ->
                    changeView(list)
                    if (homeTabs.selectedIndex == 3) homeTabs.select(0)
                    nav.popTo(0)
                }

                route.startsWith("theme/") -> ThemeTab(controller, initialSection = themeSectionForRoute(route))

                route == GlassPresetRoute -> GlassPresetPage()

                // 兼容旧版本保存的路由（一镜到底说明页已删），进侧推页
                route == "peer" || route.startsWith("app/") ->
                    catalog.firstOrNull { it.id == "push" }?.let { it.page(it) } ?: HomeScreen(controller, homeTabs, listMode, changeView)

                route.startsWith("push/") -> PushStepPage(route.removePrefix("push/").toIntOrNull() ?: 1)

                route.startsWith("bar/") -> SharedBarRoutePage(route.removePrefix("bar/"))

                route == StretchyHeaderRoute -> StretchyHeaderDemoPage()

                else -> {
                    val entry = catalog.firstOrNull { it.id == route }
                    when {
                        entry == null -> HomeScreen(controller, homeTabs, listMode, changeView)
                        route == "blur-fx" && initialBlurSection >= 0 -> BlurFxPage(entry, initialSection = initialBlurSection)
                        else -> entry.page(entry)
                    }
                }
            }
        }
    }
}

/** 路由在返回历史菜单里显示的标题 */
internal fun routeTitle(route: String): String = when {
    route == "home" -> tr("首页")
    route == "about" -> tr("关于")
    route == CatalogSearchRoute -> catalogSearchTitle()
    route.startsWith("theme/") -> themeSectionForRoute(route).title
    route == GlassPresetRoute -> tr("玻璃样式")
    route == StretchyHeaderRoute -> StretchyHeaderTitle
    route == "peer" || route.startsWith("app/") -> catalog.firstOrNull { it.id == "push" }?.title ?: route
    route.startsWith("push/") -> route.removePrefix("push/").let { tr("第 $it 页", "Page $it", "Página $it") }
    route.startsWith("bar/") -> sharedBarRouteTitle(route.removePrefix("bar/"))
    else -> catalog.firstOrNull { it.id == route }?.title ?: route
}

private fun themeSectionForRoute(route: String): ThemeSection =
    ThemeSection.entries.firstOrNull { it.name == route.substringAfter('/') } ?: ThemeSection.Appearance

@Composable
private fun HomeScreen(
    controller: ThemeController,
    homeTabs: MochiTabScaffoldState,
    listMode: Boolean,
    changeView: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = remember(DemoLanguage.locale) {
        persistentListOf(
            MochiTabItem(tr("组件"), selectedIcon = {
                Glyph(DemoIcons.GRID, it, size = 22, filled = true)
            }) { Glyph(DemoIcons.GRID, it, size = 22) },
            MochiTabItem(tr("效果"), selectedIcon = {
                Glyph(DemoIcons.EFFECTS, it, size = 22, filled = true)
            }) { Glyph(DemoIcons.EFFECTS, it, size = 22) },
            MochiTabItem(tr("导航"), selectedIcon = {
                Glyph(DemoIcons.NAVIGATION, it, size = 22, filled = true)
            }) { Glyph(DemoIcons.NAVIGATION, it, size = 22) },
            MochiTabItem(tr("主题"), selectedIcon = {
                Glyph(DemoIcons.PALETTE, it, size = 22, filled = true)
            }) { Glyph(DemoIcons.PALETTE, it, size = 22) },
        )
    }
    MochiTabScaffold(
        items = tabs,
        state = homeTabs,
        collapseOnScroll = false,
        modifier = modifier,
        behavior = MochiTabBarDefaults.iconOnlyBehavior(selectedLabelOnly = true),
    ) { page ->
        when (page) {
            0 -> CatalogGrid(tr("组件"), ComponentEntries, listMode, changeView)
            1 -> CatalogGrid(tr("效果"), EffectEntries, listMode, changeView)
            2 -> CatalogGrid(tr("导航"), NavigationEntries, listMode, changeView)
            else -> ThemeTab(controller)
        }
    }
}

private val ComponentEntries = catalog.filter { it.group == CatalogGroup.Components }.toImmutableList()
private val EffectEntries = catalog.filter { it.group == CatalogGroup.Effects }.toImmutableList()
private val NavigationEntries = catalog.filter { it.group == CatalogGroup.Navigation }.toImmutableList()
