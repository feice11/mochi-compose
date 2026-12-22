# Wide screens and landscape

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/wide-screens.md)

## Window and container widths

On Android and desktop, `MochiDefaults` in `ui.feice.mochi.theme` uses available width. Rotating a phone, entering split screen or resizing a desktop window can change its `MochiWidthClass`.

| Width after horizontal safe insets | Class | Default root navigation | List and detail |
|---|---|---|---|
| Below `600dp` | `Compact` | Bottom bar | One pane |
| At least `600dp` and below `840dp` | `Medium` | Rail | One pane |
| At least `840dp` | `Expanded` | Rail | Two panes |

Each scaffold measures its own container. A `900dp` window with an `88dp` rail leaves `812dp` for the page. A [list and detail scaffold](../components/list-detail.md) there still shows one pane.

`availableWidth()` subtracts the left and right insets from the union of `safeDrawing` and `mandatorySystemGestures`. This includes display cutouts and side navigation bars. `widthClass()` classifies this window width. In a nested layout that already handles insets, pass the available `Dp` to `widthClass(width)`.

```kotlin
val window = MochiDefaults.widthClass()
val width = MochiDefaults.availableWidth()
BoxWithConstraints {
    val pane = MochiDefaults.widthClass(maxWidth)
    Text("$window ($width) / $pane ($maxWidth)")
}
```

### Small windows and split screen

By default Android recreates the activity when a small window or split-screen divider is resized. The page may flash, and state not kept with `rememberSaveable` is lost. Declare in `AndroidManifest.xml` that the app handles size changes, and Mochi layouts update to the new width directly:

```xml
<activity
    android:name=".MainActivity"
    android:configChanges="orientation|screenSize|smallestScreenSize|screenLayout" />
```

Do not add this if your app relies on recreation to switch size-specific resources such as `layout-land`.

## Root tabs

[MochiTabScaffold](../components/tabbar.md) switches to a [navigation rail](../components/navigation-rail.md) (`MochiNavigationRail`) at `MochiDefaults.MediumWidth` (`600dp`). By default (`MochiNavigationRailDefaults.DefaultPreset = PillPreset`), the `88dp` edge-docked rail sits on the start side, renders a `56×32dp` `secondaryContainer` pill around the selected icon, shows the label only on the selected item (`selectedLabelOnly = true`), and lets the active page's `MochiTitleBar` scroll-edge material extend across the docked rail without a vertical seam. Configure alternative presets (`TilePreset`, `FloatingPreset`, `IconOnlyPreset`, `AccentOnlyPreset`), section dividers (`railDividersAfter`), or bottom pinned controls (`railFooter` with `MochiNavigationRailItem`) through `MochiTabScaffold`'s `rail*` parameters. The selected tab and each tab's scroll position survive the switch; reselecting the current tab scrolls to the top, and custom scrollers register `MochiTabReselectHandler`.

With the rail, `LocalMochiBottomBarInset` is zero. Custom lists can still use `MochiTabScaffoldDefaults.contentBottomPadding()` to clear the system navigation bar. To keep bottom tabs at all widths, pass `adaptiveNavigation = false`.

```kotlin
MochiTabScaffold(items = tabs, adaptiveNavigation = false) { index ->
    Text(tabs[index].label)
}
```

## Text width and short windows

[Title scaffolds](../components/navbar.md) center their content and cap it at `MochiDefaults.ContentMaxWidth` (`640dp` including `16dp` on each side). Keep this width for forms and reading. For a grid or a preview beside controls, set `LocalMochiContentMaxWidth` on that page. A finite value such as `960.dp` sets a new limit. `Dp.Infinity` removes it. Horizontal safe insets still apply.

```kotlin
CompositionLocalProvider(LocalMochiContentMaxWidth provides Dp.Infinity) {
    MochiLazyLargeTitleScaffold(title = "Library") {
        item { Text("Photos") }
    }
}
```

`MochiDefaults.isCompactHeight()` returns true for a window shorter than `480dp`. Large-title scaffolds then show only the compact top-bar title, keeping the search slot. The height check uses the window, independent of the keyboard inset. Save the selected item and editable values with `rememberSaveable` outside width-dependent branches.

## Overlays

At `600dp` of usable width, a [sheet](../components/sheet.md) centers with at least `16dp` on each side and a maximum width of `640dp`; on desktop windows, `MochiSheetDefaults.ShrinkBackdrop` defaults to `false` so `Modifier.mochiSheetBackdrop(state)` keeps the rear window unscaled (pass `shrink = true` to opt into stacked-card recession). [Dialogs](../components/dialog.md) scroll long content and keep actions in view when space permits. [Menus](../components/dropdown.md) and [popovers](../components/popover.md) account for side insets and the keyboard. Built-in controls display a concentric G2 focus ring (`Modifier.mochiFocusRing`) during keyboard `Tab` and arrow-key navigation while suppressing focus outlines on mouse and touch clicks; desktop JVM windows can pair custom window chrome with `ui.feice.mochi.window.MochiWindowTitleBar(title, modifier, dragModifier, icon, actions)`.

Open **Navigation → Landscape and wide screens** in the demo. Resize the window and compare the reported window width with the content width after changing the limit.
