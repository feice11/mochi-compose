// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.mochiSpring
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.glow.MochiGlowDefaults
import ui.feice.mochi.effect.glow.mochiGlow
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.effect.metaball.MochiBlob
import ui.feice.mochi.effect.metaball.MochiMetaballColors
import ui.feice.mochi.effect.metaball.MochiMetaballFrame
import ui.feice.mochi.effect.metaball.drawMochiMetaball
import ui.feice.mochi.effect.metaball.proximityFuse
import ui.feice.mochi.effect.metaball.rememberMochiLiquidBridgeTracker
import ui.feice.mochi.effect.metaball.rememberMochiMetaballRenderer
import ui.feice.mochi.haptic.MochiEnvelopePoint
import ui.feice.mochi.haptic.MochiHaptic
import ui.feice.mochi.haptic.rememberMochiFeedback
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.shape.mochiBorder
import ui.feice.mochi.sound.MochiSoundCue
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

@Composable
internal fun EnvelopeOscilloscope(
    initialSharpness: Float,
    points: ImmutableList<MochiEnvelopePoint>,
    playhead: () -> Float,
    modifier: Modifier = Modifier,
) {
    val cs = MochiTheme.colorScheme
    val shape = remember { MochiRoundedRectangle(18.dp) }
    val fillTint = cs.primary.copy(alpha = 0.16f)
    val primaryStroke = cs.primary
    val sharpStroke = cs.tertiary
    val gridColor = cs.outlineVariant.copy(alpha = 0.45f)
    val cursorColor = cs.onSurface.copy(alpha = 0.55f)
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(128.dp)
            .background(MochiDefaults.fill(), shape)
            .mochiBorder(0.75.dp, cs.outlineVariant.copy(alpha = 0.5f), shape)
            .clip(shape)
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f || points.isEmpty()) return@Canvas

        for (row in 0..2) {
            val y = h * (row / 2f)
            drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
        }

        val totalMs = points.sumOf { it.durationMillis }.coerceAtLeast(1L).toFloat()
        val intensityPath = Path()
        val areaPath = Path()
        val sharpnessPath = Path()

        intensityPath.moveTo(0f, h)
        areaPath.moveTo(0f, h)
        sharpnessPath.moveTo(0f, h * (1f - initialSharpness.coerceIn(0f, 1f)))

        var accMs = 0L
        for (pt in points) {
            accMs += pt.durationMillis
            val x = (accMs / totalMs).coerceIn(0f, 1f) * w
            val yI = h * (1f - pt.intensity.coerceIn(0f, 1f))
            val yS = h * (1f - pt.sharpness.coerceIn(0f, 1f))
            intensityPath.lineTo(x, yI)
            areaPath.lineTo(x, yI)
            sharpnessPath.lineTo(x, yS)
        }
        areaPath.lineTo(w, h)
        areaPath.close()

        drawPath(areaPath, fillTint)
        drawPath(
            sharpnessPath,
            sharpStroke,
            style = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dashEffect),
        )
        drawPath(
            intensityPath,
            primaryStroke,
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        val p = playhead()
        if (p in 0.001f..0.995f) {
            val cx = p * w
            drawLine(cursorColor, Offset(cx, 0f), Offset(cx, h), strokeWidth = 1.5.dp.toPx())
        }
    }
}

