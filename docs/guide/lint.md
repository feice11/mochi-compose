# Lint checks

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/lint.md)

`mochi-compose` ships a set of Android Lint checks that point out layouts which look like generic templates: nested cards, stacks of equally weighted cards, several hero buttons on one screen, dot-joined copy, emoji decoration, gradient backgrounds and stretched or icon-prefixed text buttons. The checks follow the rules in [Application integration](application-integration.md) and [Design principles](design-principles.md).

## Setup

None. The checks are packaged in the `mochi-compose` AAR as `lint.jar`, so any module that depends on `mochi-compose` picks them up. They run with `./gradlew lint` (or `lintDebug`, `lintRelease`) and show up as inline warnings in Android Studio. Issue IDs start with `Mochi`.

Only calls that resolve to functions in `ui.feice.mochi.*` count as Mochi calls. Copy checks look at string literals and the constant parts of string templates passed to Mochi composables or to any `Text(...)`.

## Rules

| ID | Severity | Flags | Do instead |
|---|---|---|---|
| `MochiNestedCard` | Warning | `MochiListCard`, `MochiListSection` or `mochiListSection` inside the content of another of these | Keep one card layer: flatten the inner group into rows or make it a sibling section separated by `MochiDefaults.SectionSpacing` |
| `MochiMultipleHeroButtons` | Warning | More than one `MochiHeroIconButton` in one function | Keep one visual focal point; use 48dp / 36dp `MochiIconButton` for secondary actions |
| `MochiTooManyCards` | Informational | More than four card calls in one function | Lower the density; put hero media, readouts, primary action stages and empty states directly on `MochiDefaults.groupedBackground()` |
| `MochiDotJoinedText` | Warning | Text containing `·` or ` • ` | Put counts or short states in the row's trailing `value`, explanations in `subtitle`, other facts in their own rows |
| `MochiEmojiText` | Warning | Text containing emoji | Write the fact in words; use `MochiLucideIcon` where a glyph carries meaning |
| `MochiGradientBackground` | Warning | A `Brush.*Gradient(...)` passed to `Modifier.background(...)`, directly or through a local `val`, in files that import from `ui.feice.mochi` | Take background colors from the theme (`MochiDefaults.groupedBackground()`, `MochiTheme.colorScheme`, glass materials) |
| `MochiFullWidthButton` | Informational | `MochiButton` whose `modifier` calls `fillMaxWidth` | Let body buttons wrap their content width |
| `MochiIconTextButton` | Informational | `MochiButton` whose content has both a `MochiLucideIcon` / `MochiIonicon` / `MochiIcon` and a `Text` | Keep text buttons text-only; use `MochiIconButton` with `contentDescription` for universal glyphs |

## Suppressing

Suppress a single declaration or call site with the standard annotation:

```kotlin
@Suppress("MochiFullWidthButton")
@Composable
fun CheckoutBar() {
    MochiButton(onClick = onPay, modifier = Modifier.fillMaxWidth()) { Text("Pay 42.00") }
}
```

Turn a rule off or change its severity for a whole module in `build.gradle.kts`:

```kotlin
android {
    lint {
        disable += "MochiTooManyCards"
        warning += "MochiFullWidthButton"
    }
}
```

`lint.xml` and baselines work as with any other lint issue.

## Limits

The checks are heuristics. They count calls inside one function and read string literals; they do not see layouts assembled across several functions, text loaded from resources, or what is actually on screen. A clean lint run does not mean a screen follows the design guidelines, and a warning can be wrong for a deliberate design. Treat findings as prompts to review the screen against [Design principles](design-principles.md), and suppress them where the layout is intentional.
