// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.perf

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.sun.management.ThreadMXBean
import java.lang.management.ManagementFactory
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurRevealText
import ui.feice.mochi.effect.content.MochiBlurRevealUnit
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiBlurTransitions
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.effect.content.MochiDrawIcon
import ui.feice.mochi.effect.content.MochiFlyInText
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.effect.elastic.mochiBoundedPressDeform
import ui.feice.mochi.effect.elastic.mochiJelly
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.elastic.mochiRubberBand
import ui.feice.mochi.effect.elastic.rememberMochiRubberBandState
import ui.feice.mochi.effect.glow.MochiGlowDefaults
import ui.feice.mochi.effect.glow.mochiPressGlow
import ui.feice.mochi.effect.glow.mochiPressIndication
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.effect.metaball.MochiBlob
import ui.feice.mochi.effect.metaball.MochiMetaballColors
import ui.feice.mochi.effect.metaball.MochiMetaballFrame
import ui.feice.mochi.effect.metaball.MochiMetaballShadow
import ui.feice.mochi.effect.metaball.drawMochiMetaball
import ui.feice.mochi.effect.metaball.proximityFuse
import ui.feice.mochi.effect.metaball.rememberMochiMetaballRenderer
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.effect.symbol.MochiSymbol
import ui.feice.mochi.effect.symbol.MochiSymbolEffect
import ui.feice.mochi.effect.symbol.MochiVariableColorSymbol
import ui.feice.mochi.effect.symbol.mochiSymbolEffect
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiConcentric
import ui.feice.mochi.shape.MochiConcentricContainer
import ui.feice.mochi.shape.MochiExpressiveShapes
import ui.feice.mochi.shape.MochiPolygon
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.shape.MochiSuperellipse
import ui.feice.mochi.shape.mochiBorder
import ui.feice.mochi.shape.rememberMochiAnimatedCornerShape
import ui.feice.mochi.shape.rememberMochiMorphShape
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@OptIn(ExperimentalComposeUiApi::class)
class PerfMotionTest {
    private data class SceneMetrics(
        val name: String,
        val frames: Int,
        val meanMs: Double,
        val p50Ms: Double,
        val p95Ms: Double,
        val recompositionsPerFrame: Double,
        val allocatedBytesPerFrame: Long,
    )

    private val threadMx: ThreadMXBean = (ManagementFactory.getThreadMXBean() as ThreadMXBean).also { bean ->
        if (bean.isThreadAllocatedMemorySupported && !bean.isThreadAllocatedMemoryEnabled) {
            bean.isThreadAllocatedMemoryEnabled = true
        }
    }

    @Suppress("DEPRECATION")
    private fun allocatedBytesNow(): Long = threadMx.getThreadAllocatedBytes(Thread.currentThread().id)

    // 测速要渲染几百帧，平时跳过；设置环境变量 MOCHI_PERF=1 时才跑。
    @org.junit.Before
    fun requirePerfFlag() = org.junit.Assume.assumeTrue(System.getenv("MOCHI_PERF") == "1")

    @Test
    fun benchmarkMotionEffects() {
        val results = listOf(
            measureTextAndCounterScene(),
            measureMorphIconSymbolAndShapeScene(),
            measureMetaballShadowAndG2Scene(),
            measurePressDeformGlowAndElasticScene(),
        )
        var totalMean = 0.0
        var totalP95 = 0.0
        var totalRecomp = 0.0
        var totalAlloc = 0L
        for (m in results) {
            totalMean += m.meanMs
            totalP95 += m.p95Ms
            totalRecomp += m.recompositionsPerFrame
            totalAlloc += m.allocatedBytesPerFrame
            assertTrue("Expected positive frame time for ${m.name}", m.meanMs > 0.0)
        }
        println(
            String.format(
                Locale.US,
                "PERF_MOTION_TOTAL: sumMean=%.3fms, sumP95=%.3fms, sumRecomp=%.2f/frame, sumAlloc=%dB/frame (%.1fKB/frame)",
                totalMean,
                totalP95,
                totalRecomp,
                totalAlloc,
                totalAlloc / 1024.0,
            ),
        )
    }

