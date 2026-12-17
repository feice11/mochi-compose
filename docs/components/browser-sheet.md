# MochiBrowserSheet

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/browser-sheet.md)

`ui.feice.mochi.basic.MochiBrowserSheet` opens external or in-app web pages inside a modal `MochiSheet` on Android without leaving the application; use `MochiBrowserView` to embed `android.webkit.WebView` in a custom container. Network URLs require the `INTERNET` permission.

**The desktop target does not support WebView.** `MochiBrowserSheet` and [`MochiWebPreviewCard`](context-menu.md) render nothing and make no network requests. `MochiBrowserState.isVisible` stays `false`, and `open(url)` and `dismiss()` have no effect. `ProvideMochiBrowserUriHandler` leaves the host's `LocalUriHandler` in place. Use that handler to open links on desktop.

The features and examples below apply to Android (`androidMain`). Common `commonMain` code declares no `expect` browser API: the desktop target provides only the 3-parameter no-op stub `MochiBrowserSheet(state, modifier, onDismiss)`, `rememberMochiBrowserState(detents, initialDetent)` (`sheetState`, `isVisible`, `open(url)`, `dismiss()`), and `ProvideMochiBrowserUriHandler`; `colors`, `behavior`, `onExternalUri`, `MochiBrowserDefaults`, `MochiBrowserView`, and `openHtml(html)` exist on Android only.

- **Card-stack backdrop and detents**: Opens at the full-height `MochiSheetDetent.Large` card detent by default and supports `Medium` + `Large` two-detent configurations. Attaching `Modifier.mochiSheetBackdrop(browser.sheetState)` to the underlying root page scales it down to `0.93×` with continuous corner interpolation as the browser expands.
- **In-sheet multi-page and SPA navigation**: Keeps HTTP and HTTPS navigation inside the sheet, tracks single-page application `history.pushState` / `replaceState` updates so the displayed host and `canGoBack` stay synchronized, and routes user-initiated `target="_blank"` links and `window.open()` calls inside the same sheet instead of leaving the host app.
- **Safe external deep links and anti-hijack protection**: Governs custom app schemes and `intent://` deep links through `MochiBrowserExternalPolicy` (`Ask`, `Allow`, `Block`) with user-gesture verification that blocks background script or redirect-chain hijacks.
- **Three-tier Back priority**: System Back and predictive back gestures resolve in this order: exit fullscreen video first, navigate back in webpage history (`goBack()`) second, and shrink-to-dismiss the sheet via predictive back once at the initial history entry.
- **Single-finger top-pull-to-dismiss**: Coordinates `WebView` scroll offsets with `MochiSheet` nested scrolling. At `Medium`, dragging upward expands the sheet to `Large` before scrolling the page; once `WebView` reaches the top (`scrollY == 0`), pulling downward with one finger drags the sheet itself to snap or dismiss by release velocity.
- **Vulkan-safe Liquid Glass chrome**: The top bar, bottom floating capsules, `"More"` menu, and confirmation dialogs render theme liquid glass and scroll-edge blur (`MochiTheme.materials`) by sampling a double-buffered software-rasterized backdrop (`isHardwareAccelerated == false`). The live `WebView` stays outside hardware `RenderNode` capture trees to avoid Vulkan readback crashes. Webpage content extends behind the transparent system navigation bar.

## Usage

### Opening URLs with Backdrop Scaling

Declare Internet permission in the app manifest:

```xml
<uses-permission android:name="android.permission.INTERNET" />
```

Attach `Modifier.mochiSheetBackdrop(browser.sheetState)` to the root screen container and call `MochiBrowserState.open`:

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import ui.feice.mochi.basic.MochiBrowserSheet
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiBrowserState

val browser = rememberMochiBrowserState()

Box(Modifier.mochiSheetBackdrop(browser.sheetState)) {
    MochiButton(onClick = { browser.open("https://developer.android.com") }) {
        Text("Open Documentation")
    }
}