@Composable
internal fun SoundWaveformOscilloscope(
    bins: ImmutableList<Float>,
    gainScale: Float,
    playhead: () -> Float,
    modifier: Modifier = Modifier,
    active: Boolean = true,
) {
    val cs = MochiTheme.colorScheme
    val shape = remember { MochiRoundedRectangle(18.dp) }
    val barColor = if (active) cs.secondary else cs.onSurfaceVariant.copy(alpha = 0.35f)
    val midColor = cs.outlineVariant.copy(alpha = 0.45f)
    val cursorColor = cs.onSurface.copy(alpha = 0.55f)
    val clampedGain = gainScale.coerceIn(0.25f, 1.15f)

    Canvas(
        modifier
            .fillMaxWidth()
            .height(88.dp)
            .background(MochiDefaults.fill(), shape)
            .mochiBorder(0.75.dp, cs.outlineVariant.copy(alpha = 0.5f), shape)
            .clip(shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        val w = size.width
        val h = size.height
        val midY = h * 0.5f
        if (w <= 1f || h <= 1f) return@Canvas

        drawLine(midColor, Offset(0f, midY), Offset(w, midY), strokeWidth = 1.dp.toPx())
        if (bins.isEmpty()) return@Canvas

        val n = bins.size
        val stepX = w / n.toFloat()
        val strokeW = (stepX * 0.62f).coerceIn(1.5.dp.toPx(), 4.dp.toPx())
        for (i in 0 until n) {
            val amp = (abs(bins[i]) * clampedGain).coerceIn(0.02f, 1f)
            val halfSpan = amp * (h * 0.46f)
            val x = (i + 0.5f) * stepX
            drawLine(
                color = barColor,
                start = Offset(x, midY - halfSpan),
                end = Offset(x, midY + halfSpan),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
            )
        }

        val p = playhead()
        if (active && p in 0.001f..0.995f) {
            val cx = p * w
            drawLine(cursorColor, Offset(cx, 0f), Offset(cx, h), strokeWidth = 1.5.dp.toPx())
        }
    }
}

private val LiquidReturnSpring = mochiSpring<Offset>(380, bounce = 0.22)

private fun demoSaddleDistancePx(a: Rect, radiusA: Float, b: Rect, radiusB: Float, fusePx: Float): Float {
    val rA = radiusA.coerceIn(0f, min(a.width, a.height) * 0.5f)
    val rB = radiusB.coerceIn(0f, min(b.width, b.height) * 0.5f)
    val dx = max(abs(a.center.x - b.center.x) - (a.width * 0.5f - rA) - (b.width * 0.5f - rB), 0f)
    val dy = max(abs(a.center.y - b.center.y) - (a.height * 0.5f - rA) - (b.height * 0.5f - rB), 0f)
    return (hypot(dx, dy) - (rA + rB)) * 0.5f - fusePx.coerceAtLeast(0f) * 0.25f
}

@Composable
internal fun LiquidTensionStage(
    onCoalesce: (Float) -> Unit,
    onPinchOff: (Float) -> Unit,
    onStretch: (Float) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val cs = MochiTheme.colorScheme
    val shadows = MochiTheme.shadows
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val feedback = rememberMochiFeedback()
    val renderer = rememberMochiMetaballRenderer()
    val tracker = rememberMochiLiquidBridgeTracker(maxItems = 2, haptic = feedback.haptic)
    val pointer = remember { mutableStateOf(Offset.Zero) }
    val glow = rememberMochiGlowState(pointer = { pointer.value })
    val dragging = remember { mutableStateOf(false) }
    val dragOffset = remember { mutableStateOf(Offset.Zero) }
    val animOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var bridgedLabel by remember { mutableStateOf(false) }

    val colors = remember(cs.primaryContainer, cs.secondaryContainer, cs.shadow) {
        MochiMetaballColors(a = cs.secondaryContainer, b = cs.primaryContainer, shadow = cs.shadow)
    }
    val shadow = remember(shadows, density, cs.isDark) { shadows.floating.resolve(density, cs.isDark) }
    val baseWPx = with(density) { 176.dp.toPx() }
    val baseHPx = with(density) { 52.dp.toPx() }
    val dropPx = with(density) { 68.dp.toPx() }
    val topPadPx = with(density) { 20.dp.toPx() }
    val botPadPx = with(density) { 20.dp.toPx() }
    val fuseRangePx = with(density) { 52.dp.toPx() }
    val fuseMaxPx = with(density) { 32.dp.toPx() }

    fun curOffset(): Offset = if (dragging.value) dragOffset.value else animOffset.value

    Box(
        modifier
            .fillMaxWidth()
            .height(210.dp),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(baseWPx, baseHPx, dropPx, fuseRangePx) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val baseRect = Rect(Offset((w - baseWPx) / 2f, h - botPadPx - baseHPx), Size(baseWPx, baseHPx))
                        val drop0 = Rect(Offset((w - dropPx) / 2f, topPadPx), Size(dropPx, dropPx))
                        val start = curOffset()
                        if (!drop0.translate(start).inflate(16.dp.toPx()).contains(down.position)) return@awaitEachGesture

                        dragOffset.value = start
                        dragging.value = true
                        pointer.value = down.position
                        feedback.perform(MochiSoundCue.Pickup)
                        var lastPos = down.position
                        var lastTimeMs = down.uptimeMillis
                        val dens = density.density.coerceAtLeast(0.5f)
                        val initDrop = drop0.translate(start)
                        val initFuse = fuseMaxPx * proximityFuse(baseRect, initDrop, fuseRangePx)
                        val initSaddle = demoSaddleDistancePx(baseRect, baseHPx / 2f, initDrop, dropPx / 2f, initFuse)
                        tracker.onPairFrame(baseRect, baseHPx / 2f, initDrop, dropPx / 2f, initFuse, 0f)
                        var prevBridged = initSaddle <= 0f
                        var prevSaddle = initSaddle
                        var minSaddle = initSaddle
                        var stretchAnchor = initSaddle
                        var lastStretchUiMs = 0L
                        bridgedLabel = prevBridged

                        scope.launch {
                            animOffset.stop()
                            glow.press(
                                radius = MochiGlowDefaults.radius(drop0.size, this@pointerInput),
                                intensity = MochiGlowDefaults.SurfaceIntensity,
                            )
                        }

                        while (true) {
                            val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) break
                            val dtSec = ((ch.uptimeMillis - lastTimeMs).coerceIn(2L, 80L)) / 1000f
                            val delta = ch.position - lastPos
                            dragOffset.value += delta
                            lastPos = ch.position
                            lastTimeMs = ch.uptimeMillis
                            pointer.value = ch.position

                            val curDrop = drop0.translate(dragOffset.value)
                            val curFuse = fuseMaxPx * proximityFuse(baseRect, curDrop, fuseRangePx)
                            val saddle = demoSaddleDistancePx(baseRect, baseHPx / 2f, curDrop, dropPx / 2f, curFuse)
                            val saddleDelta = saddle - prevSaddle
                            prevSaddle = saddle
                            tracker.onPairFrame(baseRect, baseHPx / 2f, curDrop, dropPx / 2f, curFuse, dtSec)

                            val speedNorm = ((hypot(delta.x, delta.y) / dtSec) / (800f * dens)).coerceIn(0.2f, 1f)
                            if (!prevBridged && saddle <= -1f * dens) {
                                prevBridged = true
                                minSaddle = saddle
                                stretchAnchor = saddle
                                bridgedLabel = true
                                onCoalesce(speedNorm)
                            } else if (prevBridged && saddle >= 1.5f * dens) {
                                prevBridged = false
                                minSaddle = saddle
                                stretchAnchor = saddle
                                bridgedLabel = false
                                onPinchOff(speedNorm)
                            } else if (prevBridged) {
                                if (saddle < minSaddle) minSaddle = saddle
                                val zoneStartPx = -11f * dens
                                if (saddleDelta < 0f && stretchAnchor - saddle > 1.6f * dens) {
                                    stretchAnchor = max(saddle, zoneStartPx)
                                } else if (saddleDelta > 0f && minSaddle <= -2.4f * dens && saddle in zoneStartPx..(1.35f * dens)) {
                                    val t = ((saddle / dens - (-11f)) / 12.35f).coerceIn(0f, 1f)
                                    val stepPx = (2.0f - 1.20f * t) * dens
                                    if (saddle - max(stretchAnchor, zoneStartPx) >= stepPx && ch.uptimeMillis - lastStretchUiMs >= 28L) {
                                        stretchAnchor = saddle
                                        lastStretchUiMs = ch.uptimeMillis
                                        onStretch(t)
                                    }
                                }
                            }
                            ch.consume()
                        }

                        val endDrag = dragOffset.value
                        scope.launch {
                            glow.release()
                            animOffset.snapTo(endDrag)
                            dragging.value = false
                            var lastFrameMs = SystemClock.uptimeMillis()
                            animOffset.animateTo(Offset.Zero, LiquidReturnSpring) {
                                val now = SystemClock.uptimeMillis()
                                val dtSec = ((now - lastFrameMs).coerceIn(2L, 60L)) / 1000f
                                lastFrameMs = now
                                val curDrop = drop0.translate(value)
                                val curFuse = fuseMaxPx * proximityFuse(baseRect, curDrop, fuseRangePx)
                                val saddle = demoSaddleDistancePx(baseRect, baseHPx / 2f, curDrop, dropPx / 2f, curFuse)
                                tracker.onPairFrame(baseRect, baseHPx / 2f, curDrop, dropPx / 2f, curFuse, dtSec)
                                if (prevBridged && saddle >= 1.5f * density.density) {
                                    prevBridged = false
                                    bridgedLabel = false
                                    onPinchOff(0.55f)
                                }
                            }
                        }
                    }
                }
                .drawBehind {
                    val baseRect = Rect(Offset((size.width - baseWPx) / 2f, size.height - botPadPx - baseHPx), Size(baseWPx, baseHPx))
                    val dropRect = Rect(Offset((size.width - dropPx) / 2f, topPadPx), Size(dropPx, dropPx)).translate(curOffset())
                    val near = proximityFuse(baseRect, dropRect, fuseRangePx)
                    val frame = MochiMetaballFrame(
                        a = MochiBlob(baseRect, baseHPx / 2f),
                        b = MochiBlob(dropRect, dropPx / 2f),
                        fuse = fuseMaxPx * near,
                    )
                    drawMochiMetaball(renderer, frame, colors, shadow, smoothing = 1f, glow = glow)
                },
        )

        Box(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = 20.dp)
                .size(68.dp)
                .graphicsLayer {
                    val d = curOffset()
                    translationX = d.x
                    translationY = d.y
                },
            contentAlignment = Alignment.Center,
        ) {
            Glyph(DemoIcons.METABALL, cs.onPrimaryContainer, size = 24, filled = true)
        }

        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 20.dp)
                .size(176.dp, 52.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (bridgedLabel) tr("已连上") else tr("往下拖水滴"),
                style = MochiTheme.textStyles.labelLarge,
                color = cs.onSecondaryContainer,
            )
        }
    }
}