    private fun measureTextAndCounterScene(): SceneMetrics {
        val phrasesA = arrayOf("立即同步云端照片", "正在加密传输 128 项…", "已完成备份", "准备就绪，轻点继续操作")
        val phrasesB = arrayOf("Wi-Fi 6E 已连接", "正在切换至 5G 网络…", "蜂窝移动数据在线", "弱信号自动漫游中")
        val phrasesC = arrayOf("编辑列表", "完成", "已选 14 项", "批量归档项目中")
        val flyCorpus = "流式语音转写软纸带飞入与边缘渐隐逐帧负载测试文本ABCDEFGHIJKLMNOPQRSTUVWXYZ"

        val textIdx = mutableIntStateOf(0)
        val counterA = mutableLongStateOf(128_456L)
        val counterB = mutableLongStateOf(99_998L)
        val counterC = mutableLongStateOf(-4_321L)
        val revealProgress = mutableFloatStateOf(0.15f)
        val flyText = mutableStateOf("流式语音转写")
        var recompositions = 0

        val scene = ImageComposeScene(width = 540, height = 640, density = Density(2f)) {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                val ts = MochiTheme.textStyles
                val cs = MochiTheme.colorScheme
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(cs.surface)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SideEffect { recompositions++ }
                    TextReplaceSection(
                        idxProvider = { textIdx.intValue },
                        phrasesA = phrasesA,
                        phrasesB = phrasesB,
                        phrasesC = phrasesC,
                        onRecompose = { recompositions++ },
                    )
                    CounterSection(
                        aProvider = { counterA.longValue },
                        bProvider = { counterB.longValue },
                        cProvider = { counterC.longValue },
                        onRecompose = { recompositions++ },
                    )
                    MochiBlurRevealText(
                        text = "逐字模糊揭示引擎在连续手势与波前推进期间合并清晰区间并按六档模糊桶合批渲染多行文本 Testing reveal wave batching.",
                        progress = { revealProgress.floatValue },
                        unit = MochiBlurRevealUnit.Character,
                        style = ts.body,
                        color = cs.onSurface,
                        maxLines = 3,
                    )
                    FlyInSection(
                        textProvider = { flyText.value },
                        onRecompose = { recompositions++ },
                    )
                }
            }
        }

        return runFrames(
            name = "content_text_and_counter",
            scene = scene,
            warmupFrames = 60,
            measureFrames = 300,
            readRecompositions = { recompositions },
        ) { frame ->
            if (frame % 10 == 0) {
                textIdx.intValue = (textIdx.intValue + 1) % phrasesA.size
            }
            if (frame % 5 == 0) {
                val step = (frame / 5)
                counterA.longValue += if (step % 4 == 0) -37L else 19L
                counterB.longValue = if ((step / 3) % 2 == 0) 99_997L + (step % 9) else 100_012L - (step % 15)
                counterC.longValue += if (step % 2 == 0) 143L else -89L
            }
            val wave = (frame % 120) / 60f
            revealProgress.floatValue = if (wave <= 1f) wave else 2f - wave
            if (frame % 6 == 0) {
                val len = 6 + ((frame / 6) * 2) % (flyCorpus.length - 6)
                flyText.value = flyCorpus.substring(0, len)
            }
        }
    }

    private fun measureMorphIconSymbolAndShapeScene(): SceneMetrics {
        val icons = arrayOf(buildPlayIcon(), buildPauseIcon(), buildCheckCircleIcon())
        val variableLayers = persistentListOf(buildArcLayer(0), buildArcLayer(1), buildArcLayer(2))
        val polygons = arrayOf(
            MochiExpressiveShapes.Sunny,
            MochiExpressiveShapes.Cookie9Sided,
            MochiExpressiveShapes.Heart,
            MochiExpressiveShapes.Squircle,
        )

        val iconStep = mutableIntStateOf(0)
        val drawActive = mutableStateOf(true)
        val discreteTrigger = mutableIntStateOf(0)
        val polyIdx = mutableIntStateOf(0)
        val cornerToggle = mutableStateOf(false)
        var recompositions = 0

        val scene = ImageComposeScene(width = 540, height = 560, density = Density(2f)) {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                val cs = MochiTheme.colorScheme
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(cs.surface)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    SideEffect { recompositions++ }
                    MorphIconsRow(
                        stepProvider = { iconStep.intValue },
                        drawnProvider = { drawActive.value },
                        icons = icons,
                        onRecompose = { recompositions++ },
                    )
                    SymbolsRow(
                        triggerProvider = { discreteTrigger.intValue },
                        icons = icons,
                        variableLayers = variableLayers,
                        onRecompose = { recompositions++ },
                    )
                    AnimatedShapesRow(
                        polyIdxProvider = { polyIdx.intValue },
                        cornerToggleProvider = { cornerToggle.value },
                        polygons = polygons,
                        onRecompose = { recompositions++ },
                    )
                }
            }
        }

        return runFrames(
            name = "morph_icon_symbol_and_shapes",
            scene = scene,
            warmupFrames = 60,
            measureFrames = 300,
            readRecompositions = { recompositions },
        ) { frame ->
            if (frame % 12 == 0) {
                iconStep.intValue++
            }
            if (frame % 20 == 0) {
                drawActive.value = !drawActive.value
            }
            if (frame % 18 == 0) {
                discreteTrigger.intValue++
            }
            if (frame % 15 == 0) {
                polyIdx.intValue = (polyIdx.intValue + 1) % polygons.size
                cornerToggle.value = !cornerToggle.value
            }
        }
    }

    private fun measureMetaballShadowAndG2Scene(): SceneMetrics {
        val phaseState = mutableFloatStateOf(0f)
        var recompositions = 0

        val scene = ImageComposeScene(width = 600, height = 640, density = Density(2f)) {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                val cs = MochiTheme.colorScheme
                val r0 = rememberMochiMetaballRenderer()
                val r1 = rememberMochiMetaballRenderer()
                val r2 = rememberMochiMetaballRenderer()
                val r3 = rememberMochiMetaballRenderer()
                val staticStar = remember { MochiPolygon.star(verticesPerRadius = 6) }
                val staticSuper = remember { MochiSuperellipse(5f) }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(cs.surface)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SideEffect { recompositions++ }
                    Canvas(Modifier.fillMaxWidth().height(260.dp)) {
                        val t = phaseState.floatValue
                        val u = 0.5f - 0.5f * cos(2f * PI.toFloat() * t)
                        val shadow = MochiMetaballShadow.elevated(this, elevation = 0.35f + 0.65f * u, dark = false)
                        val shadowColor = Color(0xFF1A1C1E)

                        val renderers = arrayOf(r0, r1, r2, r3)
                        for (idx in 0 until 4) {
                            val ox = (idx % 2) * (size.width * 0.5f) + 12f
                            val oy = (idx / 2) * 128f + 8f
                            val btnRect = Rect(ox, oy, ox + 96f, oy + 44f)
                            val panW = 96f + 136f * u
                            val panH = 44f + 64f * u
                            val panY = oy + 40f * u
                            val panRect = Rect(ox, panY, ox + panW, panY + panH)
                            val fuse = proximityFuse(btnRect, panRect, 48f) * 34f
                            val colors = if (idx == 3) {
                                MochiMetaballColors(
                                    a = Color(0xE62563EB),
                                    b = Color(0xE6F8FAFC),
                                    shadow = shadowColor,
                                )
                            } else {
                                MochiMetaballColors(
                                    a = Color(0xFF2563EB),
                                    b = if (idx % 2 == 0) Color(0xFFF1F5F9) else Color(0xFFE0E7FF),
                                    shadow = shadowColor,
                                )
                            }
                            drawMochiMetaball(
                                renderer = renderers[idx],
                                frame = MochiMetaballFrame(
                                    a = MochiBlob(btnRect, 22f),
                                    b = MochiBlob(panRect, 22f + 14f * u),
                                    fuse = fuse,
                                    blend = u,
                                    merge = if (idx == 1) u * 0.5f else 0f,
                                ),
                                colors = colors,
                                shadow = shadow,
                            )
                        }
                    }

                    MochiConcentricContainer(corner = 28.dp, padding = 8.dp) {
                        SideEffect { recompositions++ }
                        val innerShape = MochiConcentric.shape()
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            repeat(2) { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    repeat(4) { col ->
                                        val idx = row * 4 + col
                                        val cardShape = when (idx % 3) {
                                            0 -> innerShape
                                            1 -> staticSuper
                                            else -> staticStar
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(78.dp)
                                                .drawBehind {
                                                    val p = phaseState.floatValue
                                                    val elev = 0.25f + 0.75f * (0.5f + 0.5f * sin(2f * PI.toFloat() * p + idx))
                                                    drawMochiShadow(
                                                        rect = Rect(0f, 0f, size.width, size.height),
                                                        cornerRadius = 20.dp.toPx(),
                                                        shadow = MochiMetaballShadow.elevated(this, elev, dark = false),
                                                        color = Color(0xFF1A1C1E),
                                                    )
                                                }
                                                .clip(cardShape)
                                                .background(Color.White, cardShape)
                                                .mochiBorder(1.dp, Color(0x22000000), cardShape),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        return runFrames(
            name = "metaball_shadow_and_g2_path",
            scene = scene,
            warmupFrames = 60,
            measureFrames = 300,
            readRecompositions = { recompositions },
        ) { frame ->
            phaseState.floatValue = (frame % 120) / 120f
        }
    }

    private fun measurePressDeformGlowAndElasticScene(): SceneMetrics {
        val pointerState = mutableStateOf<Offset?>(null)
        val jellyVelocity = mutableFloatStateOf(0f)
        var recompositions = 0

        val scene = ImageComposeScene(width = 540, height = 480, density = Density(2f)) {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                val cs = MochiTheme.colorScheme
                val rubberState = rememberMochiRubberBandState(
                    pointer = { pointerState.value },
                    bounds = { Rect(40f, 40f, 500f, 220f) },
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(cs.surface)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    SideEffect { recompositions++ }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .mochiRubberBand(rubberState)
                            .mochiJelly(velocity = { jellyVelocity.floatValue }),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        repeat(3) { idx ->
                            InteractiveGlowButton(
                                label = "弹性按钮 #$idx",
                                bounded = idx != 0,
                                onRecompose = { recompositions++ },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        repeat(3) { idx ->
                            InteractiveGlowButton(
                                label = "高光卡片 #${idx + 3}",
                                bounded = true,
                                onRecompose = { recompositions++ },
                            )
                        }
                    }
                }
            }
        }

        var clock = 0L
        return runFramesCustomClock(
            name = "press_deform_glow_and_elastic",
            scene = scene,
            warmupFrames = 60,
            measureFrames = 300,
            readRecompositions = { recompositions },
        ) { frame ->
            clock += 16_666_667L
            val step = frame % 30
            val targetIdx = (frame / 30) % 3
            val baseX = 95f + targetIdx * 165f
            val baseY = if ((frame / 30) % 2 == 0) 80f else 220f
            val timeMs = clock / 1_000_000L
            when {
                step == 0 -> {
                    val pos = Offset(baseX, baseY)
                    pointerState.value = pos
                    jellyVelocity.floatValue = 1.8f
                    scene.sendPointerEvent(PointerEventType.Press, position = pos, timeMillis = timeMs, type = PointerType.Touch)
                }

                step in 1..18 -> {
                    val pos = Offset(baseX + step * 3.5f, baseY + step * 2.2f)
                    pointerState.value = pos
                    jellyVelocity.floatValue = (10 - step) * 0.35f
                    scene.sendPointerEvent(PointerEventType.Move, position = pos, timeMillis = timeMs, type = PointerType.Touch)
                }

                step == 19 -> {
                    val pos = Offset(baseX + 63f, baseY + 40f)
                    pointerState.value = null
                    jellyVelocity.floatValue = -2.1f
                    scene.sendPointerEvent(PointerEventType.Release, position = pos, timeMillis = timeMs, type = PointerType.Touch)
                }

                else -> {
                    jellyVelocity.floatValue *= 0.72f
                }
            }
            clock
        }
    }

    private fun runFrames(
        name: String,
        scene: ImageComposeScene,
        warmupFrames: Int,
        measureFrames: Int,
        readRecompositions: () -> Int,
        advanceState: (frame: Int) -> Unit,
    ): SceneMetrics {
        var clock = 0L
        return runFramesCustomClock(
            name = name,
            scene = scene,
            warmupFrames = warmupFrames,
            measureFrames = measureFrames,
            readRecompositions = readRecompositions,
        ) { frame ->
            advanceState(frame)
            clock += 16_666_667L
            clock
        }
    }

    private fun runFramesCustomClock(
        name: String,
        scene: ImageComposeScene,
        warmupFrames: Int,
        measureFrames: Int,
        readRecompositions: () -> Int,
        advanceAndGetClock: (frame: Int) -> Long,
    ): SceneMetrics {
        try {
            Snapshot.sendApplyNotifications()
            scene.render(0L).close()

            for (i in 0 until warmupFrames) {
                val now = advanceAndGetClock(i)
                Snapshot.sendApplyNotifications()
                scene.render(now).close()
            }

            val samplesNs = LongArray(measureFrames)
            val recompBefore = readRecompositions()
            val allocBefore = allocatedBytesNow()

            for (i in 0 until measureFrames) {
                val frameIdx = warmupFrames + i
                val t0 = System.nanoTime()
                val now = advanceAndGetClock(frameIdx)
                Snapshot.sendApplyNotifications()
                scene.render(now).close()
                samplesNs[i] = System.nanoTime() - t0
            }

            val totalAlloc = (allocatedBytesNow() - allocBefore).coerceAtLeast(0L)
            val totalRecomp = (readRecompositions() - recompBefore).coerceAtLeast(0)
            val sorted = samplesNs.sortedArray()
            val meanMs = samplesNs.average() / 1_000_000.0
            val p50Ms = sorted[sorted.size / 2] / 1_000_000.0
            val p95Ms = sorted[(sorted.size * 95) / 100] / 1_000_000.0
            val recompPerFrame = totalRecomp.toDouble() / measureFrames
            val allocPerFrame = totalAlloc / measureFrames

            println(
                String.format(
                    Locale.US,
                    "PERF_MOTION [%s]: frames=%d, mean=%.3fms, p50=%.3fms, p95=%.3fms, recomp=%.2f/frame (total=%d), alloc=%dB/frame (%.1fKB/frame)",
                    name,
                    measureFrames,
                    meanMs,
                    p50Ms,
                    p95Ms,
                    recompPerFrame,
                    totalRecomp,
                    allocPerFrame,
                    allocPerFrame / 1024.0,
                ),
            )
            return SceneMetrics(
                name = name,
                frames = measureFrames,
                meanMs = meanMs,
                p50Ms = p50Ms,
                p95Ms = p95Ms,
                recompositionsPerFrame = recompPerFrame,
                allocatedBytesPerFrame = allocPerFrame,
            )
        } finally {
            scene.close()
        }
    }
}

@Composable
private fun TextReplaceSection(
    idxProvider: () -> Int,
    phrasesA: Array<String>,
    phrasesB: Array<String>,
    phrasesC: Array<String>,
    onRecompose: () -> Unit,
) {
    SideEffect(onRecompose)
    val idx = idxProvider()
    val ts = MochiTheme.textStyles
    val cs = MochiTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MochiBlurText(
            text = phrasesA[idx],
            style = ts.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = cs.onSurface,
            transition = MochiBlurTransitions.Replace,
        )
        MochiBlurText(
            text = phrasesB[idx],
            style = ts.body,
            color = cs.onSurfaceVariant,
            transition = MochiBlurTransitions.Subtle,
        )
        MochiBlurCrossfade(
            targetState = phrasesC[idx],
            transition = MochiBlurTransitions.Appear,
        ) { label ->
            SideEffect(onRecompose)
            Text(label, style = ts.footnote, color = cs.primary)
        }
    }
}

@Composable
private fun CounterSection(aProvider: () -> Long, bProvider: () -> Long, cProvider: () -> Long, onRecompose: () -> Unit) {
    SideEffect(onRecompose)
    val ts = MochiTheme.textStyles
    val cs = MochiTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        MochiCounterText(
            value = aProvider(),
            style = ts.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = cs.onSurface,
            format = { "¥%,d".format(Locale.US, it) },
        )
        MochiCounterText(
            value = bProvider(),
            style = ts.titleMedium,
            color = cs.primary,
            format = { "%,d".format(Locale.US, it) },
        )
        MochiCounterText(
            value = cProvider(),
            style = ts.body,
            color = cs.onSurfaceVariant,
        )
    }
}

@Composable
private fun FlyInSection(textProvider: () -> String, onRecompose: () -> Unit) {
    SideEffect(onRecompose)
    Box(Modifier.fillMaxWidth().height(32.dp)) {
        MochiFlyInText(
            text = textProvider(),
            style = MochiTheme.textStyles.body,
            color = MochiTheme.colorScheme.onSurface,
            motionBlur = true,
        )
    }
}

@Composable
private fun MorphIconsRow(stepProvider: () -> Int, drawnProvider: () -> Boolean, icons: Array<ImageVector>, onRecompose: () -> Unit) {
    SideEffect(onRecompose)
    val step = stepProvider()
    val drawn = drawnProvider()
    val cs = MochiTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(6) { idx ->
            val icon = if (idx < 3) {
                // 前 3 个在两个图标间高频往返
                icons[(step + idx) % 2]
            } else {
                // 后 3 个在三个图标间循环切换
                icons[(step + idx) % icons.size]
            }
            MochiMorphIcon(icon = icon, tint = cs.primary, size = 28.dp)
        }
        MochiDrawIcon(icon = icons[2], drawn = drawn, tint = cs.onSurface, size = 28.dp)
        MochiDrawIcon(icon = icons[0], drawn = !drawn, tint = cs.secondary, size = 28.dp)
    }
}

@Composable
private fun SymbolsRow(
    triggerProvider: () -> Int,
    icons: Array<ImageVector>,
    variableLayers: kotlinx.collections.immutable.ImmutableList<ImageVector>,
    onRecompose: () -> Unit,
) {
    SideEffect(onRecompose)
    val trig = triggerProvider()
    val cs = MochiTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        MochiSymbol(
            imageVector = icons[trig % 2],
            contentDescription = "播放",
            tint = cs.primary,
            modifier = Modifier.mochiSymbolEffect(MochiSymbolEffect.Bounce(), trigger = trig),
        )
        MochiSymbol(
            imageVector = icons[(trig + 1) % icons.size],
            contentDescription = "通知",
            tint = cs.onSurface,
            modifier = Modifier.mochiSymbolEffect(MochiSymbolEffect.Wiggle(), trigger = trig),
        )
        MochiSymbol(
            imageVector = icons[2],
            contentDescription = "同步",
            tint = cs.secondary,
            modifier = Modifier.mochiSymbolEffect(MochiSymbolEffect.Rotate(), isActive = true),
        )
        MochiSymbol(
            imageVector = icons[0],
            contentDescription = "呼吸",
            tint = cs.tertiary,
            modifier = Modifier.mochiSymbolEffect(MochiSymbolEffect.Breathe(pulse = true), isActive = true),
        )
        MochiVariableColorSymbol(
            layers = variableLayers,
            contentDescription = "信号",
            tint = cs.primary,
            isActive = true,
        )
        MochiVariableColorSymbol(
            layers = variableLayers,
            contentDescription = null,
            tint = cs.onSurface,
            trigger = trig,
        )
    }
}

