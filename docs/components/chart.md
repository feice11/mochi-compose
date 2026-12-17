# MochiChart

[Components](../../README.md#components)  /  [简体中文](../zh_CN/components/chart.md)

`MochiBarChart`, `MochiLineChart`, and `MochiSectorChart` (`ui.feice.mochi.chart`) visualize categorical comparisons, continuous or spline trends, and part-to-whole proportions inside cards and detail pages. All three are in-content data visualization components rendered with solid theme tokens without liquid glass. Default geometry metrics, the `300ms` hold-to-select delay, and automatic tick density are approximations estimated from the default appearance of Swift Charts on iOS 17 / 26 (`BarMark`, `LineMark`, `AreaMark`, `SectorMark`).

## Usage

```kotlin
import kotlin.math.roundToLong
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.chart.MochiBarChart
import ui.feice.mochi.chart.MochiChartPoint
import ui.feice.mochi.chart.MochiLineChart
import ui.feice.mochi.chart.MochiSectorChart
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.theme.MochiTheme

val weeklySteps = persistentListOf(
    MochiChartPoint("Mon", 7420f),
    MochiChartPoint("Tue", 9180f),
    MochiChartPoint("Wed", 6850f),
    MochiChartPoint("Thu", 11280f),
    MochiChartPoint("Fri", 8340f),
)

// Single-series bar chart
MochiBarChart(points = weeklySteps)

// Monotone cubic smooth curve with gradient area fill
MochiLineChart(
    points = weeklySteps,
    smooth = true,
    showArea = true,
)

// Donut chart with rolling counter in the center slot
MochiSectorChart(points = weeklySteps) { selected ->
    val display = selected?.let { weeklySteps[it].value } ?: 43070f
    MochiCounterText(
        value = display.roundToLong(),
        style = MochiTheme.textStyles.titleMedium,
    )
}
```

## Interaction and geometry

- **G2 continuous-curvature bars (`MochiBarChart`)**: Rounds the two top corners for positive bars and the two bottom corners for negative bars using G2 continuous curvature (`BarCornerRadius = 4.dp` by default, clamping to half the bar width on narrow bars to form round caps), while keeping the `0`-baseline edge flat. Multi-series charts support side-by-side (`MochiBarArrangement.Grouped`) and stacked (`MochiBarArrangement.Stacked`, rounding only the outermost segment) layouts, transitioning horizontal slots and vertical spans together on a spring when switching modes.
- **Monotone cubic spline and area fill (`MochiLineChart`)**: Draws a polyline when `smooth = false` and a Fritsch–Carlson monotone cubic Hermite spline when `smooth = true`, zeroing tangents at local extrema and flat segments while constraining slopes within the monotonicity circle so the curve never overshoots adjacent data bounds. `showArea = true` fills between the line and baseline with a vertical gradient (`0.20f` peak alpha for single series, `0.14f` for multi-series); `showPoints = true` draws circular markers framed by a card-colored cutout ring.
- **Parallel seams and rounded sectors (`MochiSectorChart`)**: Lays out sectors clockwise starting from 12 o'clock with a golden-ratio inner hole by default (`SectorInnerRadiusRatio = 0.618f`; pass `0f` for a solid pie chart). When two or more sectors are non-zero, each radial edge insets perpendicularly by `SectorAngularInset` (`1.5.dp`, producing a uniform `3.dp` parallel seam) with tangent circular fillets on all four corners; a single `100%` sector draws as a full ring with no seam. Selecting a sector shifts it `5.dp` outward along its bisector and expands its outer radius by `1.5.dp` while dimming unselected sectors to `dimAlpha`.
- **Axes and selection gestures**: Cartesian charts place Y-axis ticks on the trailing side (right in LTR) snapped to `1 / 2 / 5 × 10ⁿ` steps and X-axis category labels along the bottom with automatic stride thinning when labels would collide. Holding for `300ms` or dragging horizontally past touch slop activates `chartXSelection`, displaying a vertical rule line and a G2 rounded annotation bubble with light tick haptics (vertical swipes yield immediately to enclosing scroll containers). `MochiSectorChart` defaults to `keepSelection = true`, supporting tap-to-toggle selection and continuous angular scrubbing around the ring.
- **Transitions, accessibility, and zero draw allocations**: Initial entry waits for frame settle before growing bars, tracing lines, or sweeping sectors with `MochiMotionTokens.Page`; data updates interpolate continuously from current displayed values without snapping back on interruption, and fall back to in-place crossfades when system animations are disabled or `LocalMochiReduceMotion` is active. Axis `TextLayoutResult` instances are pre-measured on data changes, while draw passes reuse `Path`, float buffers, and cached gradient brushes with zero per-frame allocations; every point and sector exposes an individual semantics node.

## Multi-series usage

```kotlin
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.chart.MochiBarArrangement
import ui.feice.mochi.chart.MochiBarChart
import ui.feice.mochi.chart.MochiChartPoint
import ui.feice.mochi.chart.MochiChartSeries

val series = persistentListOf(
    MochiChartSeries(
        name = "Indoor",
        points = persistentListOf(
            MochiChartPoint("Mon", 21f),
            MochiChartPoint("Tue", 22f),
            MochiChartPoint("Wed", 20f),
        ),
    ),
    MochiChartSeries(
        name = "Outdoor",
        points = persistentListOf(
            MochiChartPoint("Mon", 16f),
            MochiChartPoint("Tue", 19f),
            MochiChartPoint("Wed", 14f),
        ),
    ),
)

MochiBarChart(
    series = series,
    arrangement = MochiBarArrangement.Grouped,
)
```

## MochiBarChart parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `points` / `series` | `ImmutableList<MochiChartPoint>` / `ImmutableList<MochiChartSeries>` | Required | Single-series point list, or multi-series list (X-axis labels read from the first series) |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the chart; defaults to `200.dp` tall when height is unbounded |
| `color` | `Color` | `Color.Unspecified` | Bar color for the single-series overload; falls back to the first color in `colors.palette` |
| `arrangement` | `MochiBarArrangement` | `MochiBarArrangement.Grouped` | Multi-series bar layout: `Grouped` (side-by-side) or `Stacked` |
| `cornerRadius` | `Dp` | `MochiChartDefaults.BarCornerRadius` | G2 continuous corner radius at the free end of each bar |
| `yTickCount` | `Int` | `MochiChartDefaults.YTickCount` | Target number of horizontal Y-axis grid lines |
| `xLabelStride` | `Int` | `0` | Step between visible X-axis labels; `0` computes stride automatically from label width |
| `valueFormatter` | `(Float) -> String` | `MochiChartDefaults.ValueFormatter` | Formats values in the selection bubble and accessibility descriptions |
| `axisValueFormatter` | `(Float) -> String` | `valueFormatter` | Formats Y-axis tick labels |
| `colors` | `MochiChartColors` | `MochiChartDefaults.colors()` | Grid, axis label, rule line, annotation bubble, and series palette colors |
| `behavior` | `MochiChartBehavior` | `MochiChartDefaults.behavior()` | Selection gesture, persistence, dim alpha, entry animation, and haptic configuration |
| `onSelectionChange` | `((Int?) -> Unit)?` | `null` | Callback invoked when the selected category index changes (`null` when cleared) |

## MochiLineChart parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `points` / `series` | `ImmutableList<MochiChartPoint>` / `ImmutableList<MochiChartSeries>` | Required | Single-series point list, or multi-series list (X-axis labels read from the first series) |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the chart; defaults to `200.dp` tall when height is unbounded |
| `color` | `Color` | `Color.Unspecified` | Line, area fill, and marker color for the single-series overload; falls back to the first color in `colors.palette` |
| `smooth` | `Boolean` | `false` | Connects points with a Fritsch–Carlson monotone cubic spline when `true` |
| `showArea` | `Boolean` | `false` | Draws a vertical gradient area fill between the line and baseline |
| `showPoints` | `Boolean` | `false` | Draws circular point markers with a card-colored cutout ring at each data point |
| `includeZero` | `Boolean` | `false` | Forces the Y-axis scale to include `0` |
| `lineWidth` | `Dp` | `MochiChartDefaults.LineWidth` | Stroke width of the line or curve |
| `pointRadius` | `Dp` | `MochiChartDefaults.PointRadius` | Radius of data point markers |
| `yTickCount` | `Int` | `MochiChartDefaults.YTickCount` | Target number of horizontal Y-axis grid lines |
| `xLabelStride` | `Int` | `0` | Step between visible X-axis labels; `0` computes stride automatically from label width |
| `valueFormatter` | `(Float) -> String` | `MochiChartDefaults.ValueFormatter` | Formats values in the selection bubble and accessibility descriptions |
| `axisValueFormatter` | `(Float) -> String` | `valueFormatter` | Formats Y-axis tick labels |
| `colors` | `MochiChartColors` | `MochiChartDefaults.colors()` | Grid, axis label, rule line, annotation bubble, and series palette colors |
| `behavior` | `MochiChartBehavior` | `MochiChartDefaults.behavior()` | Selection gesture, persistence, dim alpha, entry animation, and haptic configuration |
| `onSelectionChange` | `((Int?) -> Unit)?` | `null` | Callback invoked when the selected category index changes (`null` when cleared) |

## MochiSectorChart parameters

Only positive weights are selectable. When the selected weight becomes zero, the chart clears selection and calls `onSelectionChange(null)`. For small values, set units or precision with `valueFormatter`. Percentages always use the original weights.

| Parameter | Type | Default | Description |
|---|---|---|---|
| `points` | `ImmutableList<MochiChartPoint>` | Required | Angles follow relative positive weights. Negative and non-finite values count as `0`. For example, `0.00001f` and `0.00003f` represent 25% and 75%. |
| `modifier` | `Modifier` | `Modifier` | Modifier applied to the chart; defaults to `200×200.dp` when size is unconstrained |
| `innerRadiusRatio` | `Float` | `MochiChartDefaults.SectorInnerRadiusRatio` | Inner-to-outer radius ratio (`0f..0.92f`); `0f` renders a pie chart |
| `angularInset` | `Dp` | `MochiChartDefaults.SectorAngularInset` | Perpendicular inset per radial edge; adjacent sectors are separated by `2 × angularInset` |
| `cornerRadius` | `Dp` | `MochiChartDefaults.SectorCornerRadius` | Fillet radius applied to the four inner and outer corners of each sector |
| `valueFormatter` | `(Float) -> String` | `MochiChartDefaults.ValueFormatter` | Formats sector values for accessibility descriptions |
| `colors` | `MochiChartColors` | `MochiChartDefaults.colors()` | Chart colors; sectors without an explicit color cycle through `colors.palette` |
| `behavior` | `MochiChartBehavior` | `MochiChartDefaults.behavior(keepSelection = true)` | Selection gesture, dim alpha, entry animation, and haptic configuration |
| `onSelectionChange` | `((Int?) -> Unit)?` | `null` | Callback invoked when the selected sector index changes (`null` when cleared) |
| `centerContent` | `(@Composable BoxScope.(selectedIndex: Int?) -> Unit)?` | `null` | Center slot inside the donut hole receiving the active sector index (`null` when unselected) |

## Data and behavior parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `MochiChartPoint.label` | `String` | Required | Category label used on X-axis, selection bubble, and accessibility nodes |
| `MochiChartPoint.value` | `Float` | Required | Numeric value; `NaN` is treated as `0` |
| `MochiChartPoint.color` | `Color` | `Color.Unspecified` | Optional per-point color override for an individual bar, marker, or sector |
| `MochiChartSeries.name` | `String` | Required | Series name shown in multi-series annotation bubbles and accessibility descriptions |
| `MochiChartSeries.points` | `ImmutableList<MochiChartPoint>` | Required | Ordered points belonging to the series |
| `MochiChartSeries.color` | `Color` | `Color.Unspecified` | Series color; defaults to cycling through `colors.palette` |
| `MochiChartBehavior.selectable` | `Boolean` | `true` | Enables hold, tap, or drag selection gestures |
| `MochiChartBehavior.keepSelection` | `Boolean` | `false` | Retains selection after release and enables tap-to-select / tap-again-to-clear |
| `MochiChartBehavior.dimAlpha` | `Float` | `0.3f` | Target alpha applied to unselected items while a selection is active |
| `MochiChartBehavior.animate` | `Boolean` | `true` | Plays bar growth, line reveal, or sector sweep on initial entry |
| `MochiChartBehavior.annotationAboveChart` | `Boolean` | `false` | Places the Cartesian selection bubble above the plot area (over an external header) |
| `MochiChartBehavior.hapticProfile` | `MochiHapticProfile` | `MochiHapticProfile.IosLike` | Haptic feedback profile played when selection changes |

## MochiChartDefaults

| Name | Value | Description |
|---|---|---|
| `Height` | `200.dp` | Default chart height when unbounded (also default width and height for sector charts) |
| `BarCornerRadius` | `4.dp` | Default G2 continuous corner radius at the free end of bars |
| `LineWidth` | `2.dp` | Default stroke width for polylines and smooth curves |
| `PointRadius` | `3.dp` | Default radius for line data point markers |
| `SectorInnerRadiusRatio` | `0.618f` | Default inner-to-outer radius ratio for donut charts |
| `SectorAngularInset` | `1.5.dp` | Perpendicular inset per sector side (`3.dp` total seam between adjacent sectors) |
| `SectorCornerRadius` | `5.dp` | Default corner fillet radius on inner and outer sector corners |
| `YTickCount` | `4` | Target number of Y-axis grid lines and tick labels |
| `ValueFormatter` | `{ formatValue(it) }` | Default formatter lambda delegating to `formatValue` |
| `formatValue(value: Float)` | `String` | Formats finite values with locale grouping: integer when `abs(value) ≥ 100f`, up to two decimals otherwise (`"–"` for non-finite values) |
| `axisLabelStyle()` | `TextStyle` | Default axis label typography (`labelSmall` with `FontWeight.Normal` and `0.sp` letter spacing) |
| `palette()` | `ImmutableList<Color>` | 6-color series palette derived from theme `primary`, `tertiary`, and `secondary` |
| `behavior(selectable, keepSelection, dimAlpha, animate, annotationAboveChart, hapticProfile)` | `MochiChartBehavior` | Factory creating `MochiChartBehavior` (`selectable = true`, `keepSelection = false`, `dimAlpha = 0.3f`, `animate = true`, `annotationAboveChart = false`, `hapticProfile = MochiHapticProfile.IosLike`) |

### `MochiChartColors` (`MochiChartDefaults.colors(...)`)

| Name | Default | Description |
|---|---|---|
| `grid` | `LocalMochiControlPalette.current?.listDivider` (fallback `outlineVariant.copy(alpha = 0.6f)`) | Horizontal Y-axis grid line color |
| `axisLabel` | `MochiTheme.colorScheme.onSurfaceVariant` | X-axis and Y-axis tick label color |
| `rule` | `MochiTheme.colorScheme.onSurface.copy(alpha = 0.3f)` | Vertical selection rule line color |
| `annotationContainer` | `MochiDefaults.fill()` composited over `groupedContainer().compositeOver(surface)` | Opaque background fill of the selection annotation bubble |
| `annotationLabel` | `MochiTheme.colorScheme.onSurfaceVariant` | Category and series label color inside the annotation bubble |
| `annotationValue` | `MochiTheme.colorScheme.onSurface` | Value text color inside the annotation bubble |
| `palette` | `MochiChartDefaults.palette()` | 6-color cycle: `primary`, `tertiary`, `secondary`, followed by those three colors blended `0.45f` toward `groupedContainer().compositeOver(surface)` |
