# Building apps with Mochi: integration guide

This guide defines the architecture, composition patterns, and UI conventions for Android applications built with Mochi. Apply only the components and patterns that match your product's actual workflows—never add extra widgets just to cover a component table. Product clarity and visual hierarchy come first. Read this guide alongside [Design principles](design-principles.md) before building screens; if you are modifying the library itself, see [Adding a component](adding-components.md). When creating an app or redesigning UI without a design, start with a wireframe in [draft mode](draft-mode.md) and write code after it is confirmed.

## 1. Composition, button selection, and core baseline

### Composition and whitespace

- **One visual focal point per screen**: Anchor each screen around a single primary element (such as media artwork with a central play button, a large focal readout, a live interactive stage, or the active task). Let secondary details step back into `subhead` / `footnote` type and `onSurfaceVariant` color instead of covering the viewport in equal-weight cards and buttons.
- **Clear size hierarchy**: Express primary-versus-secondary roles through typographic scale (`displaySmall` / `headlineMedium` → `titleMedium` → `body` → `footnote`) and control sizing (`64dp / 72dp` `MochiHeroIconButton` or `56dp` `MochiFloatingActionButton` → `48dp` standard button → `36dp` `IconSizeSmall` compact auxiliary control) rather than flattening every control to the same height.
- **Separate sections with open spacing, encouraging unboxed layouts**: Divide sections first with generous page spacing (`MochiDefaults.SectionSpacing` `28.dp` or `MochiDefaults.StageSpacing` `36.dp`) directly on the `MochiDefaults.groupedBackground()` canvas, aligned to the `MochiDefaults.PageHorizontalPadding` (`16.dp`) horizontal rail. Hero headers, primary metrics, primary action stages, empty states, media/playback controls, remotes, and timers/dialers breathe better when arranged directly on the page background with `Column`, `Row`, and `Box`; use `MochiListSection` / `MochiListCard` when clustering settings options, key-value attributes, or homogeneous item lists.
- **At most one card layer in page bodies**: Inside a card, create structure with whitespace, `0.5dp` hairlines (`mochiListDivider`), and type hierarchy—do not nest child cards, rounded inner boxes, or clusters of pill plates inside an outer card.
- **Prefer lower information density**: Keep list rows to a clean single-line `title` (putting brief states or counts in trailing `value`) and pass `subtitle` only when the title alone cannot convey essential constraints or live context. `MochiListRow` defaults `leadingStyle` to monochrome `MochiListLeadingStyle.Symbol` (reserve `MochiListIconTile` + `MochiListLeadingStyle.Tile` for top-level system directories).

### Choosing buttons

- **Use a large circular icon-only button for a single primary action**: When a screen revolves around one high-frequency primary action (play/pause, start recording, shutter, cast/connect toggle), prefer `MochiHeroIconButton` (`64.dp` `IconSizeLarge` and `Filled` by default, or `72.dp` `IconSizeHero` on full-screen stages, holding an `IconGlyphLarge` / `IconGlyphHero` `MochiLucideIcon` with `contentDescription`) as the visual anchor; for primary actions floating at the bottom-end over scrolling content, use `MochiFloatingActionButton` (`56.dp` default inside `MochiToolbarScaffold`), flanked by `48.dp` / `36.dp` icon-only secondary actions when needed.
- **Use icon-only buttons for universal glyphs**: Actions with clear universal icons—play, pause, previous/next, close, add, send, share, refresh, favorite, delete—use icon-only buttons (`MochiIconButton` in body content, `MochiBarIconButton` in top bars) without pairing an icon and text.
- **Keep text buttons text-only**: When an action needs words to state its specific outcome (`"Save Track"`, `"Export Logs"`, `"Retry"`), use a text-only `MochiButton` without adding a leading icon by default.
- **Primary buttons need not span full width**: Standalone text buttons in body stages and empty states wrap their natural content width (centered or start-aligned); reserve `Modifier.fillMaxWidth()` for bottom form submissions or buttons aligned beneath full-width text fields.
- **Group buttons only when semantically paired**: Use `MochiButtonGroup` for paired controls operating on the same target (decrement/increment, undo/redo, text formatting) so metaball fusion expresses their relationship, assigning semantic `MochiButtonDefaults.behavior(fuseGroup = ...)` keys where needed. Leave standalone buttons ungrouped, and let asymmetric primary and secondary actions keep their natural sizes rather than forcing equal-weight `Tonal` + `Filled` twin capsules. In top bars, combine two or more adjacent icon actions on the same side in `MochiBarGroup` (`MochiBarGroupDropdownItem` for menu items), and use standalone `MochiBarIconButton` or `MochiBarIconDropdown` for a single action.

### Core engineering baseline

