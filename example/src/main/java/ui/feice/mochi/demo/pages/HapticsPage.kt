// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiHoldButton
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiStepper
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.LocalDemoAppearance
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.Code
import ui.feice.mochi.demo.common.DemoIcon
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.Tag
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.theme.hapticBackendLabel
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.haptic.MochiHapticBackend
import ui.feice.mochi.haptic.MochiHapticCapabilities
import ui.feice.mochi.haptic.MochiHapticEffect
import ui.feice.mochi.haptic.MochiHapticScope
import ui.feice.mochi.haptic.MochiSoundHaptics
import ui.feice.mochi.haptic.envelopeTrace
import ui.feice.mochi.haptic.mochiHeEffect
import ui.feice.mochi.haptic.rememberMochiFeedback
import ui.feice.mochi.list.MochiListPickerRow
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListSliderRow
import ui.feice.mochi.sound.MochiSoundCue
import ui.feice.mochi.sound.MochiSoundScope
import ui.feice.mochi.sound.MochiSoundSpec
import ui.feice.mochi.sound.durationMillis
import ui.feice.mochi.sound.waveformTrace
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiHapticProfile

private val BackendOptions get() = listOf(
    tr("自动") to MochiHapticBackend.Auto,
    tr("小米高清") to MochiHapticBackend.XiaomiCrisp,
    "RichTap" to MochiHapticBackend.RichTap,
    tr("Android 16 包络") to MochiHapticBackend.Android16Envelope,
    tr("组合原语") to MochiHapticBackend.AndroidComposition,
    tr("系统视图") to MochiHapticBackend.SystemView,
)
private val BackendLabels get() = BackendOptions.map { it.first }.toImmutableList()
private val AuditionModeLabels get() = persistentListOf(tr("声震一起"), tr("仅声音"), tr("仅震动"))
private val CenterDetentList = listOf(0.5f).toImmutableList()

private enum class AuditionMode { Both, SoundOnly, HapticOnly }

@Immutable
private data class CueAuditionItem(val title: String, val subtitle: String, val cue: MochiSoundCue, val scale: Float = 1f)

private val ChoiceCues get() = listOf(
    CueAuditionItem(tr("选择变化"), tr("分段、标签、日历与色板"), MochiSoundCue.Selection),
    CueAuditionItem(tr("轻触按键"), tr("数字键盘、清除输入与移除标签"), MochiSoundCue.Light),
    CueAuditionItem(tr("普通轻点"), tr("按钮与导航行，丰富档启用"), MochiSoundCue.Tap),
    CueAuditionItem(tr("开关打开"), tr("轻触起势后清脆落锁"), MochiSoundCue.ToggleOn),
    CueAuditionItem(tr("开关关闭"), tr("先脱扣再轻柔回落"), MochiSoundCue.ToggleOff),
)

private val RatchetCues get() = listOf(
    CueAuditionItem(tr("慢拨刻度"), tr("滚筒慢拨与步进档位"), MochiSoundCue.Tick, scale = 0.92f),
    CueAuditionItem(tr("快拨刻度"), tr("滚筒飞转与索引滑选"), MochiSoundCue.Tick, scale = 0.72f),
    CueAuditionItem(tr("柔和刻度"), tr("滑块过中点与轻微拨动"), MochiSoundCue.SoftTick),
    CueAuditionItem(tr("磁吸落槽"), tr("滑块归中与面板停靠"), MochiSoundCue.Snap),
    CueAuditionItem(tr("脱离凹槽"), tr("拖离吸附点"), MochiSoundCue.PullOut),
)

