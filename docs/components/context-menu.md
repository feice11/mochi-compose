# Context Menu

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/context-menu.md)

In `ui.feice.mochi.basic`. `MochiContextMenu` wraps cards, list rows, photo thumbnails, home-screen icons, and chat bubbles with an iOS 26 `UIContextMenuInteraction`-style long-press preview and detached action menu powered by the same menu engine as [`MochiDropdown`](dropdown.md), paired with `MochiReactionBar` for Tapback strips and `MochiWebPreviewCard` for live webpage previews.

- **Press anticipation**: On touch down, the wrapped content smoothly shrinks toward `0.95×` over the system long-press timeout. Releasing early, dragging past touch slop, or cancelling pointer input springs it back to `1.0×` so normal taps and parent scrolling proceed uninterrupted.
- **Full-screen live frosted backdrop blur**: While open (`blurBackdrop = true` by default), API 31+ devices running at `MochiGraphicsLevel.High` or higher blur the existing window backdrop layer directly up to `22.dp` with a soft scrim tint (zero extra scene recording), falling back cleanly to `MochiDefaults.scrim()` when disabled, when no backdrop source is present, or on earlier Android versions.
- **Dual preview stage**:
  - **In-place lift and safe-area shift (`preview == null`)**: Designed for chat bubbles, list rows, and app icons. When everything fits within safe bounds, the card lifts in place (`1.02×`) with a dual-layer floating shadow; when near the top or bottom edge, it shifts vertically so `[accessory] -> 8.dp -> [card] -> 10.dp -> [menu]` stack inside the safe area with zero overlap and fly 1:1 back to the anchor on close.
  - **Rich preview platter morph (`preview != null`)**: Designed for web links, multi-message conversation peeks, and photo grids. The container morphs smoothly from the anchor (`cornerRadius`) to the expanded platter (`previewCornerRadius`), crossfading inside a G2 continuous-corner clip from the scaled source to the uniformly scaled `preview()`, with optional tap-to-commit (`onPreviewClick`) featuring `0.985×` press deformation and confirmation haptics.
- **Continuous slide-to-select**: Keep your finger down after opening, slide onto an option (firing a haptic tick per row), and release to select. Releasing outside the rows leaves the menu open until tapping outside or pressing Back.

## Usage

```kotlin
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiContextMenu
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.shape.MochiRoundedRectangle

val cardRadius = 20.dp

MochiContextMenu(
    items = persistentListOf(
        MochiItem(
            label = "Copy",
            icon = { tint -> MochiLucideIcon("copy", tint = tint) },
        ),
        MochiItem(
            label = "Delete",
            destructive = true,
            divider = true,
            icon = { tint -> MochiLucideIcon("trash", tint = tint) },
        ),
    ),
    onItemClick = { index -> /* Handle first-level item click */ },
    shape = MochiRoundedRectangle(cardRadius),
    cornerRadius = cardRadius,
) {
    PhotoThumbnailCard()
}
```

> [!IMPORTANT]
> `content` is composed both in place and inside the overlay preview. Hoist mutable state above `MochiContextMenu` rather than storing internal `remember` state inside `content`.

### Rich Preview Platter Morph and Live Webpage Preview (`MochiWebPreviewCard`)

Pass `preview` and `onPreviewClick` to morph a compact link bubble or bookmark row into a Safari / Messages-style live webpage preview card connected to [`MochiBrowserSheet`](browser-sheet.md):

```kotlin
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiBrowserSheet
import ui.feice.mochi.basic.MochiContextMenu
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiWebPreviewCard
import ui.feice.mochi.basic.rememberMochiBrowserState
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.shape.MochiRoundedRectangle

val browser = rememberMochiBrowserState()
val url = "https://github.com/feice11/mochi"

MochiContextMenu(
    items = persistentListOf(
        MochiItem(
            label = "Open Link",
            icon = { MochiLucideIcon("compass", tint = it) },
            onClick = { browser.open(url) },
        ),
        MochiItem(
            label = "Copy Link",
            divider = true,
            icon = { MochiLucideIcon("copy", tint = it) },
            onClick = { copyToClipboard(url) },
        ),
    ),
    shape = MochiRoundedRectangle(18.dp),
    cornerRadius = 18.dp,
    previewCornerRadius = 24.dp,
    onPreviewClick = { browser.open(url) },
    preview = {
        MochiWebPreviewCard(
            url = url,
            title = "Mochi Repository",
        )
    },
) {
    LinkBookmarkRow()
}

MochiBrowserSheet(browser)
```

