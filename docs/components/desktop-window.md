# Desktop window and top bar

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/desktop-window.md)

> The desktop target is in Alpha. The APIs on this page may change in any release and are not published to Maven Central. Mochi targets Jetpack Compose (AndroidX) first.

The desktop window host `MochiDesktopWindow`, integrated navigation top bar `MochiDesktopTopBar`, full-width scaffold `MochiDesktopTopBarScaffold`, compact window title bar `MochiWindowTitleBar`, traffic-light control cluster `MochiWindowTrafficLights`, window-level back state `MochiWindowBackState`, and desktop hover tooltip `MochiWindowTooltip` live in `ui.feice.mochi.window` (`desktopMain`).

## One-line desktop window host (`MochiDesktopWindow`)

`MochiDesktopWindow` packages an undecorated Compose desktop window together with native OS window integration so desktop apps do not need to duplicate native frame bridges, drag gestures, or modal dimming glue:

- **Native 64-bit Windows frame bridge**: Attaches `WS_OVERLAPPEDWINDOW` and DWM attributes on supported Windows systems, preserving native open, minimize, maximize, restore, and close animations as well as Aero Snap and `Win + Arrow` tiling. `WM_NCCALCSIZE` aligns maximized bounds to the target monitor's work area without spilling onto secondary monitors or covering the taskbar, while window moves clamp `y >= rcWork.top` so the title bar never escapes above the monitor's work area.
- **Graceful non-Windows fallback**: On macOS and Linux, falls back automatically to Compose drag gestures, double-click maximize/restore, edge and corner docking, top work-area clamping, and 8-way resize handles behind the same `MochiDesktopWindowScope` API.
- **Window-level back routing**: Provides a built-in `MochiWindowBackState` and `NavigationEventDispatcher` host that unifies in-page `BackHandler` callbacks, the mouse back side button (`PointerButton.Back` / `XButton1`), and the `Alt + Left` keyboard shortcut.
- **Synchronized modal dimming**: When paired with `MochiDesktopTopBar`, `MochiWindowTitleBar`, or `MochiWindowScaffold`, opening an in-window dialog, sheet, or menu dims the top bar in sync with the modal scrim while keeping the outermost window controls interactive above the overlay.
- **Mouse wheel and Precision Touchpad routing**: Disables Compose Desktop's default 100ms linear wheel tween. Discrete mouse wheel ticks run through a frame-paced exponential decay smoother (`tau = 34ms`) that responds on the initial event frame, accumulates consecutive notches, and stops cleanly at scroll bounds without rubber-banding. Windows Precision Touchpad `WM_MOUSEWHEEL` streams pass through 1:1 with zero buffering, preserving native OS inertia and boundary elasticity.
- **ClearType subpixel text rasterization**: Controlled by `subpixelText` (defaults to `isMochiSubpixelTextDefaultEnabled`: `true` on Windows, `false` on macOS and Linux) or standalone `ProvideMochiDesktopTypography(subpixelText = ...)`. When enabled on an opaque window with OS ClearType active, aligns `SkiaLayer` pixel geometry to the display's `RGB_H` or `BGR_H` layout and applies `FontSmoothing.SubpixelAntiAlias` with scale-matched `FontHinting` across `MochiTheme.textStyles`. Setting `subpixelText = false` restores Compose's default grayscale anti-aliasing and resets `SkiaLayer` pixel geometry to `UNKNOWN`, taking effect immediately at runtime. Offscreen translucent layers such as liquid-glass bars, frosted surfaces, and active blur transitions keep grayscale anti-aliasing during compositing.
- **Flicker-free resize and live DPI / resolution sync**: Fills newly exposed areas with the active theme background across both Direct3D `SkiaLayer` passes and native `WM_ERASEBKGND`, and forces synchronous layout before immediate resize presents. Handles `WM_DPICHANGED`, `WM_DISPLAYCHANGE`, and `WM_SETTINGCHANGE` so runtime OS scale or resolution changes realign monitor work-area bounds, child canvas dimensions, `LocalDensity`, and top-bar hit regions.

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiNavigationRail
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.dynamicMochiColorScheme
import ui.feice.mochi.window.MochiDesktopTopBar
import ui.feice.mochi.window.MochiDesktopWindow