| Scenario | Recommended setup and core APIs | Common pitfalls |
|---|---|---|
| App root and system bars | Call `mochiEnableEdgeToEdge()` in `Activity.onCreate` before `super.onCreate`; mount `MochiTheme` once at the root (centralizing colors, `LocalMochiControlPalette`, `LocalMochiLiquidThumbs`, `MochiMaterials`, `hapticSpec`, and `soundSpec`; the outermost `MochiTheme` owns status/navigation bar icon contrast and requests a wide-color-gamut window on Android 8.0+ wide-gamut displays), `ProvideMochiOverscroll`, and `rememberMochiNavigator` + `MochiNavHost` | Setting `isAppearanceLightStatusBars` per screen; placing the navigation host outside `MochiTheme`; adding duplicate safe-area insets outside scaffolds |
| Choosing title scaffolds | Screens organized by outside-card section headings (such as `"Appearance"` or `"General"`) use `MochiCompactTitleScaffold` / `MochiLazyCompactTitleScaffold` (or `MochiTitleBar` over an existing scroller), keeping section headings while omitting a separate body large title; catalog homes or focal stages without outside-card section headings may use `MochiLargeTitleScaffold` / `MochiLazyLargeTitleScaffold` (initially expanded, collapsing on upward scroll; titles inside cards do not affect this choice) | Inserting blank top spacers on compact-bar pages; judging by body copy or card presence; wrapping another vertical scroll container around a title scaffold |
| Root multi-tab bar | Host root tabs in `MochiTabScaffold`: preserves per-tab state and scroll position, scrolls to top on reselect, provides `LocalMochiBottomBarInset` for bottom clearance, and hides when a child route is pushed; switch tabs in code via `rememberMochiTabScaffoldState().select(index)`. Use standalone `MochiTabBar` + `mochiHideWhenCovered()` only for custom shells | Swapping pages with `when (tab)` and losing scroll positions; hardcoding `Spacer(112.dp)` at the bottom of lists |
| Long pages (exceeding one viewport) | Use `MochiLazyLargeTitleScaffold` / `MochiLazyCompactTitleScaffold`, or `LazyColumn` + `MochiTitleBar`; emit one section or unboxed block per item, and use `mochiListSection(key, header, footer)` for sections with many rows (each row recycles independently inside one continuous rounded card); store editable item state with `rememberSaveable`; attach `mochiContainedScroll` to nested scroll areas and `MochiScrollDefaults.flingBehavior()` to custom scrollers | Using `Column` + `verticalScroll` on long screens and dropping main-thread frames; wrapping each row in its own `MochiListCard`; emitting `MochiListSectionHeader` as a standalone item so the gap becomes `38dp` |
| Push vs. source-card transitions | Call `nav.push(route)` for lateral drill-downs and assign stable semantic `navId` values on both pages' bar controls; to expand a card into a full page, attach `mochiNavSource(key, cornerRadius, color)` (matching `color` to `MochiDefaults.groupedContainer()`) on the whole card with `nav.push(route, from = key)`, pairing interactive cards with `mochiPressDeform()` + `mochiPressGlow()` + `clickable(..., indication = null)`; use `MochiBackButton` for back navigation | Passing `from` on every route; passing a saturated cover color that flashes full-screen; using bare `clickable` with gray Material ripples; calling deprecated `mochiSharedElement` |
| Multi-page bottom sheets | Pass a dedicated `MochiNavigator` to both `MochiSheet` and its inner `MochiNavHost` (popping child routes before dismissing the sheet); omit `corners` on the inner `MochiNavHost` so it inherits sheet transition rounding (rounded top corners, square bottom corners at full height), paired with `MochiSheetHeader` | Passing `MochiScreenCorners.None` and losing push corner rounding; adding outer bottom safe-area padding around the internal `MochiNavHost` and cropping transition layers |
| Content transitions and single animation owner | Use `MochiBlurText` for text changes, `MochiMorphIcon` or `MochiBlurCrossfade` for icon swaps, `MochiBlurVisibility` for show/hide, and `MochiCounterText` for discrete counters; `MochiListCard` and `MochiListSection` include `mochiAnimateHeight` by default—pass `animateHeight = false` when an inner child (such as `MochiBlurVisibility`) already animates height | Wrapping live drag readouts in counter chase animations; stacking two height springs so outer card bounds lag |
| Accessibility, haptics, and fallbacks | Use `MochiTheme.textStyles`, keep touch targets at least `44dp`, supply `contentDescription` on icon-only controls, and pass real `enabled = false` states; rely on built-in sensory feedback (or `MochiTheme.feedback` / `MochiTheme.haptic` for custom gestures, declaring `VIBRATE` permission in `AndroidManifest.xml`); preserve reduced-motion checks and API-level visual fallbacks | Dimming colors while leaving clicks active; hiding a feature when glass steps down to solid on older Android versions |

### Theme integration: once at the root, no theme branches in pages