MochiBrowserSheet(
    state = browser,
    onDismiss = { /* Called after the dismiss animation finishes and unmounts */ },
)
```

### Automatic `LocalUriHandler` Interception

Wrap a screen or navigation subtree in `ProvideMochiBrowserUriHandler` so `AnnotatedString` URL links (`LinkAnnotation.Url`) and components calling `LocalUriHandler.current.openUri(...)` open automatically inside `MochiBrowserSheet`:

```kotlin
import androidx.compose.ui.platform.LocalUriHandler
import ui.feice.mochi.basic.MochiBrowserSheet
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.ProvideMochiBrowserUriHandler
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiBrowserState

val browser = rememberMochiBrowserState()

ProvideMochiBrowserUriHandler(browser) {
    val uriHandler = LocalUriHandler.current
    MochiButton(onClick = { uriHandler.openUri("https://kotlinlang.org") }) {
        Text("Kotlin Website")
    }
}

MochiBrowserSheet(state = browser)
```

### Inline HTML, Detents, and Behavior

Configure `Medium` and `Large` detents, call `openHtml` to render offline terms or changelogs inline, and customize the dismiss button style and external deep-link policy through `MochiBrowserDefaults.behavior`:

```kotlin
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiBrowserDefaults
import ui.feice.mochi.basic.MochiBrowserDismissStyle
import ui.feice.mochi.basic.MochiBrowserExternalPolicy
import ui.feice.mochi.basic.MochiBrowserSheet
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiBrowserState

val browser = rememberMochiBrowserState(
    detents = persistentListOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
    initialDetent = MochiSheetDetent.Medium,
)

MochiButton(
    onClick = {
        browser.openHtml(
            html = "<!doctype html><html><body><h1>Terms of Service</h1><p>Offline inline HTML document.</p></body></html>",
            baseUrl = "https://example.com",
        )
    },
) {
    Text("Read Terms")
}

MochiBrowserSheet(
    state = browser,
    behavior = MochiBrowserDefaults.behavior(
        dismissStyle = MochiBrowserDismissStyle.Done,
        externalPolicy = MochiBrowserExternalPolicy.Ask,
    ),
)
```

## Parameters and Defaults

### `MochiBrowserSheet`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiBrowserState` | Required | Browser and sheet state controller created via `rememberMochiBrowserState`. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the sheet surface container inside the window overlay. |
| `onDismiss` | `() -> Unit` | `{}` | Invoked after the dismiss animation completes and the browser overlay unmounts. |
| `colors` | `MochiBrowserColors` | `MochiBrowserDefaults.colors()` | Colors for the sheet surface, top and bottom chrome, address pill, security indicator, and progress bar. |
| `behavior` | `MochiBrowserBehavior` | `MochiBrowserDefaults.behavior()` | Configuration for the dismiss control style, external deep-link policy, and web capabilities. |
| `onExternalUri` | `((Uri) -> Boolean)?` | `null` | Custom interceptor for external URIs; return `true` when handled by the host app, or `false` / `null` to apply `behavior.externalPolicy`. |

### `MochiBrowserView`

Use `MochiBrowserView` when embedding the browser surface directly inside a dedicated route or custom container rather than a modal bottom sheet:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiBrowserState` | Required | Browser state controller. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the root browser container. |
| `onClose` | `(() -> Unit)?` | `null` | Callback for the leading close or Done button; wired to `state.dismiss()` inside `MochiBrowserSheet`, or hidden when `null`. |
| `colors` | `MochiBrowserColors` | `MochiBrowserDefaults.colors()` | Colors for the browser surface and bar controls. |
| `behavior` | `MochiBrowserBehavior` | `MochiBrowserDefaults.behavior()` | Configuration for the dismiss control style, external deep-link policy, and web capabilities. |
| `onExternalUri` | `((Uri) -> Boolean)?` | `null` | Custom interceptor for non-HTTP(S) external URIs. |

### `ProvideMochiBrowserUriHandler`

| Parameter | Type | Default | Description |
|---|---|---|---|
| `state` | `MochiBrowserState` | Required | Target browser state controller receiving web link open requests. |
| `content` | `@Composable () -> Unit` | Required | Subtree whose `http://` and `https://` `LocalUriHandler.current.openUri(uri)` calls forward to `state.open(uri)`, delegating other schemes (`mailto:`, `tel:`) to the parent `UriHandler`. |