### Chat Tapback Reaction Strip (`MochiReactionBar`)

Attach `MochiReactionBar` to the `accessory` slot on chat bubbles. Inside `MochiContextMenu`, items grow from `0.38×` with the menu spring and appear in sequence as the content becomes visible. The same values drive closing and reversal; mounted standalone, items pop in from `0.4×` at `16ms` intervals using `MochiMotionTokens.Bounce`. The strip supports horizontal overflow scrolling, press-and-scrub horizontal magnification (`+24%` scale and `-4.dp` lift with per-item haptic ticks), and frosted liquid-glass refraction when `MochiTheme.materials.menuGlass` (`menu ?: bar`) is enabled:

```kotlin
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiContextMenu
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiReactionBar
import ui.feice.mochi.basic.MochiReactionItem
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.theme.LocalContentColor

val reactions = persistentListOf(
    MochiReactionItem("heart", "Heart", selectedTint = Color(0xFFFF2D55)) { selected ->
        MochiLucideIcon(
            name = "heart",
            style = MochiIconStyle.Filled,
            tint = if (selected) Color(0xFFFF2D55) else LocalContentColor.current,
            size = 20.dp,
        )
    },
    MochiReactionItem("up", "Thumbs Up", selectedTint = Color(0xFF007AFF)) { selected ->
        MochiLucideIcon(
            name = "thumbs-up",
            style = MochiIconStyle.Filled,
            tint = if (selected) Color(0xFF007AFF) else LocalContentColor.current,
            size = 20.dp,
        )
    },
)

MochiContextMenu(
    items = persistentListOf(
        MochiItem(label = "Reply", onClick = ::reply),
        MochiItem(label = "Copy", onClick = ::copyMessage),
        MochiItem(label = "Delete", destructive = true, divider = true, onClick = ::deleteMessage),
    ),
    accessory = { close ->
        MochiReactionBar(
            items = reactions,
            selectedIndex = currentReactionIndex,
            onSelect = { index ->
                updateReaction(index)
                close()
            },
        )
    },
) {
    MessageBubble()
}
```

## Parameters

### `MochiContextMenu`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `items` | `List<MochiItem>` | Required | Menu items (pass `persistentListOf(...)`); shares `MochiItem` with [`MochiDropdown`](dropdown.md) and ignores long-press gestures when empty |
| `onItemClick` | `(Int) -> Unit` | `{}` | First-level selection callback invoked after `MochiItem.onClick`; optional when every item defines `onClick` |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the content wrapper |
| `enabled` | `Boolean` | `true` | Controls the long-press gesture and accessibility long-click action; setting `false` while open dismisses the active menu |
| `shape` | `Shape` | `MochiTheme.shapes.extraLarge` | Outline shape of the source content in place and in the overlay |
| `cornerRadius` | `Dp` | `28.dp` | Source card corner radius used for shadow and rich-preview starting curvature; match `shape` |
| `colors` | `MochiDropdownColors` | `MochiDropdownDefaults.dropdownColors()` | Colors for the menu panel, sliding highlight, press glow, destructive items, and shadow |
| `behavior` | `MochiDropdownBehavior` | `MochiDropdownDefaults.behavior()` | Configures `itemLayout`, `hapticProfile`, and `dismissDelayMillis`; horizontal `align` adapts to the card's half of the window |
| `physics` | `MochiDropdownPhysics` | `MochiDropdownDefaults.physics()` | G2 corner curvature smoothing and outside-panel rubber-band cap |
| `motion` | `MochiMotion` | `MochiTheme.motionScheme.menu` | Controls item `stagger`; resolves to `MochiMotions.Ios27Menu` in liquid glass mode when left at the default |
| `menuWidth` | `Dp` | `MochiDropdownDefaults.MenuWidth` | Menu panel width (independent of card width; defaults to `250.dp` in liquid glass mode) |
| `blurBackdrop` | `Boolean` | `true` | Applies a live `22.dp` frosted Gaussian blur to the window backdrop on API 31+ at `MochiGraphicsLevel.High` or above |
| `previewCornerRadius` | `Dp` | `24.dp` | Target corner radius of the expanded rich preview platter when `preview` is provided |
| `onPreviewClick` | `(() -> Unit)?` | `null` | Optional commit callback invoked when tapping the settled preview platter (fires confirmation haptic and closes the menu) |
| `preview` | `(@Composable () -> Unit)?` | `null` | Optional expanded rich preview composable (`MochiWebPreviewCard`, conversation peek card, or wide photo platter) |
| `accessory` | `(@Composable (close: () -> Unit) -> Unit)?` | `null` | Optional accessory slot placed above the card (such as `MochiReactionBar`); invoke `close()` to dismiss the menu |
| `content` | `@Composable () -> Unit` | Required | Wrapped target content (composed in place and in the overlay preview) |

