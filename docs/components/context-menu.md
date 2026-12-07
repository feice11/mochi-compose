# Context Menu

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

Pass `preview` and `onPreviewClick` to morph a compact link bubble or bookmark row into a Safari / Messages-style live webpage preview card connected to [`MochiBrowserSheet`](browser.md):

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

Attach `MochiReactionBar` to the `accessory` slot on chat bubbles. Items pop in from `0.35×` at `18ms` intervals using `MochiMotionTokens.Bounce` and automatically adopt liquid glass refraction when menu glass is enabled:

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
| `items` | `ImmutableList<MochiReactionItem>` | Required | Reaction items, each defining `id`, `contentDescription`, optional `selectedTint`, and `icon(selected)` |
| `onSelect` | `(Int) -> Unit` | Required | Invoked with the tapped item index after firing confirmation haptics |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the capsule (`46.dp` height, `38.dp` circular targets, `4.dp` spacing, `6.dp` horizontal padding) |
| `selectedIndex` | `Int` | `-1` | Currently selected item index; `-1` indicates no active selection |
| `onMoreClick` | `(() -> Unit)?` | `null` | Optional callback for a trailing circular `+` button; omitted when `null` |
| `colors` | `MochiReactionBarColors` | `MochiReactionBarDefaults.colors()` | Solid container fill, specular border, floating shadow, and default selection colors |

### `MochiWebPreviewCard`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `url` | `String` | Required | Target webpage URL; the header automatically extracts the display domain and security icon |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the card |
| `title` | `String?` | `null` | Optional preset page title; falls back to the `<title>` resolved by `WebView` |
| `html` | `String?` | `null` | Optional inline HTML string rendered with zero network latency via `loadDataWithBaseURL` |
| `baseUrl` | `String?` | `null` | Base URL paired with inline `html`; defaults to `url` |
| `width` | `Dp` | `324.dp` | Card width (`MochiWebPreviewDefaults.Width`) |
| `viewportHeight` | `Dp` | `320.dp` | Live webpage viewport height (`MochiWebPreviewDefaults.ViewportHeight`) |
| `colors` | `MochiWebPreviewColors` | `MochiWebPreviewDefaults.colors()` | Header, domain, divider hairline, loading progress bar, and viewport surface colors |
| `leadingIcon` | `(@Composable () -> Unit)?` | `null` | Optional leading header icon slot; defaults to a protocol-aware lock or globe glyph |

## Submenus, Custom Panels, and Shared Engine

- **Nested submenus (`MochiItem.submenu`) and custom panels (`MochiItem.panel`)**: Selecting a row with `submenu` or `panel` keeps the menu open and expands an independent stacked child card above the parent using the droplet-platter morph while shrinking the parent by `6%` and dimming its body by `5%`. Tap the top header row, tap outside, or press Back to collapse one level.
- **Detached droplet seed and liquid glass**: In both in-place lift and rich preview morph modes, `detachSeed` (`<= 36.dp`) anchors on the edge of the preview platter facing the menu so the action list blooms organically from that edge and retracts cleanly on close. When `MochiTheme.materials.menu` is enabled, the menu panel and `MochiReactionBar` share the same window backdrop source for live liquid glass refraction.
- **`WebView` material isolation and lifecycle**: `MochiWebPreviewCard` wraps its subtree in `MochiMaterialsScope(MochiMaterials())` for Vulkan-safe backdrop isolation, intercepts touch dispatch on its viewport frame so taps pass straight through to `onPreviewClick`, and stops loading, clears to `about:blank`, and destroys the `WebView` instance on disposal.