private val GestureCues get() = listOf(
    CueAuditionItem(tr("越过阈值"), tr("下拉刷新与左滑触发"), MochiSoundCue.ThresholdActivate),
    CueAuditionItem(tr("退回阈值"), tr("未松手拖回取消区"), MochiSoundCue.ThresholdDeactivate),
    CueAuditionItem(tr("长按起势"), tr("呼出菜单与聚光浮起"), MochiSoundCue.Rise),
    CueAuditionItem(tr("拖拽抓起"), tr("列表长按排序浮起"), MochiSoundCue.Pickup),
    CueAuditionItem(tr("松手落定"), tr("拖拽放下与发送确认"), MochiSoundCue.Settle),
    CueAuditionItem(tr("轻触边界"), tr("慢速拖到尽头"), MochiSoundCue.Boundary, scale = 0.72f),
    CueAuditionItem(tr("撞击边界"), tr("快速甩到尽头"), MochiSoundCue.Boundary, scale = 1.12f),
    CueAuditionItem(tr("水滴粘连"), tr("液态玻璃融合"), MochiSoundCue.LiquidCoalesce, scale = 0.96f),
    CueAuditionItem(tr("水滴拉断"), tr("液态玻璃分离"), MochiSoundCue.LiquidPinchOff, scale = 0.98f),
)

private val OutcomeCues get() = listOf(
    CueAuditionItem(tr("成功"), tr("解锁通过与下载完成"), MochiSoundCue.Success),
    CueAuditionItem(tr("警告"), tr("双音下行提醒"), MochiSoundCue.Warning),
    CueAuditionItem(tr("错误"), tr("校验失败与密码输错"), MochiSoundCue.Error),
    CueAuditionItem(tr("重要操作"), tr("删除项目与危险确认"), MochiSoundCue.Destructive),
)

private val CustomDemoHeJson by lazy(LazyThreadSafetyMode.PUBLICATION) {
    mochiHeEffect("MochiCustomHeDemo") {
        continuous(relativeTimeMillis = 0, durationMillis = 36, intensity = 55, frequency = 35) {
            point(18, 0.85f, 12)
        }
        transient(relativeTimeMillis = 42, intensity = 88, frequency = 68)
        transient(relativeTimeMillis = 86, intensity = 46, frequency = 40)
    }
}