### `rememberMochiBrowserState` and `MochiBrowserState`

`rememberMochiBrowserState` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `initialUrl` | `String?` | `null` | Initial URL queued at state creation and loaded automatically when the browser mounts. |
| `detents` | `ImmutableList<MochiSheetDetent>` | `persistentListOf(MochiSheetDetent.Large)` | Allowed resting height detents for the sheet (falls back to `Large` if empty). |
| `initialDetent` | `MochiSheetDetent` | `detents.firstOrNull() ?: MochiSheetDetent.Large` | Initial target detent when presenting the sheet for the first time. |

`MochiBrowserState(sheetState: MochiSheetState, initialUrl: String? = null)` constructor parameters (when instantiating outside `rememberMochiBrowserState`):

| Parameter | Type | Default | Description |
|---|---|---|---|
| `sheetState` | `MochiSheetState` | Required | Underlying sheet state controller driving browser sheet presentation and detents. |
| `initialUrl` | `String?` | `null` | Optional initial URL queued immediately on construction when non-blank. |

`MochiBrowserState` observable properties:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `sheetState` | `MochiSheetState` | Owned instance | Underlying sheet state controller passed to `Modifier.mochiSheetBackdrop(browser.sheetState)`. |
| `isVisible` | `Boolean` | `false` | Whether the browser sheet is currently requested to be visible (equivalent to `sheetState.isVisible`). |
| `currentUrl` | `String` | `""` | Full URL of the active or in-flight page load. |
| `displayHost` | `String` | `""` | Compact host label shown in the top bar (`www.` stripped automatically; falls back to document title or page label for inline content). |
| `pageTitle` | `String` | `""` | Document `<title>` reported by the current webpage. |
| `progress` | `Float` | `0f` | Current page load progress in `0f..1f`. |
| `isLoading` | `Boolean` | `false` | Whether the main document is currently loading. |
| `canGoBack` | `Boolean` | `false` | Whether webpage history can navigate back (including multi-page loads and SPA `pushState` entries). |
| `canGoForward` | `Boolean` | `false` | Whether webpage history can navigate forward. |
| `security` | `MochiBrowserSecurity` | `MochiBrowserSecurity.Internal` | Connection security classification for the active page. |
| `desktopMode` | `Boolean` | `false` | Whether desktop User-Agent and wide viewport rendering are active. |
| `lastError` | `MochiBrowserError?` | `null` | Latest main-frame load failure (`code`, `description`, `failingUrl`), cleared to `null` upon reload or successful navigation. |

`MochiBrowserState` methods:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `open` | `fun open(url: String)` | — | Normalizes `url` (prepending `https://` to bare domains), initiates loading, and presents the browser sheet. |
| `openHtml` | `fun openHtml(html: String, baseUrl: String = "https://mochi.local/", title: String? = null)` | `baseUrl = "https://mochi.local/"`, `title = null` | Loads an inline HTML string and presents the browser sheet. |
| `dismiss` | `fun dismiss()` | — | Dismisses the browser sheet (calling `sheetState.hide()`). |
| `loadUrl` | `fun loadUrl(url: String)` | — | Normalizes and navigates to `url` in the active session without changing sheet visibility. |
| `loadHtml` | `fun loadHtml(html: String, baseUrl: String = "https://mochi.local/", title: String? = null)` | `baseUrl = "https://mochi.local/"`, `title = null` | Loads inline HTML into the active session without changing sheet visibility. |
| `goBack` | `fun goBack(): Boolean` | — | Steps back one entry in webpage history, returning `true` if navigated or `false` if no history entry exists. |
| `goForward` | `fun goForward(): Boolean` | — | Steps forward one entry in webpage history, returning `true` if navigated or `false` if no forward entry exists. |
| `reload` | `fun reload()` | — | Reloads the active page. |
| `stopLoading` | `fun stopLoading()` | — | Stops an in-progress page load. |
| `toggleDesktopMode` | `fun toggleDesktopMode()` | — | Toggles between mobile and desktop User-Agent / viewport modes and reloads the page. |