### `MochiReactionBar`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `items` | `ImmutableList<MochiReactionItem>` | Required | Reaction items displayed in the strip |
| `onSelect` | `(Int) -> Unit` | Required | Invoked with the selected item index on tap or scrub release |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the capsule (`46.dp` height, `38.dp` circular targets, `4.dp` spacing, `6.dp` horizontal padding) |
| `selectedIndex` | `Int` | `-1` | Currently selected item index; `-1` indicates no active selection |
| `onMoreClick` | `(() -> Unit)?` | `null` | Optional callback for a trailing circular `+` button; omitted when `null` |
| `colors` | `MochiReactionBarColors` | `MochiReactionBarDefaults.colors()` | Solid container fill, hairline border, floating shadow, and default selection colors |

### `MochiReactionItem`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `id` | `String` | Required | Stable unique identifier used as the item composition key |
| `contentDescription` | `String` | Required | Accessibility label announced by screen readers |
| `selectedTint` | `Color` | `Color.Unspecified` | Accent color for the selected icon and translucent selection pill; uses `MochiReactionBarColors` when `Color.Unspecified` |
| `icon` | `@Composable (selected: Boolean) -> Unit` | Required | Icon slot receiving whether this item is selected (`LocalContentColor` is pre-populated) |

### `MochiReactionBarDefaults` & `MochiReactionBarColors`

`MochiReactionBarDefaults` metrics and color factory:

| Name | Value | Description |
|---|---|---|
| `BarHeight` | `46.dp` | Overall capsule bar height |
| `ItemSize` | `38.dp` | Circular hit-target diameter for each reaction item and the trailing `+` button |
| `ItemSpacing` | `4.dp` | Horizontal gap between adjacent items |
| `HorizontalPadding` | `6.dp` | Start and end inner padding of the capsule |
| `colors(...)` | `MochiReactionBarColors` | Builds theme-aware reaction bar colors |

`MochiReactionBarColors` (`MochiReactionBarDefaults.colors(...)`):

| Name | Default | Description |
|---|---|---|
| `container` | `Color.White` (light) / `surfaceContainerHigh` (dark) | Solid capsule fill color when menu glass is inactive |
| `content` | `MochiTheme.colorScheme.onSurface` | Unselected reaction icon color in solid mode (adapts to `MochiGlassContent.label` on glass) |
| `selectedContainer` | `primary.copy(alpha = 0.14f)` (light) / `0.24f` (dark) | Default circular highlight fill behind a selected reaction when `selectedTint` is `Color.Unspecified` |
| `selectedContent` | `MochiTheme.colorScheme.primary` | Default icon tint for a selected reaction when `selectedTint` is `Color.Unspecified` |
| `moreContainer` | `onSurface.copy(alpha = 0.07f)` (light) / `0.14f` (dark) | Circular fill of the optional trailing `+` button in solid mode |
| `moreContent` | `MochiTheme.colorScheme.onSurfaceVariant` | Plus glyph tint of the trailing `+` button in solid mode |
| `border` | `Color.Black.copy(alpha = 0.06f)` (light) / `Color.White.copy(alpha = 0.12f)` (dark) | `0.5.dp` hairline border color in solid mode |
| `shadow` | `MochiTheme.colorScheme.shadow` | Floating dual-layer capsule shadow base color in solid mode |