@Composable
private fun AnimatedShapesRow(
    polyIdxProvider: () -> Int,
    cornerToggleProvider: () -> Boolean,
    polygons: Array<MochiPolygon>,
    onRecompose: () -> Unit,
) {
    SideEffect(onRecompose)
    val pIdx = polyIdxProvider()
    val toggled = cornerToggleProvider()
    val cs = MochiTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        val morphA = rememberMochiMorphShape(polygons[pIdx], rotationDegrees = pIdx * 15f)
        val morphB = rememberMochiMorphShape(polygons[(pIdx + 2) % polygons.size], aspectFit = true)
        val cornerA = rememberMochiAnimatedCornerShape(
            topLeft = if (toggled) 24.dp else 8.dp,
            topRight = if (toggled) 8.dp else 28.dp,
            bottomRight = if (toggled) 28.dp else 8.dp,
            bottomLeft = if (toggled) 8.dp else 24.dp,
        )
        val cornerB = rememberMochiAnimatedCornerShape(radius = if (toggled) 28.dp else 10.dp)
        val shapes = arrayOf(morphA, morphB, cornerA, cornerB, MochiCapsule, MochiRoundedRectangle(18.dp))
        for (s in shapes) {
            Box(
                Modifier
                    .size(56.dp)
                    .clip(s)
                    .background(cs.primaryContainer, s)
                    .mochiBorder(1.5.dp, cs.primary, s),
            )
        }
    }
}