fun main() = application {
    val windowState = rememberWindowState(size = DpSize(1080.dp, 720.dp))
    var railIndex by remember { mutableIntStateOf(0) }
    val subStack = remember { mutableStateListOf<String>() }
    val railItems = persistentListOf(
        MochiTabItem("Workspace") { tint -> MochiLucideIcon("house", null, tint = tint) },
        MochiTabItem("Packages") { tint -> MochiLucideIcon("folder", null, tint = tint) },
    )
    val breadcrumbs = remember(railIndex, subStack.size) {
        (listOf(railItems[railIndex].label) + subStack).toImmutableList()
    }

    MochiDesktopWindow(
        onCloseRequest = ::exitApplication,
        state = windowState,
        title = "Mochi Desktop",
        decorator = { content ->
            MochiTheme(colors = dynamicMochiColorScheme(darkTheme = false)) {
                content()
            }
        },
        topBar = {
            MochiDesktopTopBar(
                breadcrumbs = breadcrumbs,
                canNavigateBack = subStack.isNotEmpty(),
                onNavigateBack = { if (subStack.isNotEmpty()) subStack.removeAt(subStack.lastIndex) },
                canNavigateHome = subStack.size >= 2,
                onNavigateHome = { subStack.clear() },
                onBreadcrumbClick = { idx ->
                    while (subStack.size > idx) subStack.removeAt(subStack.lastIndex)
                },
            )
        },
    ) {
        Row(Modifier.fillMaxSize()) {
            MochiNavigationRail(
                items = railItems,
                selectedIndex = railIndex,
                onSelect = {
                    railIndex = it
                    subStack.clear()
                },
                modifier = Modifier.fillMaxHeight(),
            )
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                Text(breadcrumbs.joinToString(" › "))
            }
        }
    }
}
```

If your application already manages its own undecorated `Window`, call `MochiDesktopWindowFrame(window = window, state = windowState, onCloseRequest = ...) { ... }` to obtain the same native frame bridge, fallback gestures, and `MochiDesktopWindowScope`.

### `MochiDesktopWindow` parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `onCloseRequest` | `() -> Unit` | Required | Invoked when the user clicks the close button or triggers a system close command |
| `state` | `WindowState` | `rememberWindowState()` | Compose window size, position, and placement state |
| `visible` | `Boolean` | `true` | Whether the window is visible |
| `title` | `String` | `"Mochi"` | Window title shown in the taskbar and default title bar |
| `icon` | `Painter?` | `null` | Compose window icon painter |
| `awtIcons` | `List<java.awt.Image>` | `emptyList()` | Multi-resolution icon images applied to the AWT window |
| `resizable` | `Boolean` | `true` | Enables interactive resizing and maximize |
| `minimumSize` | `java.awt.Dimension` | `Dimension(320, 400)` | Minimum window dimensions |
| `controlsStyle` | `MochiWindowControlsStyle` | `TrafficLights` | Window control style for the default title bar and modal overlay pass |
| `trafficLightOrder` | `MochiWindowTrafficLightOrder` | `RightAligned` | Traffic-light ordering (close button at the outer right corner by default) |
| `labels` | `MochiWindowControlLabels` | `MochiWindowControlLabels()` | Accessibility and tooltip labels for back and window control buttons |
| `backEnabled` | `Boolean` | `true` | Enables mouse side-button and `Alt + Left` window-level back routing |
| `fallbackOnBack` | `(() -> Boolean)?` | `null` | Fallback handler invoked when no active in-page `BackHandler` consumes back |
| `subpixelText` | `Boolean` | `isMochiSubpixelTextDefaultEnabled` | Enables ClearType subpixel text rasterization (`true` by default on Windows, `false` on other OSes; reverts to Compose's default grayscale anti-aliasing when `false` and updates immediately at runtime) |
| `onPreviewKeyEvent` | `(KeyEvent) -> Boolean` | `{ false }` | Preview key listener evaluated before window shortcuts |
| `onKeyEvent` | `(KeyEvent) -> Boolean` | `{ false }` | Standard window key listener (evaluated before `Alt + Left`) |
| `titleBarIcon` | `@Composable () -> Unit` | `{}` | Brand icon slot for the default `MochiWindowTitleBar` |
| `decorator` | `@Composable (@Composable () -> Unit) -> Unit` | `{ it() }` | Outer wrapper around the window frame (recommended place for the root `MochiTheme`) |
| `topBar` | `(@Composable MochiDesktopWindowScope.() -> Unit)?` | `null` | Custom top bar slot (for example `MochiDesktopTopBar`); renders `MochiWindowTitleBar` when `null` |
| `content` | `@Composable MochiDesktopWindowScope.() -> Unit` | Required | Window body receiving `dragModifier`, `hitRegions`, `backState`, `windowActive`, `maximized`, `isNativeWindowsFrameActive`, and `minimize()` / `toggleMaximize()` / `close()` |

## Integrated desktop top bar (`MochiDesktopTopBar`)

`MochiDesktopTopBar` merges hierarchical navigation and window controls into one full-width bar tailored for desktop workspaces, launchers, and multi-level utilities:

- **Animated back cluster**: The top-start back button enters and exits smoothly with `MochiBlurVisibility` rather than snapping in or out. When switching between a `rootNavigationIcon` and the back state, `MochiMorphIcon` morphs strokes in place. On deep sub-pages (`canNavigateHome = true`), an additional home-reset button fades in next to the back button.
- **Hierarchical breadcrumbs with blur transitions**: Passing `breadcrumbs` renders ancestor path segments alongside the active page title, transitioning labels smoothly via `MochiBlurText`. When `onBreadcrumbClick` is supplied, ancestor segments become clickable targets automatically excluded from native `HTCAPTION` drag hit-testing.
- **Quick destinations and actions**: Supports capsule quick-destination pills (`MochiDesktopTopBarDestination`, with optional text labels and `badgeCount`) plus a trailing `actions` slot (`MochiDesktopTopBarIconButton`). Right-side actions and window controls are measured before the title area so they are never pushed off or clipped in narrow windows.
- **Seamless full-width bar across rail and content**: `MochiDesktopTopBarScaffold` places `topBar` across the entire window width above a docked `MochiNavigationRail` and the main content area, allowing `mochiScrollEdgeFade` frosted/solid materials and the bottom hairline to span rail and body without any vertical seam.

### `MochiDesktopTopBar` key parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `breadcrumbs` / `title` | `ImmutableList<String>` / `String` | Required | Path segments (last item is the active title) or a single title string |
| `subtitle` | `String?` | `null` | Optional secondary caption below the title |
| `canNavigateBack` | `Boolean` | `backState.canNavigateBack` (scope overload) | Controls visibility of the back button |
| `onNavigateBack` | `(() -> Unit)?` | `{ backState.navigateBack() }` (scope overload) | Callback invoked when the back button is clicked |
| `canNavigateHome` | `Boolean` | `false` | Reveals a one-tap return-to-root button next to the back button |
| `onNavigateHome` | `(() -> Unit)?` | `null` | Callback invoked when the home-reset button is clicked |
| `homeLabel` | `String` | `"回到首页"` | Accessibility label and hover tooltip text for the home-reset button |
| `onBreadcrumbClick` | `((index: Int) -> Unit)?` | `null` | Makes ancestor breadcrumb segments clickable when non-null |
| `destinations` | `ImmutableList<MochiDesktopTopBarDestination>` | `persistentListOf()` | Quick-destination pills displayed on the trailing side |
| `selectedDestinationIndex` | `Int` | `-1` | Active destination index |
| `onSelectDestination` | `((Int) -> Unit)?` | `null` | Callback invoked when a quick destination is clicked |
| `background` | `Color` | `MochiDefaults.groupedBackground()` | Bar fill color passed to `mochiScrollEdgeFade` |
| `backgroundProgress` | `() -> Float` | `{ 1f }` | Opacity progress (`0f..1f`) for bar fill and bottom hairline |
| `height` | `Dp` | `46.dp` | Bar height (at least `48.dp` when `controlsStyle == Windows`) |
| `controlsStyle` | `MochiWindowControlsStyle` | `TrafficLights` | Window control style (`TrafficLights` or `Windows` capsule group) |
| `trafficLightOrder` | `MochiWindowTrafficLightOrder` | `RightAligned` | Dot order: `RightAligned` (close button at the outer right corner) or `MacOs` |
| `trafficLightColors` | `MochiWindowTrafficLightColors` | `MochiWindowTitleBarDefaults.trafficLightColors()` | Three-dot color palette |
| `labels` | `MochiWindowControlLabels` | `MochiWindowControlLabels()` | Accessibility and tooltip strings for back, minimize, maximize, restore, and close |
| `leadingIcon` | `(@Composable () -> Unit)?` | `null` | Optional brand icon slot before the title |
| `actions` | `(@Composable RowScope.() -> Unit)?` | `null` | Trailing icon action slot |

When an app only needs a slim window chrome bar above self-contained page navigation, use `MochiWindowScaffold` or `MochiWindowTitleBar` directly. Custom interactive widgets placed inside a custom drag bar can apply `Modifier.mochiWindowInteractiveRegion(hitRegions)` so native Windows `HTCAPTION` hit-testing passes pointer clicks through to Compose.

## Theme-aware traffic lights (`MochiWindowTrafficLights`)

`MochiWindowTitleBarDefaults.trafficLightColors()` adapts the three window dots to the active theme, and `MochiWindowTrafficLights` can also be rendered standalone:

- **Mochi dynamic Monet palette**: Derives harmonized green (maximize/restore), amber (minimize), and coral-red (close) hues from `MochiTheme.colorScheme.primary` so the dots blend naturally with dynamic seed palettes while keeping clear action semantics.
- **Standard iOS and Nothing palette**: Switches automatically to classic `#FF5F57`, `#FEBC2E`, and `#28C840` under `iosControlPalette` or `nothingControlPalette` (or via `MochiWindowTitleBarDefaults.monetTrafficLights(monet = false)`).
- **Unfocused dimming and hover glyphs**: When `windowActive = false`, all three dots soften into neutral gray; hovering anywhere across the cluster illuminates the three colors and reveals crisp `×`, `−`, and `+` vector glyphs simultaneously.