@Composable
fun HapticsPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val appearance = LocalDemoAppearance.current
    val baseSpec = MochiTheme.hapticSpec

    var localBackend by remember { mutableStateOf(appearance?.hapticBackend ?: baseSpec.backendPolicy) }
    var respectSystemHaptics by rememberSaveable { mutableStateOf(false) }
    var respectSystemSound by rememberSaveable { mutableStateOf(false) }
    var localSoundVolume by rememberSaveable { mutableFloatStateOf((appearance?.soundVolume ?: 1f).coerceIn(0f, 1f)) }
    var modeIndex by rememberSaveable { mutableIntStateOf(0) }

    val activeMode = AuditionMode.entries[modeIndex.coerceIn(0, 2)]
    val activeBackendPolicy = appearance?.hapticBackend ?: localBackend
    val soundVolume = (appearance?.soundVolume ?: localSoundVolume).coerceIn(0f, 1f)

    val pageHapticSpec = remember(baseSpec, activeBackendPolicy, respectSystemHaptics) {
        baseSpec.copy(
            profile = if (baseSpec.effectiveProfile == MochiHapticProfile.Off) MochiHapticProfile.IosLike else baseSpec.profile,
            backendPolicy = activeBackendPolicy,
            respectSystemSettings = respectSystemHaptics,
        )
    }
    val pageSoundSpec = remember(soundVolume, respectSystemSound) {
        MochiSoundSpec(
            enabled = true,
            volumeScale = soundVolume,
            respectSystemSettings = respectSystemSound,
        )
    }

    var traceTitle by remember { mutableStateOf(tr("选择变化")) }
    var activeEffect by remember { mutableStateOf<MochiHapticEffect>(MochiSoundHaptics.effectFor(MochiSoundCue.Selection)) }
    var activeSoundCue by remember { mutableStateOf<MochiSoundCue?>(MochiSoundCue.Selection) }
    var activeSoundGain by remember { mutableFloatStateOf(1f) }
    var lastPlayedMode by remember { mutableStateOf(AuditionMode.Both) }
    var triggerSerial by remember { mutableIntStateOf(0) }
    val sweep = remember { Animatable(1f) }

    val hapticTrace = remember(activeEffect, pageHapticSpec.clampedIntensity, pageHapticSpec.clampedSharpnessBias) {
        activeEffect.envelopeTrace(pageHapticSpec.clampedIntensity, pageHapticSpec.clampedSharpnessBias)
    }
    val hapticMs = remember(hapticTrace) { hapticTrace.second.sumOf { it.durationMillis }.coerceAtLeast(12L) }
    val soundBins = remember(activeSoundCue, context) {
        activeSoundCue?.waveformTrace(context, bins = 80) ?: persistentListOf()
    }
    val soundMs = remember(activeSoundCue, context) {
        activeSoundCue?.durationMillis(context) ?: 0L
    }
    val sweepDurationMs = max(hapticMs, soundMs).toInt().coerceIn(80, 900)

    LaunchedEffect(triggerSerial) {
        if (triggerSerial == 0) return@LaunchedEffect
        sweep.snapTo(0f)
        sweep.animateTo(1f, tween(durationMillis = sweepDurationMs, easing = LinearEasing))
    }

    MochiHapticScope(pageHapticSpec) {
        MochiSoundScope(pageSoundSpec) {
            val feedback = rememberMochiFeedback()
            val haptic = feedback.haptic
            val sound = feedback.sound
            val caps = haptic.capabilities

            fun playCue(item: CueAuditionItem, mode: AuditionMode) {
                val pairedEffect = MochiSoundHaptics.effectFor(item.cue, item.scale)
                traceTitle = item.title
                activeEffect = pairedEffect
                activeSoundCue = item.cue
                activeSoundGain = item.scale * soundVolume
                lastPlayedMode = mode
                triggerSerial++
                when (mode) {
                    AuditionMode.Both -> feedback.perform(item.cue, scale = item.scale)
                    AuditionMode.SoundOnly -> sound.play(item.cue, dynamicScale = item.scale)
                    AuditionMode.HapticOnly -> haptic.perform(pairedEffect)
                }
            }

            fun playRawHaptic(label: String, effect: MochiHapticEffect) {
                traceTitle = label
                activeEffect = effect
                activeSoundCue = null
                lastPlayedMode = AuditionMode.HapticOnly
                triggerSerial++
                haptic.perform(effect)
            }

            DemoPage(entry, modifier) {
                demoItem("oscilloscope") {
                    DemoSection(tr("波形预览")) {
                        val cs = MochiTheme.colorScheme
                        val ts = MochiTheme.textStyles
                        val showHapticActive = lastPlayedMode != AuditionMode.SoundOnly
                        val showSoundActive = activeSoundCue != null && lastPlayedMode != AuditionMode.HapticOnly

                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MochiBlurText(traceTitle, style = ts.titleSmall, color = cs.onSurface)
                            Tag(
                                tr("震动 ${hapticMs}ms", "Haptic ${hapticMs}ms", "Vibración ${hapticMs}ms"),
                                cs.secondaryContainer,
                                cs.onSecondaryContainer,
                            )
                        }
                        EnvelopeOscilloscope(
                            initialSharpness = hapticTrace.first,
                            points = hapticTrace.second,
                            playhead = { if (showHapticActive) sweep.value else 0f },
                            modifier = Modifier.graphicsLayer { alpha = if (showHapticActive) 1f else 0.42f },
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                if (activeSoundCue != null) tr("配套声音") else tr("纯震动效果"),
                                style = ts.footnote,
                                color = cs.onSurfaceVariant,
                            )
                            Tag(
                                if (activeSoundCue !=
                                    null
                                ) {
                                    tr("声音 ${soundMs}ms", "Sound ${soundMs}ms", "Sonido ${soundMs}ms")
                                } else {
                                    tr("无声音")
                                },
                                cs.secondaryContainer,
                                cs.onSecondaryContainer,
                            )
                        }
                        SoundWaveformOscilloscope(
                            bins = soundBins,
                            gainScale = activeSoundGain,
                            playhead = { sweep.value },
                            active = showSoundActive,
                        )
                    }
                }

                demoItem("audition-mode") {
                    DemoSection(tr("试听方式")) {
                        MochiSegmentedControl(
                            selectedIndex = modeIndex,
                            onSelect = { modeIndex = it },
                            items = AuditionModeLabels,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                demoItem("sound-settings") {
                    DemoSettingsSection(title = null) {
                        MochiListSliderRow(
                            value = soundVolume,
                            onValueChange = { v ->
                                val clamped = v.coerceIn(0f, 1f)
                                localSoundVolume = clamped
                                if (appearance != null) appearance.soundVolume = clamped
                            },
                            title = tr("音效音量"),
                            valueText = "${(soundVolume * 100f).roundToInt()}%",
                        )
                        MochiListRow(
                            tr("跟随系统提示音与静音"),
                            subtitle = tr("关闭时系统静音也可在当前页试听"),
                            trailing = { MochiSwitch(respectSystemSound, { respectSystemSound = it }) },
                        )
                    }
                }

                demoItem("catalog-choice") {
                    CueAuditionSection(tr("选择与开关"), ChoiceCues, activeMode, ::playCue)
                }

                demoItem("catalog-ratchet") {
                    CueAuditionSection(tr("刻度与吸附"), RatchetCues, activeMode, ::playCue)
                }

                demoItem("catalog-gesture") {
                    CueAuditionSection(tr("手势与张力"), GestureCues, activeMode, ::playCue)
                }

                demoItem("catalog-outcome") {
                    CueAuditionSection(tr("结果与警示"), OutcomeCues, activeMode, ::playCue)
                }

                demoItem("telemetry") {
                    ActuatorTelemetrySection(
                        caps = caps,
                        selectedPolicy = activeBackendPolicy,
                        onSelectPolicy = { next ->
                            localBackend = next
                            if (appearance != null) appearance.hapticBackend = next
                        },
                        respectSystemSettings = respectSystemHaptics,
                        onRespectSystemSettingsChange = { respectSystemHaptics = it },
                    )
                }

                demoItem("liquid-stage") {
                    DemoSection(
                        tr("粘连与拉断"),
                        footer = tr("把水滴拖向胶囊连上，再慢慢拉开。"),
                    ) {
                        LiquidTensionStage(
                            onCoalesce = { u ->
                                val scale = (0.70f + 0.45f * u).coerceIn(0.70f, 1.15f)
                                traceTitle = tr("水滴粘连")
                                activeEffect = MochiSoundHaptics.effectFor(MochiSoundCue.LiquidCoalesce, scale)
                                activeSoundCue = MochiSoundCue.LiquidCoalesce
                                activeSoundGain = soundVolume * scale
                                lastPlayedMode = AuditionMode.Both
                                triggerSerial++
                            },
                            onPinchOff = { u ->
                                val scale = (0.72f + 0.45f * u).coerceIn(0.72f, 1.17f)
                                traceTitle = tr("水滴拉断")
                                activeEffect = MochiSoundHaptics.effectFor(MochiSoundCue.LiquidPinchOff, scale)
                                activeSoundCue = MochiSoundCue.LiquidPinchOff
                                activeSoundGain = soundVolume * scale
                                lastPlayedMode = AuditionMode.Both
                                triggerSerial++
                            },
                            onStretch = { t ->
                                traceTitle = tr("颈部拉伸")
                                if (t < 0.22f) {
                                    activeEffect = MochiSoundHaptics.effectFor(MochiSoundCue.SoftTick, 0.72f)
                                    activeSoundCue = MochiSoundCue.SoftTick
                                } else {
                                    activeEffect = MochiSoundHaptics.effectFor(MochiSoundCue.Tick, 0.70f + 0.30f * t)
                                    activeSoundCue = MochiSoundCue.Tick
                                }
                                activeSoundGain = soundVolume * 0.7f
                                lastPlayedMode = AuditionMode.Both
                                triggerSerial++
                            },
                        )
                    }
                }

                demoItem("texture-stage") {
                    DemoSection(
                        tr("连续纹理"),
                        footer = tr("按住左右滑动，越往右越清脆，越快越强。"),
                    ) {
                        ContinuousTexturePad(haptic = haptic)
                    }
                }

                demoItem("controls-stage") {
                    var magnetVal by remember { mutableFloatStateOf(0.5f) }
                    var stepVal by remember { mutableIntStateOf(5) }
                    var toggled by remember { mutableStateOf(true) }
                    DemoSettingsSection(tr("常用控件")) {
                        MochiListRow(
                            tr("开关"),
                            subtitle = tr("打开与关闭各有独立声震"),
                            trailing = { MochiSwitch(toggled, { toggled = it }) },
                        )
                        MochiListSliderRow(
                            value = magnetVal,
                            onValueChange = { magnetVal = it },
                            title = tr("居中吸附"),
                            valueText = "${((magnetVal - 0.5f) * 200f).toInt()}%",
                            origin = 0.5f,
                            detents = CenterDetentList,
                        )
                        MochiListRow(
                            tr("步进器"),
                            subtitle = tr("按住连续加减，到头止挡"),
                            trailing = { MochiStepper(stepVal, { stepVal = it }, range = 0..10) },
                        )
                    }
                }

                demoItem("hold-stage") {
                    DemoSection(tr("长按蓄力")) {
                        MochiHoldButton(
                            onConfirm = {
                                traceTitle = tr("成功")
                                activeEffect = MochiSoundHaptics.effectFor(MochiSoundCue.Success)
                                activeSoundCue = MochiSoundCue.Success
                                activeSoundGain = soundVolume
                                lastPlayedMode = AuditionMode.Both
                                triggerSerial++
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(tr("按住确认"))
                        }
                    }
                }

                demoItem("catalog-advanced") {
                    MochiListSection(header = tr("纯震动波形")) {
                        MochiListRow(
                            tr("细微纹理"),
                            subtitle = tr("无刻度滑块慢速微调"),
                            onClick = { playRawHaptic(tr("细微纹理"), MochiHapticEffect.MicroTick) },
                        )
                        MochiListRow(
                            tr("越界回弹"),
                            subtitle = tr("高速滚到顶底时的缓冲震动"),
                            onClick = { playRawHaptic(tr("越界回弹"), MochiHapticEffect.OverscrollBounce(0.75f)) },
                        )
                        MochiListRow(
                            tr("心跳脉冲"),
                            subtitle = tr("一重一轻双拍律动"),
                            onClick = { playRawHaptic(tr("心跳脉冲"), MochiHapticEffect.Heartbeat) },
                        )
                        MochiListRow(
                            tr("自定义包络"),
                            subtitle = tr("瞬态与连续包络组合示例"),
                            onClick = { playRawHaptic(tr("自定义包络"), MochiHapticEffect.CustomHe(CustomDemoHeJson)) },
                        )
                    }
                }

                demoItem("usage-code") {
                    DemoSection(tr("用法")) {
                        Code(
                            "val feedback = MochiTheme.feedback\nfeedback.perform(MochiSoundCue.Selection)\nfeedback.toggle(checked)\nfeedback.wheelTick(itemsPerSec = 18f)",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CueAuditionSection(
    header: String,
    items: List<CueAuditionItem>,
    activeMode: AuditionMode,
    onPlay: (CueAuditionItem, AuditionMode) -> Unit,
) {
    MochiListSection(header = header) {
        for (item in items) {
            MochiListRow(
                title = item.title,
                subtitle = item.subtitle,
                onClick = { onPlay(item, activeMode) },
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        SoloChipButton(
                            icon = DemoIcons.VOLUME_HIGH,
                            description = tr("仅声音：${item.title}", "Sound only: ${item.title}", "Solo sonido: ${item.title}"),
                            onClick = { onPlay(item, AuditionMode.SoundOnly) },
                        )
                        SoloChipButton(
                            icon = DemoIcons.HAPTICS,
                            description = tr("仅震动：${item.title}", "Haptics only: ${item.title}", "Solo vibración: ${item.title}"),
                            onClick = { onPlay(item, AuditionMode.HapticOnly) },
                        )
                    }
                },
            )
        }
    }
}

@Composable
private fun SoloChipButton(icon: DemoIcon, description: String, onClick: () -> Unit) {
    val cs = MochiTheme.colorScheme
    Box(
        Modifier
            .size(32.dp)
            .mochiPressDeform()
            .clip(CircleShape)
            .background(MochiDefaults.fill(), CircleShape)
            .semantics {
                role = Role.Button
                contentDescription = description
            }
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(icon, cs.onSurfaceVariant, size = 16)
    }
}

@Composable
private fun ActuatorTelemetrySection(
    caps: MochiHapticCapabilities,
    selectedPolicy: MochiHapticBackend,
    onSelectPolicy: (MochiHapticBackend) -> Unit,
    respectSystemSettings: Boolean,
    onRespectSystemSettingsChange: (Boolean) -> Unit,
) {
    val primitiveCount = Integer.bitCount(caps.supportedPrimitivesMask)
    val channelsSummary = buildList {
        if (caps.supportsXiaomiCrisp) add(tr("小米高清"))
        if (caps.supportsRichTap) add("RichTap")
        if (caps.supportsAndroid16Envelope) add(tr("Android 16 包络"))
        if (caps.supportsComposition) {
            add(
                tr("组合原语 ($primitiveCount/8)", "Composition Primitives ($primitiveCount/8)", "Primitivas compuestas ($primitiveCount/8)"),
            )
        }
        if (isEmpty()) add(tr("系统视图"))
    }.joinToString("、")

    DemoSettingsSection(
        tr("本机马达"),
        footer = tr("可用通道：$channelsSummary。", "Available channels: $channelsSummary.", "Canales disponibles: $channelsSummary."),
    ) {
        MochiListRow(
            tr("当前通道"),
            value = hapticBackendLabel(caps.activeBackend),
        )
        MochiListRow(
            tr("马达类型"),
            value = when {
                caps.hasLinearActuator -> tr("线性马达")
                caps.hasVibrator -> tr("普通马达")
                else -> tr("无")
            },
        )
        if (caps.resonantFrequencyHz.isFinite()) {
            val qText = if (caps.qFactor.isFinite()) " (Q=%.1f)".format(Locale.US, caps.qFactor) else ""
            MochiListRow(
                tr("谐振频率"),
                value = "%.0f Hz%s".format(Locale.US, caps.resonantFrequencyHz, qText),
            )
        }
        if (caps.minFrequencyHz.isFinite() && caps.maxFrequencyHz.isFinite()) {
            val gsText = if (caps.maxAccelerationGs.isFinite()) {
                "%.0f–%.0f Hz (%.1fG)".format(Locale.US, caps.minFrequencyHz, caps.maxFrequencyHz, caps.maxAccelerationGs)
            } else {
                "%.0f–%.0f Hz".format(Locale.US, caps.minFrequencyHz, caps.maxFrequencyHz)
            }
            MochiListRow(tr("频率范围"), value = gsText)
        }
        MochiListPickerRow(
            tr("驱动通道"),
            BackendLabels,
            BackendOptions.indexOfFirst { it.second == selectedPolicy }.coerceAtLeast(0),
            onSelect = { idx -> onSelectPolicy(BackendOptions[idx].second) },
        )
        MochiListRow(
            tr("跟随系统触感开关"),
            subtitle = tr("关闭时系统关了触感也可在当前页试听"),
            trailing = { MochiSwitch(respectSystemSettings, onRespectSystemSettingsChange) },
        )
    }
}