`MochiBrowserError` properties:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `code` | `Int` | Required | Platform `WebViewClient` error code for the failed main-frame request. |
| `description` | `String` | Required | User-facing error description rendered in the error state. |
| `failingUrl` | `String` | Required | Target URL of the failed main-frame navigation. |

### `MochiBrowserDefaults`, Style, and Security Enums

`MochiBrowserDefaults` geometry constants:

| Name | Value | Description |
|---|---|---|
| `HeaderHeight` | `56.dp` | Minimum height of the browser top header bar. |
| `ProgressHeight` | `2.5.dp` | Height of the loading progress bar along the bottom edge of the top bar. |

`MochiBrowserDefaults.behavior(...)` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `dismissStyle` | `MochiBrowserDismissStyle` | `MochiBrowserDismissStyle.Close` | Selects a circular close icon (`Close`) or capsule text button (`Done`) for the leading header control. |
| `externalPolicy` | `MochiBrowserExternalPolicy` | `MochiBrowserExternalPolicy.Ask` | Policy governing non-HTTP(S) app schemes and `intent://` deep links. |
| `showBottomBar` | `Boolean` | `true` | Shows the bottom floating toolbar with back, forward, reload, share, and open-in-browser actions. |
| `collapseBarsOnScroll` | `Boolean` | `true` | Collapses the bottom bar automatically while scrolling down and re-expands on upward scroll or at page bottom. |
| `grabber` | `Boolean` | `true` | Draws the centered drag indicator below the top edge of the sheet. |
| `hideNavigationBar` | `Boolean` | `true` | Hides the system navigation bar while floating at `Medium` when `Medium` is in `detents`. |
| `javaScriptEnabled` | `Boolean` | `true` | Enables JavaScript execution in `WebView`. |
| `domStorageEnabled` | `Boolean` | `true` | Enables Web Storage (`localStorage` and `sessionStorage`). |
| `supportZoom` | `Boolean` | `true` | Enables pinch-to-zoom gestures on webpage content. |

`MochiBrowserDefaults.colors(...)` parameters:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `container` | `Color` | Light `surfaceContainerLowest` / Dark `surfaceContainerLow` | Opaque background fill for the sheet and webpage canvas. |
| `topBar` | `Color` | `container` | Top header bar background color. |
| `title` | `Color` | `MochiTheme.colorScheme.onSurface` | Host and title text color in the top bar. |
| `securityIcon` | `Color` | `MochiTheme.colorScheme.onSurfaceVariant` | Lock and internal-page icon tint. |
| `warningIcon` | `Color` | `MochiTheme.colorScheme.error` | Warning icon tint for cleartext or untrusted connections. |
| `progress` | `Color` | `MochiTheme.colorScheme.primary` | Top-bar loading progress indicator (`2.5.dp` height) color. |
| `divider` | `Color` | `MochiTheme.colorScheme.outlineVariant` | Hairline divider color along the bottom of the top bar. |
| `bottomEdge` | `Color` | `Color.Transparent` | Scroll-edge fade tint behind the bottom bar; `Color.Transparent` disables the fade mask. |

`MochiBrowserDismissStyle` values:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `Close` | `MochiBrowserDismissStyle` | Default | Renders a `44.dp` circular close icon button (`×`) in the leading header slot. |
| `Done` | `MochiBrowserDismissStyle` | — | Renders a `"Done"` capsule text button in the leading header slot, matching `SFSafariViewController`. |