## Desktop hover tooltip (`MochiWindowTooltip`)

`MochiWindowTooltip` provides a lightweight desktop hover tooltip that wraps any `MochiIconButton`, `MochiBarIconButton`, `MochiDesktopTopBarIconButton`, or custom control:

- **Window-level warm-hover timing**: Opens after `420ms` on initial hover, switches across neighboring controls in `80ms` within a `600ms` warm window after pointer exit, and dismisses immediately on click.
- **Theme material adaptation**: Renders as refractive liquid glass (`GlassRole.Menu`) automatically when menu glass is enabled in `MochiTheme.materials` and a window glass source is available; otherwise uses a solid continuous-corner surface (`MochiRoundedRectangle(8.dp)`) with `MochiTheme.shadows.low` soft shadow and no border.
- **Edge-aware placement**: Supports `MochiWindowTooltipPlacement.Auto` (defaults below the anchor and flips above when bottom clearance is tight), `Below`, and `Above`, clamping horizontally within an `8.dp` window margin.

For cross-platform tooltips that also support Android long-press inspection, use `ui.feice.mochi.basic.MochiTooltip`; see [Tooltip](tooltip.md).

```kotlin
import androidx.compose.runtime.Composable
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.window.MochiWindowTooltip
import ui.feice.mochi.window.MochiWindowTooltipPlacement

@Composable
fun RefreshAction(onClick: () -> Unit) {
    MochiWindowTooltip(
        text = "Sync local configuration",
        placement = MochiWindowTooltipPlacement.Auto,
    ) {
        MochiIconButton(onClick = onClick) {
            MochiLucideIcon("refresh-cw", contentDescription = "Sync local configuration")
        }
    }
}
```

### `MochiWindowTooltip` parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `text` | `String` | Required | Tooltip text; blank values suppress the popup |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the anchor wrapper |
| `enabled` | `Boolean` | `true` | Enables hover detection and popup rendering |
| `delayMillis` | `Long` | `420L` | Cold-hover delay in milliseconds before showing |
| `placement` | `MochiWindowTooltipPlacement` | `Auto` | Preferred popup side: `Auto`, `Below`, or `Above` |
| `content` | `@Composable () -> Unit` | Required | Wrapped target control (an overload accepting a shared `MutableInteractionSource` is also available) |

See [DesktopWindowPage.kt](../../example-desktop/src/main/kotlin/ui/feice/mochi/demo/pages/DesktopWindowPage.kt) and [Main.kt](../../example-desktop/src/main/kotlin/ui/feice/mochi/demo/Main.kt) for complete working examples.