@Composable
internal fun ContinuousTexturePad(haptic: MochiHaptic, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val shape = remember { MochiRoundedRectangle(20.dp) }
    val pointer = remember { mutableStateOf(Offset.Zero) }
    val glow = rememberMochiGlowState(pointer = { pointer.value })
    var liveIntensity by remember { mutableFloatStateOf(0f) }
    var liveSharpness by remember { mutableFloatStateOf(0.5f) }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(128.dp)
                .background(MochiDefaults.fill(), shape)
                .mochiBorder(0.75.dp, cs.outlineVariant.copy(alpha = 0.5f), shape)
                .mochiGlow(glow, shape)
                .pointerInput(haptic) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        pointer.value = down.position
                        var lastSamplePos = down.position
                        var lastSampleMs = down.uptimeMillis
                        var lastEmitMs = 0L
                        var smoothedSpeedDp = 0f
                        var accumPx = 0f
                        val stepPx = with(density) { 4.dp.toPx() }
                        val dens = density.density.coerceAtLeast(0.5f)
                        scope.launch {
                            glow.press(
                                radius = MochiGlowDefaults.radius(Size(size.width.toFloat(), size.height.toFloat()), this@pointerInput),
                            )
                        }
                        try {
                            while (true) {
                                val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) break
                                pointer.value = ch.position
                                val sharpness = (ch.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                liveSharpness = sharpness

                                val dtMs = ch.uptimeMillis - lastSampleMs
                                val dist = hypot(ch.position.x - lastSamplePos.x, ch.position.y - lastSamplePos.y)
                                // 过滤高采样率触控屏同毫秒或亚像素空帧，避免误清连续调制槽位
                                if (dist < 0.35f && dtMs < 24L) {
                                    ch.consume()
                                    continue
                                }
                                if (dist < 0.35f) {
                                    smoothedSpeedDp = 0f
                                    liveIntensity = 0f
                                    lastSampleMs = ch.uptimeMillis
                                    haptic.stopContinuousTexture()
                                    ch.consume()
                                    continue
                                }

                                val safeDtSec = dtMs.coerceIn(1L, 80L) / 1000f
                                lastSamplePos = ch.position
                                lastSampleMs = ch.uptimeMillis
                                val instSpeedDp = (dist / safeDtSec) / dens
                                smoothedSpeedDp = if (smoothedSpeedDp <= 1f) {
                                    instSpeedDp
                                } else {
                                    0.45f * instSpeedDp + 0.55f * smoothedSpeedDp
                                }
                                val intensity = (0.20f + 0.80f * ((smoothedSpeedDp - 10f) / 340f).coerceIn(0f, 1f)).coerceIn(0f, 1f)
                                liveIntensity = intensity

                                if (haptic.capabilities.richTapRealtimeLoop) {
                                    haptic.updateContinuousTexture(intensity, sharpness, force = true)
                                } else {
                                    accumPx += dist
                                    val elapsedEmit = ch.uptimeMillis - lastEmitMs
                                    if (accumPx >= stepPx || elapsedEmit >= 28L) {
                                        accumPx %= stepPx
                                        lastEmitMs = ch.uptimeMillis
                                        haptic.updateContinuousTexture(intensity, sharpness, force = true)
                                    }
                                }
                                ch.consume()
                            }
                        } finally {
                            liveIntensity = 0f
                            haptic.stopContinuousTexture()
                            scope.launch { glow.release() }
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Glyph(DemoIcons.HAPTICS, cs.onSurfaceVariant, size = 24)
                Text(
                    if (haptic.capabilities.hasLinearActuator) tr("按住滑动手指") else tr("当前设备无线性马达，已跳过连续纹理"),
                    style = ts.subhead,
                    color = cs.onSurfaceVariant,
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                (liveIntensity * 100f).roundToInt().let { v ->
                    tr("强度 $v%", "Intensity $v%", "Intensidad $v%")
                },
                style = ts.footnote,
                color = cs.onSurfaceVariant,
            )
            Text(
                (liveSharpness * 100f).roundToInt().let { v ->
                    tr("锐度 $v%", "Sharpness $v%", "Nitidez $v%")
                },
                style = ts.footnote,
                color = cs.onSurfaceVariant,
            )
        }
    }
}