@Composable
private fun InteractiveGlowButton(label: String, bounded: Boolean, onRecompose: () -> Unit) {
    SideEffect(onRecompose)
    val shape = remember { MochiRoundedRectangle(18.dp) }
    val glowState = rememberMochiGlowState(MochiGlowDefaults.spec())
    val interactionSource = remember { MutableInteractionSource() }
    val indication = mochiPressIndication(shape = shape)
    val deformMod = if (bounded) {
        Modifier.mochiBoundedPressDeform(
            scale = 0.95f,
            follow = 4.dp,
            extraScale = { 1f },
            bounds = { Rect(-12f, -12f, 260f, 120f) },
        )
    } else {
        Modifier.mochiPressDeform()
    }
    Box(
        modifier = Modifier
            .width(150.dp)
            .height(64.dp)
            .then(deformMod)
            .mochiPressGlow(glowState, shape)
            .clip(shape)
            .background(MochiTheme.colorScheme.surfaceContainerHigh, shape)
            .clickable(interactionSource = interactionSource, indication = indication, onClick = {})
            .mochiBorder(1.dp, Color(0x22000000), shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MochiTheme.textStyles.body, color = MochiTheme.colorScheme.onSurface)
    }
}

private fun buildPlayIcon(): ImageVector = ImageVector.Builder(
    name = "PerfPlay",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    path(fill = SolidColor(Color.Black)) {
        moveTo(7f, 5f)
        lineTo(19f, 12f)
        lineTo(7f, 19f)
        close()
    }
    path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ) {
        moveTo(4f, 4f)
        lineTo(20f, 4f)
        lineTo(20f, 20f)
        lineTo(4f, 20f)
        close()
    }
}.build()