### `MochiWebPreviewCard`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `url` | `String` | Required | Target webpage URL; the header automatically extracts the display domain and security icon |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the card |
| `title` | `String?` | `null` | Optional preset page title; falls back to the `<title>` resolved by `WebView` |
| `html` | `String?` | `null` | Optional inline HTML string rendered with zero network latency via `loadDataWithBaseURL` |
| `baseUrl` | `String?` | `null` | Base URL paired with inline `html`; defaults to `url` |
| `width` | `Dp` | `MochiWebPreviewDefaults.Width` (`348.dp`) | Card width |
| `viewportHeight` | `Dp` | `MochiWebPreviewDefaults.ViewportHeight` (`400.dp`) | Live webpage viewport height |
| `colors` | `MochiWebPreviewColors` | `MochiWebPreviewDefaults.colors()` | Header, domain, divider hairline, loading progress bar, and viewport surface colors |
| `leadingIcon` | `(@Composable () -> Unit)?` | `null` | Optional leading header icon slot; defaults to a protocol-aware lock, warning, or globe glyph |

### `MochiWebPreviewDefaults` & `MochiWebPreviewColors`

`MochiWebPreviewDefaults` metrics and color factory:

| Name | Value | Description |
|---|---|---|
| `Width` | `348.dp` | Default preview card width |
| `ViewportHeight` | `400.dp` | Default live `WebView` viewport height |
| `CornerRadius` | `24.dp` | Default G2 continuous corner radius of the preview card |
| `HeaderHeight` | `42.dp` | Compact Safari-style top address header height |
| `ProgressHeight` | `2.dp` | Bottom-of-header loading progress bar thickness |
| `colors(...)` | `MochiWebPreviewColors` | Builds theme-aware web preview card colors |

`MochiWebPreviewColors` (`MochiWebPreviewDefaults.colors(...)`):

| Name | Default | Description |
|---|---|---|
| `container` | `surfaceContainerLowest` (light) / `surfaceContainerLow` (dark) | Opaque `WebView` viewport surface background color |
| `header` | `surfaceContainerLow` (light) / `surfaceContainer` (dark) | Compact top address header background color |
| `domain` | `MochiTheme.colorScheme.onSurface` | Primary host domain text color |
| `subtitle` | `MochiTheme.colorScheme.onSurfaceVariant` | Resolved page title text color in the header |
| `securityIcon` | `MochiTheme.colorScheme.onSurfaceVariant` | HTTPS lock and generic globe icon tint |
| `warningIcon` | `MochiTheme.colorScheme.error` | Cleartext HTTP warning icon tint |
| `divider` | `MochiTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)` | `0.5.dp` hairline separator at the bottom of the header |
| `progress` | `MochiTheme.colorScheme.primary` | Animated loading progress bar color |

## Submenus, Custom Panels, and Shared Engine

- **Nested submenus (`MochiItem.submenu`) and custom panels (`MochiItem.panel`)**: Selecting a row with `submenu` or `panel` keeps the menu open and expands an independent stacked child card above the parent using the droplet-platter morph while shrinking the parent by `6%` and dimming its body by `5%`. Tap the top header row, tap outside, or press Back to collapse one level.
- **Detached droplet seed and liquid glass**: In both in-place lift and rich preview morph modes, `detachSeed` (`<= 36.dp`) anchors on the edge of the preview platter facing the menu so the action list blooms organically from that edge and retracts cleanly on close. When `MochiTheme.materials.menuGlass` (`menu ?: bar`) is enabled, the menu panel and `MochiReactionBar` share the same window backdrop source for live liquid glass refraction.
- **`WebView` material isolation and lifecycle**: `MochiWebPreviewCard` wraps its subtree in `MochiMaterialsScope(MochiMaterials())` for Vulkan-safe backdrop isolation, intercepts touch dispatch on its viewport frame so taps pass straight through to `onPreviewClick`, and stops loading, clears to `about:blank`, and destroys the `WebView` instance on disposal.