On Android 8.0 (API 26) and higher with a wide-color display, the outermost `MochiTheme` requests a wide-color-gamut window (`COLOR_MODE_WIDE_COLOR_GAMUT`) so Display P3 content retains its intended colors while existing sRGB colors keep their appearance. To request wide color gamut before the first frame, set `android:colorMode="wideColorGamut"` on the `<activity>` in `AndroidManifest.xml`. Global haptic and synthesized UI sound configuration are likewise set once on the root `MochiTheme(hapticSpec = ..., soundSpec = ...)` and dispatched in sync through `MochiTheme.feedback` (`MochiFeedback`; see [Haptics](haptics.md)); declaring `android.permission.VIBRATE` in `AndroidManifest.xml` unlocks background linear-actuator hardware backends.

Mochi components read colors, typography, shapes, control palettes, materials, haptic specs, and sound specs from `MochiTheme`. Wire the theme once at the application root so every screen adapts automatically without `if (nothing)`, `if (ios)`, or `if (glass)` branches inside screen code:

```kotlin
@Composable
fun AppTheme(
    controller: ThemeController,
    style: AppStyle,
    dark: Boolean,
    glass: Boolean,
    barStyle: MochiTopBarStyle,
    highContrast: Boolean = false,
    hapticSpec: MochiHapticSpec = if (style == AppStyle.Nothing) nothingHapticSpec() else MochiHapticSpec.Default,
    soundSpec: MochiSoundSpec = MochiSoundSpec.Default,
    content: @Composable () -> Unit,
) {
    // 1. Colors and typography: one configuration per appearance; switch values at this single call site without swapping UI trees
    val colors = when (style) {
        AppStyle.Mochi -> controller.colorScheme(dark)
        AppStyle.Ios -> iosColorScheme(dark, highContrast)
        AppStyle.Nothing -> nothingColorScheme(dark)
    }
    // 2. Control palette: switch thumbs, list chevrons, and appearance accents (such as Nothing's red selected tab) live here
    val palette = when (style) {
        AppStyle.Mochi -> null
        AppStyle.Ios -> iosControlPalette(dark, highContrast)
        AppStyle.Nothing -> nothingControlPalette(dark)
    }
    // 3. Materials: liquid glass and top-bar scroll-edge style are independent of the color scheme and work in any appearance
    val edge = MochiScrollEdge.of(barStyle)
    val materials = if (glass) {
        mochiGlassMaterials(MochiGlass(), scrollEdge = edge)
    } else {
        MochiMaterials(scrollEdge = edge)
    }
    CompositionLocalProvider(
        LocalMochiControlPalette provides palette,
        LocalMochiLiquidThumbs provides (style == AppStyle.Ios && !highContrast),
    ) {
        MochiTheme(
            colors = animateMochiColorScheme(colors),
            textStyles = defaultTextStyles(),
            materials = materials,
            hapticSpec = hapticSpec,
            soundSpec = soundSpec,
            content = content,
        )
    }
}
```