`MochiBrowserExternalPolicy` values:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `Ask` | `MochiBrowserExternalPolicy` | Default | Prompts with a `MochiDialog` before launching an external app, only when initiated by a user gesture. |
| `Allow` | `MochiBrowserExternalPolicy` | — | Launches resolved external app `Intent`s directly when initiated by a user gesture. |
| `Block` | `MochiBrowserExternalPolicy` | — | Blocks external app launches for all non-HTTP(S) schemes and `intent://` deep links; when an `intent://` URI carries an HTTP(S) `S.browser_fallback_url`, loads that fallback URL inside the sheet. |

`MochiBrowserSecurity` values:

| Parameter | Type | Default | Description |
|---|---|---|---|
| `Https` | `MochiBrowserSecurity` | — | Encrypted HTTPS connection with a trusted certificate; displays a lock indicator in the address bar. |
| `Cleartext` | `MochiBrowserSecurity` | — | Unencrypted HTTP connection; marks the connection as not secure in the address bar. |
| `Untrusted` | `MochiBrowserSecurity` | — | TLS certificate validation failed (main-frame certificate errors are blocked rather than silently bypassed). |
| `Internal` | `MochiBrowserSecurity` | Initial | Inline HTML (`openHtml` / `loadHtml`), `about:blank`, `data:`, or other non-network content. |

## Interaction, Security, and Liquid Glass

### Three-Tier Back Priority and Nested Pull-to-Dismiss

- **Fullscreen video first**: When an HTML5 `<video>` element enters fullscreen mode, `MochiBrowserSheet` mounts the custom video view above the browser layout. Pressing Back exits fullscreen video first and restores webpage scroll position without popping webpage history or closing the sheet.
- **Webpage history to predictive back**: When no fullscreen media is active and `state.canGoBack == true`, Back invokes `goBack()` on the `WebView`. Once at the root history entry (`canGoBack == false`), Back hands off to `MochiSheet` predictive back: the sheet shrinks toward `90%` scale during the swipe, dismisses on commit, and springs back on cancel.
- **Nested scroll handoff**: Pulling downward with one finger after `WebView` reaches `scrollY == 0` transfers vertical drag deltas directly to `MochiSheet`. Multi-touch pinch-zoom gestures and active horizontal carousels inside the webpage lock out vertical sheet dragging so zooming maps or swiping galleries does not dismiss the sheet.

### External Deep-Link Protection and Popup Routing

- **Anti-redirect hijack**: Background scripts and automatic 302 redirect chains attempting to launch `intent://` URIs or third-party app schemes without an active user gesture are dropped, so no app switch or confirmation dialog appears, even under `Ask` or `Allow`. Whenever an `intent://` URI is blocked by `MochiBrowserExternalPolicy.Block`, lacks a user gesture, or cannot be resolved to an installed app, and carries an HTTP(S) `S.browser_fallback_url`, the browser loads that fallback URL inside the sheet.
- **In-sheet popup routing**: User-initiated `target="_blank"` anchors and `window.open()` requests load their HTTP(S) destination inside the current sheet and push onto the same back stack so Back returns to the referring page.

### Vulkan-Safe Liquid Glass Chrome

- Recording a hardware-accelerated `WebView` directly into an offscreen `RenderNode` (`mochiBackdropSource`) captures Chromium's `VkFunctorDrawable` and crashes the render thread on several Vulkan drivers. `MochiBrowserSheet` and `MochiBrowserView` render the live `WebView` exclusively onto the window canvas (extending edge-to-edge behind the transparent system navigation bar beneath the floating bottom capsules) and rasterize throttled `0.25×` overscan snapshots onto a double-buffered software `Bitmap` (`isHardwareAccelerated == false`, never touching `VkFunctorDrawable`), translating the cached `ImageBitmap` on the GPU while scrolling with `0ms` per-frame CPU capture cost. This lets the top bar's scroll-edge blur and buttons, bottom floating glass capsules, `"More"` dropdown menu, and external-link `MochiDialog` refract live webpage colors without requiring callers to wrap screens in `MochiMaterialsScope(MochiMaterials())` or disable liquid glass globally.