private fun buildPauseIcon(): ImageVector = ImageVector.Builder(
    name = "PerfPause",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    path(fill = SolidColor(Color.Black)) {
        moveTo(6.5f, 5f)
        lineTo(10.5f, 5f)
        lineTo(10.5f, 19f)
        lineTo(6.5f, 19f)
        close()
    }
    path(fill = SolidColor(Color.Black)) {
        moveTo(13.5f, 5f)
        lineTo(17.5f, 5f)
        lineTo(17.5f, 19f)
        lineTo(13.5f, 19f)
        close()
    }
    path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ) {
        moveTo(3.5f, 12f)
        curveTo(3.5f, 7.3f, 7.3f, 3.5f, 12f, 3.5f)
        curveTo(16.7f, 3.5f, 20.5f, 7.3f, 20.5f, 12f)
        curveTo(20.5f, 16.7f, 16.7f, 20.5f, 12f, 20.5f)
        curveTo(7.3f, 20.5f, 3.5f, 16.7f, 3.5f, 12f)
        close()
    }
}.build()

private fun buildCheckCircleIcon(): ImageVector = ImageVector.Builder(
    name = "PerfCheck",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2.2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ) {
        moveTo(7f, 12.5f)
        lineTo(10.5f, 16f)
        lineTo(17.5f, 8.5f)
    }
    path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ) {
        moveTo(3f, 12f)
        curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f)
        curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f)
        curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
        curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f)
        close()
    }
}.build()

private fun buildArcLayer(index: Int): ImageVector = ImageVector.Builder(
    name = "PerfArc$index",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply {
    val r = 4f + index * 4.5f
    path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
    ) {
        moveTo(12f - r, 18f - index * 2f)
        quadTo(12f, 18f - index * 2f - r, 12f + r, 18f - index * 2f)
    }
}.build()