- When your app uses one appearance, call `MochiTheme(controller = ...)`, `MochiNothingTheme(materials = ...)`, or `MochiIosTheme(glass = ..., blur = ...)` directly (`mochi-ios` also exposes `iosMaterials(glass, blur)` for passing into any theme's `materials` parameter). Keep appearance-specific control accents inside `MochiControlPalette` rather than passing per-appearance `colors` to individual `MochiTabBar`, `MochiSwitch`, or list components.
- `MochiMaterials` styles floating bars, dropdown menus, bottom sheets, alerts, and controls inside bars (`MochiGlass` optical parameters scale automatically with control size without per-instance tuning: `MochiGlassStyle.Regular` for bars, sheets, and bar controls; `mochiGlassMaterials` defaults menus and alerts to `MochiGlassStyle.Thick`, with `Frosted` and `tint` also available; wrap custom merging or blooming glass pieces in `MochiGlassGroup`). Body cards stay solid; body buttons opt into glass via `MochiButtonStyle.ProminentGlass` / `Glass` (falling back to `Filled` / `Tonal` when `controlGlass` is `null`) and remain solid under `Filled` / `Tonal` / `Outlined` / `Text`. To disable glass for a local subtree, wrap it in `MochiMaterialsScope(MochiMaterials()) { ... }`.
- Real-time liquid glass increases GPU and battery usage. Expose it as an opt-in setting, explain the power cost beforehand via a `MochiDialog` with a warning icon, and apply disabling immediately. Animate full appearance, light/dark, or material switches in place with [Theme reveal](effects.md#theme-reveal) (`MochiThemeRevealHost`, passing `animate = !revealState.isRevealing` to `animateMochiColorScheme`).

### Theme and geometry

Read colors, typography, and shapes from `MochiTheme.colorScheme`, `MochiTheme.textStyles`, `MochiTheme.shapes`, and `MochiDefaults`. Use G2 continuous-curvature corners (`MochiRoundedRectangle`) and capsules (`MochiCapsule`); true circles may use `CircleShape`. Keep nested corner radii concentric with `MochiConcentric` (or `MochiConcentricContainer`). Do not copy the demo app's two-column component catalog grid as a template for a business app's home screen.

- Select styles from `MochiTheme.textStyles` (`largeTitle`, `displaySmall`, `headlineMedium`, `headlineSmall`, `titleLarge`, `navTitle`, `body`, `subhead`, `footnote`, `labelSmall`, and related tokens) paired with `.emphasized()` or `.prominent()`, avoiding scattered `.copy(fontSize = ..., lineHeight = ...)` overrides that break scale hierarchy and vertical centering (add `fontFeatureSettings = "tnum"` when tabular numerals are needed).
- Align body blocks, hairlines, and full-bleed horizontal `LazyRow` `contentPadding` to the `16.dp` page rail (`MochiListDefaults.RowPadding`, matching `MochiButtonDefaults.BarHorizontalPadding`), avoiding mixed horizontal gutters on the same screen.

### Scenario → component map (baseline vs. specialized)

When an interactive control has a standard Mochi implementation (such as switch rows, filter chips, password fields, or dropdown menus), use the library component below so press deformation, drag-out cancellation, and accessibility semantics come built in; for overall screen composition, hero headers, large readouts, and primary action stages, arrange `Column`, `Row`, and `Box` freely on the page canvas with generous whitespace.

#### Tier 1: Everyday foundational components (baseline)

| Need | Standard component and usage | Common pitfalls |
|---|---|---|
| UI icons | Depend on `io.github.feice11:mochi-icons` and call `MochiLucideIcon("name")` (full Lucide set in `Outline`, `Filled`, and `Sharp` styles) | Importing Material Icons, drawing ad-hoc `Path` vectors, or using emoji and text characters (`✓` `✕` `›`) as icons |
| Settings and key-value list groups | `MochiListSection(header, footer)` or lazy `mochiListSection(key, header, footer)` with `MochiListRow`; use `MochiListSectionFooter` for standalone captions | Boxing non-list stages into `MochiListCard`; placing bare `Row`s inside a generic card to mimic settings items |
| Inline disclosure, selection, and status badges | `MochiListDisclosure` for inline expansion; `MochiListPickerRow` for single-choice menus; trailing `MochiSwitch` for binary toggles; unread dots in `titleTrailing` and read-only named states via `MochiListStatusChip` in `status` | Toggling state inline on a row showing a navigation chevron; treating a read-only status chip as an action button |
| Horizontal choices and filter chips | `MochiSegmentedControl` for 2–5 short inline options; `MochiChipGroup` + `MochiChip` for filters or multi-select (`showCheck = true`); `MochiRemovableChip` for active removable filters | Shrinking `MochiButton` height to mimic chips; appending `"×"` to a regular button label |
| Menus, toasts, and confirmations | `MochiDropdown` / `MochiIconDropdown` (and `44dp` circular `MochiBarIconDropdown` for a single `"⋯"` bar menu); hoist `rememberMochiToastState()` + `MochiToastHost` above routes; confirm irreversible actions with `MochiDialog` or `MochiConfirmationDialog` | Putting a single item in `MochiBarGroup` (rendering an oval); recreating toast hosts per screen; executing destructive deletes on a single tap |
| Text and secret inputs | `MochiTextField` (`secure = true` for passwords and API keys with built-in visibility toggle) and `MochiSearchBar` | Placing a separate show/hide button next to a password field |
| Empty states and loading placeholders | `MochiEmptyState` (can sit directly on the page background); defer heavy work until `rememberMochiNavSettled()` with `MochiSkeleton` placeholders | Substituting a plain text row inside a card for an empty screen |
| Multiple parameter sliders in one group | `MochiListSliderRow(value, onValueChange, title = ..., valueText = ..., supportingText = ...)` | Stacking text + slider + caption manually in a `Column` and breaking dividers and insets |
| Horizontal scroll fades and app-icon clips | Attach `Modifier.mochiScrollFadeMask(state, extent = 16.dp, vertical = false)` outside full-bleed `LazyRow` / `horizontalScroll` with `16.dp` horizontal `contentPadding`; clip app icons with `clip(MochiRoundedRectangle(size * 0.2237f))` (scaling Adaptive Icon foregrounds ~`1.4x` to crop safe-zone margins) | Hard-clipping horizontal strips without fade masks; stacking `mochiBorder` on the same `clip(MochiRoundedRectangle)` node |

#### Tier 2: Specialized domain components (opt-in only when your product needs them)

The components below target specific domain workflows. Skip them whenever your app has no matching workflow—never add features just to showcase extra widgets:

| Specialized workflow | Opt-in component | Integration notes |
|---|---|---|
| In-app web links or `WebView` screens | Prefer `MochiBrowserSheet` + `ProvideMochiBrowserUriHandler` (isolates `WebView` outside backdrop capture trees automatically; declare `INTERNET` permission); on custom `WebView` screens, keep `WebView` outside `mochiBackdropSource` and set `MochiNavHost(windowGlass = false)` | Never place a raw `WebView` inside a glass backdrop source, which crashes Vulkan render threads on affected devices |
| Numeric PIN passcode and phone dialer | `MochiPasscodePad` (with `rememberMochiPasscodeState` and `reject()`) for PIN entry; `MochiKeypad` for dialers | Place directly on the page or sheet canvas without wrapping in a card |
| Message composer dock and system share sheet | `MochiComposerBar` + `MochiComposerReplyBanner` for multiline chat/comment docks; `MochiShareSheet` for rich share/activity workflows | Standard forms use `MochiTextField` rather than a composer dock |
| Long-press context preview and callout edit bar | `MochiContextMenu` (with optional `MochiReactionBar` and `MochiWebPreviewCard`); `ProvideMochiTextToolbar` / `Modifier.mochiEditMenu` for text selection and horizontal bubble actions | Prefer lightweight `MochiDropdown` for simple action menus |
| Data charts and wavy progress | `MochiBarChart`, `MochiLineChart`, `MochiSectorChart` (`ui.feice.mochi.chart`); `MochiWavyProgressBar` / `MochiWavyProgressRing` for expressive active media/sync progress | Use standard `MochiProgressBar` / `MochiProgressRing` / `MochiActivityIndicator` for routine loading |
| Collapsible notification stacks, depth card decks, top banners, and capsule HUDs | `MochiCardStack` and `MochiDepthStack` ([Card stack](../components/card-stack.md)) for grouped feeds and 3D swipeable card decks; `MochiNotificationHost` and `MochiCapsuleHudHost` ([Toast and HUD](../components/toast.md)) for cross-route frosted top banners and Dynamic Island–style top capsule HUDs | Use `MochiToastHost` for ordinary transient feedback |
| Alphabet scrubber and miniature appearance frames | `MochiIndexBar` (`Alignment.CenterEnd`, reserving `MochiIndexBarDefaults.Width` on list content) for A–Z directories; `MochiSelectFrame` + `MochiMiniature` + `MochiSelectionCheck` for live theme previews | Regular lists do not need an alphabet scrubber |
| Stretchy hero headers, scrubbable scrollbars, velocity blur, and symbol effects | `MochiStretchyHeader`, `mochiScrollIndicator`, `mochiScrollTransition`, and `mochiVelocityBlur` ([Scroll effects](../components/scroll-effects.md)); `Modifier.mochiSymbolEffect` ([Symbol effects](../components/symbol-effects.md)) for discrete state feedback | Do not run ambient breathing or rotation loops on idle decorative icons |
| Spotlight inspection, media lightbox, and focus lens | `MochiSpotlightStage`, `MochiLightbox`, and `MochiFocusLens` ([Spotlight, Lightbox, and Focus Lens](../components/spotlight.md)) | Reserve for hero object inspection, pinch-zoom photo viewing, or localized focus magnification over frosted backdrops |
| Frosted backdrop sheets and full-screen search overlay | `MochiBlurSheet` ([Bottom sheet](../components/sheet.md)); `MochiSearchOverlay` ([Navigation bar](../components/navbar.md)) | Use standard `MochiSheet` and `MochiSearchBar` unless the workflow specifically requires a frosted backdrop sheet or full-screen search overlay |
| Expressive polygon shapes, morphing badges, and rich content transitions | `MochiExpressiveShapes`, `MochiMorphBox`, and `MochiMorphIndicator` ([Expressive Shapes](../components/shapes.md)); `MochiMotionTicker`, `MochiBlurRevealText`, `MochiProgressiveImage`, `MochiBlurPortal`, and `Modifier.mochiAxisBlur` ([Content transitions](content-transitions.md)) | Use for expressive polygon badges/loaders, split-digit tickers, progressive image reveals, and directional blur portals; keep everyday text and counter updates on `MochiBlurText` and `MochiCounterText` |

## 2. Shared toolbars on push pages

Shared-toolbar morphing is the standard navigation behavior for push transitions in Mochi. The default `navId = null` parameter serves non-navigation contexts; in multi-page push flows, assign a stable `navId` to every participating toolbar control.

Shared-toolbar morphing operates between routes hosted inside the same `MochiNavHost`. External navigation containers (such as AndroidX Navigation `NavHost`) do not share a `MochiNavigator` slide chain, so Mochi toolbar controls do not morph across routes managed by an outer framework; keep related push flows inside one `MochiNavHost` and state clear capability boundaries when integrating with an external primary router.

| Mechanism | Registration and pairing rules |
|---|---|
| `MochiBackButton` | Registers automatically under the reserved `"mochi.back"` identifier in `navigationIcon`; do not use `"mochi.back"` on other controls |
| Toolbar controls and `MochiBarGroup` | Pass `navId` to participating `MochiBarButton`, `MochiBarIconButton`, `MochiBarIconDropdown`, and `MochiBarGroup` controls, as well as each participating `MochiBarGroupItem` or `MochiBarGroupDropdownItem` |
| Semantic `navId` | Reuse the same `navId` for the same semantic role across routes, and keep `navId` values unique on a single page; avoid random strings, localized labels, or route prefixes (`"list.primary"` vs. `"detail.primary"`). A `MochiBarGroup`'s shape `navId` may match its primary item's content `navId` (separate namespaces) |
| Icon `contentKey` | Pass a value-stable `contentKey` (such as an enum constant or icon name string) to icon toolbar controls. Paired controls with equal `contentKey` values ride across unchanged; differing or `null` keys blur-crossfade |
| `MochiBarButton` | Uses its `text` string internally as `contentKey` and blurs automatically when the label changes (such as `"Edit"` to `"Done"`) |
| Shape vs. content pairing | Container shapes pair by toolbar side and positional order; inner contents pair by `navId` |

See [MochiAppStarter.kt](../../example/src/main/java/ui/feice/mochi/starter/MochiAppStarter.kt) for a complete working example: the list screen's `MochiBarGroup` and the detail screen's completion control (`MochiBarButton` or `MochiBarIconButton`) share `"starter.primary"`, while the second group item uses `"starter.secondary"`.

### Scope boundaries and exceptions

- Source-card transitions (`push(route, from = sourceKey)`) expand the card container together with the destination page's top bar without pinning the top bar in place; still register `navId` on that page's toolbar controls if subsequent lateral pushes originate from it.
- Single-screen apps and standalone bars that never participate in push transitions do not need artificial routes or `navId` values.
- Dropdown menus, toasts, and dialogs render in independent overlays outside the underlying screen's shared toolbar; a multi-page `MochiSheet`'s toolbar registers against the sheet's own inner `MochiNavHost`.
- Shared-toolbar registration (`navId`) and container-morph source registration (`mochiNavSource`) solve different transitions and do not replace each other. `mochiSharedElement` is deprecated and has no effect; use `mochiNavSource` instead (and `mochiNavSharedElement` when flying matching artwork during a source morph).

## 3. Copy the complete starter

Copy [MochiAppStarter.kt](../../example/src/main/java/ui/feice/mochi/starter/MochiAppStarter.kt) into your application source tree. Keep the `ui.feice.mochi.starter` package or rename both the package declaration and the `<activity>` entry in `AndroidManifest.xml` together. The starter depends only on public Mochi APIs, AndroidX, and Kotlin coroutines, with zero references to `demo.common` helpers.

In one self-contained file, the starter demonstrates **an unboxed primary action stage**, **a restrained grouped list**, and **a card-free detail screen**, complete with root theming, system-bar synchronization, a three-route stack (`home`, `list`, `detail`), `MochiLucideIcon` glyphs, and content transitions:

| Scenario | Starter implementation |
|---|---|
| Home: unboxed focal stage + source card | Upper stage sits directly on `groupedBackground`: a large focal counter readout paired with a `64.dp` circular icon-only `MochiHeroIconButton` (play/pause toggle); separated by open spacing from a single-row `mochiNavSource` entry card that expands via `nav.push("list", from = "starter.list-card")` |
| List → detail push | Lateral `nav.push("detail")` without a source; `MochiBackButton(history = ::starterTitle)` and primary actions are registered on both screens, and the list uses clean single-line plain-text `MochiListRow` items |
| Toolbar group → single button | A switch on the list screen selects whether the detail screen renders `MochiBarButton` (text capsule) or `MochiBarIconButton` (circle icon), morphing with the group's `"starter.primary"` role |
| Detail: completely unboxed layout | Uses zero card containers—displaying a large visit counter, a natural-width text-only `MochiButton`, and an inline note revealed via `MochiBlurVisibility` directly on the page canvas |
| Cross-route toast | A single `rememberMochiToastState()` and `MochiToastHost` sit outside `MochiNavHost`, keeping confirmation toasts visible after `nav.pop()` |

### Dependencies and Activity setup

Add the Maven Central artifacts shown in the [README installation section](../../README.md#installation), replacing `<version>` with the latest release. Mochi is built with `compileSdk = 36`, `minSdk = 23`, Kotlin `2.3.0` with the Compose Compiler Gradle plugin, and Java `17`.

```kotlin
dependencies {
    implementation("io.github.feice11:mochi-compose:<version>")
    implementation("io.github.feice11:mochi-icons:<version>") // match the mochi-compose version
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.15.0")
}
```

Register `MochiAppStarterActivity` in `AndroidManifest.xml` (in an existing project, replace your launcher entry so only one `LAUNCHER` `Activity` is declared):

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application
        android:label="Mochi Starter"
        android:theme="@android:style/Theme.Material.Light.NoActionBar"
        android:enableOnBackInvokedCallback="true">
        <activity
            android:name="ui.feice.mochi.starter.MochiAppStarterActivity"
            android:exported="true"
            android:windowSoftInputMode="adjustResize">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

Call `mochiEnableEdgeToEdge()` in `Activity.onCreate` before `super.onCreate(savedInstanceState)` (replacing standard `enableEdgeToEdge()`): it configures fully transparent status and navigation bars and disables system contrast enforcement on Android 10+, preventing translucent scrim strips behind the navigation bar or IME. Mochi scaffolds consume status bar, navigation bar, and IME insets internally; avoid wrapping screens in duplicate inset padding. If you call `MochiAppStarter()` from an existing `Activity`'s `setContent`, keep only one root `MochiTheme`.

## 4. Screen implementation order

1. **Plan each screen's focal point and breathing room**: Decide the single visual anchor per screen (large circular primary button, focal metric, media stage, or task list), distinguish unboxed blocks on `groupedBackground` from single-layer grouped cards, and map transitions (`mochiNavSource`, `MochiTabScaffold`, lateral `push`, `MochiSheet` / `MochiDialog`).
2. **Wire root theme and shared toolbars**: Set up `MochiTheme`, `ProvideMochiOverscroll`, and `MochiNavHost` at the root, then assign semantic `navId` and icon `contentKey` values so back gestures and toolbar morphs work end to end.
3. **Select buttons and controls by semantics**: Use appropriately sized `MochiIconButton` controls for primary/universal glyph actions, text-only `MochiButton` controls for labeled actions, and single-line `MochiListRow` items for settings or key-value sets, keeping a single animation owner per changing text, counter, or height.
4. **Connect async states and recovery**: Defer heavy work until `rememberMochiNavSettled()`, wire `MochiEmptyState`, specific error messages, and retry buttons where needed, and preserve user state with `rememberSaveable`.
5. **Verify on device**: Check light and dark modes, large font scales, predictive back gestures, and reduced-motion settings; compilation alone never validates gesture physics or transition continuity.

## 5. Copy and visuals: avoid template defaults

Homogeneous, template-like screens usually stem from unexamined defaults: middle dots (`·`) gluing unrelated facts together, filler subtitles on every row, leading icons on every text button, and cards nested inside cards across every screen. Review UI copy and visual hierarchy against these guidelines:

### Punctuation and formatting

| Avoid | Prefer |
|---|---|
| Gluing different kinds of data onto one line with `"·"`: title + count (`Reports · 3`), status + reason (`Fetch failed · last offers`, `Focus · on`), or chained stats (`12 sources · 48 offers`) | Place each fact in its dedicated slot: counts in trailing `value`, secondary context in `subtitle` when needed. When two clauses share a line, write a natural phrase: `"12 sources, 48 offers"`, `"Fetch failed, showing last offers"`. Reserve `"·"` for two or three parallel metadata attributes of the same item: `"Artist · 03:20"`, `"12 KB · Today 09:41"` |
| Linking explanations with em dashes or `"X — Y"` headings | Separate clauses with a comma or period |
| Formatting every subtitle as `Label: value` (`Status: completed`, `Source: manual`) | Write the value directly when its meaning is clear (`"Completed"`, `"Added manually"`), and omit `subtitle` whenever the title says enough |
| Using emoji as icons or decoration (🚀 ✨ ⚡ in headings, rows, or buttons) | Use `MochiLucideIcon` for UI icons and omit emoji from body copy, buttons, and notifications unless entered by the user (without stuffing a replacement icon into text buttons that already read clearly) |
| Bold or colored keywords across every paragraph, or abstract `"Noun and Noun"` headings | Keep a single primary focal element per screen |
| Mixing full-width and half-width punctuation or inconsistent quotation marks | Use consistent punctuation and one quotation style across the app |

### Wording

- Drop slogan subtitles: replace taglines like `"Your AI price radar"`, `"Feel the music"`, or `"A whole new experience"` with a plain statement of what the screen does (`"Compare model API prices across providers"`), and omit the subtitle when the title already says enough.
- Cut unverifiable adjectives: remove filler words such as `"immersive"`, `"ultimate"`, `"seamless"`, `"elegant"`, `"powerful"`, `"smart"`, `"all-in-one"`, `"next-level"`, `"empower"`, `"pro-grade"`, and `"brand-new"`. State verifiable facts (`"Latency under 30ms"`, `"Supports OpenAI and Anthropic protocols"`) or delete the phrase.
- Skip rhetorical contrasts: avoid `"Not X, but Y"`, `"Not only ... but also"`, and rebutting misconceptions nobody held; state what the feature does directly.
- Avoid padded rule-of-three lists: skip slogans like `"Faster, safer, simpler"` and feature lists padded to three items; list the exact items that exist.
- Delete closing platitudes: cut wrap-ups such as `"At the end of the day"`, `"Start your journey"`, and `"Enjoy!"`.
- Place disclaimers at the decision point: avoid repeating disclaimers across list subtitles; state a constraint once where the user commits (inside a confirmation dialog or in the footer beneath a submit button).
- Avoid narrating the UI: delete `"Tap the button below to get started"` and `"Here you can ..."`; let the control itself express the action.
- Write `"Verb + Object"` labels on text buttons: when a button needs text, replace generic `"OK"`, `"Submit"`, and `"Get started"` labels with specific actions (`"Save track"`, `"Delete 3 records"`), keeping them text-only without a leading icon by default; for universal actions such as play, pause, close, or add, use an icon-only `MochiIconButton` instead.
- Use one term per concept: pick a single noun (such as `"provider"`) and use it consistently rather than alternating between `"source"`, `"provider"`, and `"site"`.
- Write specific loading states: replace `"Working hard, please wait..."` with the active operation (`"Decoding audio"`), showing determinate progress whenever available.
- Write actionable error messages: avoid bare `"Something went wrong"` or raw stack traces; state what happened, what is currently shown, and how to recover (`"Offline, showing last offers"` with a `"Retry"` action).

### Visuals

- Keep clean solid canvases and theme colors (`MochiTheme.colorScheme`, reserving `primary` for accents) without gradient page backgrounds, purple-to-blue card gradients, or gradient text.
- Distinguish unboxed stages from single-layer grouped cards: place hero visuals, primary readouts, media/playback controls, and empty states directly on `groupedBackground` with open whitespace; reserve grouped cards for settings and key-value lists, using at most one card layer in the body without nesting cards inside cards, rounded inner boxes, or clusters of pills, and keeping liquid glass on floating bars and overlays.
- In-app settings screens (modeled on iOS app settings and this repo's `ThemeTab`) use plain text `MochiListRow` / `MochiListPickerRow` items (or monochrome `Symbol` icons) by default, relying on section headers and trailing values for hierarchy; reserve colored leading icon tiles (`Tile`) for top-level system directories, keeping one tone per category and neutral fills for most items.
- Do not decorate utility or software screens with unrelated stock landscapes or abstract 3D renders; show real product UI, domain data, or directly relevant artwork.
- Open root screens directly onto core content or the primary action stage rather than `"large title + slogan + three feature cards"` landing pages, and avoid repeating the same `"spinner/icon + title + paragraph + full-width button"` card template across multiple states.
- Avoid staggered fade-up entrance animations on every block, static counters rolling up from zero on open, and idle breathing or shimmer loops; reserve motion for interactive state changes.
- Represent AI or automated actions with literal task icons (`file-text`, `chart-line`, `message-circle`) rather than generic sparkles, and omit non-interactive `01 / 02 / 03` numbering, fake desktop window dots, and permanent `"NEW"` or `"BETA"` badges.

### Self-check

1. Scan the whole screen composition: where is the single primary focal point? Is there clear size contrast between primary and secondary controls? Were unboxed stages boxed into cards, or were cards nested inside cards?
2. Check every button: do universal actions use icon-only `MochiIconButton` controls (`56–72dp` circle for a hero primary action)? Are text buttons free of redundant leading icons and unnecessary full-width stretching?
3. Read every line of copy and every `subtitle`: if you delete it, does the user lose actionable information? If not, delete it, and audit remaining `·`, `—`, emoji, and filler adjectives.

## 6. Pre-release checklist and delivery notes

Verify the items below that apply to your app's workflows. **When delivering application changes, list only the Mochi mechanisms actually wired with their code locations, and report compilation, automated tests, and on-device verification separately—do not enumerate unused components or write "not applicable + reason" for uninvolved widgets.**

- [ ] Each screen establishes a single visual focal point, primary-to-secondary size hierarchy, and generous spacing (`≥ 28dp` between sections), with no nested cards and restrained list subtitles and button icons.
- [ ] `MochiTheme` (colors, `LocalMochiControlPalette`, `LocalMochiLiquidThumbs`, `MochiMaterials`, `hapticSpec`, `soundSpec`) is wired once at the root; screen code has no appearance or glass-switch branches and passes no per-appearance color overrides to components.
- [ ] `mochiEnableEdgeToEdge()` runs before `super.onCreate`, `MochiTheme` owns system bar icon contrast, safe-area insets are neither missing nor duplicated, and continuous corners stay concentric with inner elements.
- [ ] Screens with outside-card section headings use compact title bars and retain those section headings; catalog roots or focal stages without them keep collapsible large titles where appropriate.
- [ ] `MochiNavHost` distinguishes source-card transitions (`from = key`) from push transitions, predictive back is enabled in the manifest, and participating push-page toolbar controls, `MochiBarGroup` containers, and group items specify stable semantic `navId` and value-stable icon `contentKey` values.
- [ ] Bottom tab bars hide when covered by pushed routes, and multi-page bottom sheets use a dedicated `MochiNavigator` so back pops child routes before closing the sheet (where applicable).
- [ ] Lists and unboxed blocks align to the `16.dp` page rail, each changing text, counter, or card height has a single animation owner, and long pages use lazy containers with `ProvideMochiOverscroll` and `MochiScrollDefaults.flingBehavior()`.
- [ ] Touch targets are at least `44dp`, icon-only controls expose `contentDescription` semantics, and disabled states, drag-out cancellation, large font scales, reduced motion, and older Android API fallbacks behave cleanly.
- [ ] Liquid glass has clear product rationale and power guidance; `WebView` instances stay isolated outside glass backdrop sources; deprecated `mochiSharedElement` is not used.
- [ ] Audited against section 5: no `"·"`-glued heterogeneous facts, slogan subtitles, empty adjectives, emoji icons, or gradient backgrounds.
