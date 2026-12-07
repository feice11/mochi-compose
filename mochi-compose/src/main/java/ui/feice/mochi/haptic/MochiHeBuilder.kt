// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.haptic

import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.json.JSONArray
import org.json.JSONObject

public class MochiHeCurveScope internal constructor(private val durationMillis: Int) {
    internal data class CurvePoint(val timeMillis: Int, val intensity: Float, val frequencyOffset: Int)

    private val rawPoints = ArrayList<CurvePoint>(8)

    public fun point(timeMillis: Int, intensity: Float, frequencyOffset: Int = 0) {
        val t = timeMillis.coerceIn(0, durationMillis)
        val i = if (intensity.isFinite()) intensity.coerceIn(0f, 1f) else 0f
        val f = frequencyOffset.coerceIn(-100, 100)
        rawPoints.add(CurvePoint(t, i, f))
    }

    // DynamicEffect C++ 解析器要求包络首末点 intensity == 0 且控制点不超过 16 个
    internal fun buildNormalized(): List<CurvePoint> {
        if (rawPoints.isEmpty()) {
            val mid = durationMillis / 2
            return listOf(
                CurvePoint(0, 0f, 0),
                CurvePoint(mid.coerceAtLeast(1), 1f, 0),
                CurvePoint(durationMillis, 0f, 0),
            )
        }
        val sorted = rawPoints.sortedBy { it.timeMillis }
        val result = ArrayList<CurvePoint>(sorted.size + 2)
        val first = sorted.first()
        result.add(CurvePoint(0, 0f, first.frequencyOffset))
        for (idx in sorted.indices) {
            val pt = sorted[idx]
            if (pt.timeMillis <= 0 || pt.timeMillis >= durationMillis) continue
            if (pt.timeMillis > result.last().timeMillis) {
                result.add(pt)
            }
        }
        val last = sorted.last()
        if (result.size == 1) {
            val mid = (durationMillis / 2).coerceAtLeast(1)
            if (mid < durationMillis) {
                val peak = sorted.maxOf { it.intensity }.let { if (it > 0f) it else 1f }
                result.add(CurvePoint(mid, peak, last.frequencyOffset))
            }
        }
        result.add(CurvePoint(durationMillis, 0f, last.frequencyOffset))
        return if (result.size <= 16) {
            result
        } else {
            val picked = ArrayList<CurvePoint>(16)
            picked.add(result.first())
            for (k in 1..14) {
                val srcIdx = ((k / 15f) * (result.size - 1)).roundToInt().coerceIn(1, result.size - 2)
                if (result[srcIdx].timeMillis > picked.last().timeMillis) {
                    picked.add(result[srcIdx])
                }
            }
            picked.add(result.last())
            picked
        }
    }
}

public class MochiHeBuilderScope internal constructor() {
    internal sealed interface HeEvent {
        val relativeTimeMillis: Int

        data class Transient(override val relativeTimeMillis: Int, val intensity: Int, val frequency: Int) : HeEvent

        data class Continuous(
            override val relativeTimeMillis: Int,
            val durationMillis: Int,
            val intensity: Int,
            val frequency: Int,
            val curve: List<MochiHeCurveScope.CurvePoint>,
        ) : HeEvent
    }

    internal val events = ArrayList<HeEvent>(4)

    public fun transient(relativeTimeMillis: Int = 0, intensity: Int = 70, frequency: Int = 55) {
        events.add(
            HeEvent.Transient(
                relativeTimeMillis = relativeTimeMillis.coerceAtLeast(0),
                intensity = intensity.coerceIn(0, 100),
                frequency = frequency.coerceIn(0, 100),
            ),
        )
    }

    public fun continuous(
        relativeTimeMillis: Int = 0,
        durationMillis: Int,
        intensity: Int = 65,
        frequency: Int = 45,
        curve: (MochiHeCurveScope.() -> Unit)? = null,
    ) {
        val dur = durationMillis.coerceIn(15, 5000)
        val scope = MochiHeCurveScope(dur)
        curve?.invoke(scope)
        events.add(
            HeEvent.Continuous(
                relativeTimeMillis = relativeTimeMillis.coerceAtLeast(0),
                durationMillis = dur,
                intensity = intensity.coerceIn(0, 100),
                frequency = frequency.coerceIn(0, 100),
                curve = scope.buildNormalized(),
            ),
        )
    }
}

public fun mochiHeEffect(description: String = "MochiHaptic", block: MochiHeBuilderScope.() -> Unit): String {
    val scope = MochiHeBuilderScope().apply(block)
    require(scope.events.isNotEmpty()) { "mochiHeEffect requires at least one transient or continuous event" }
    return MochiHeCompiler.serializeVersion1(description, scope.events)
}

internal object MochiHeCompiler {
    internal data class CompiledPrimitiveStep(val startOffsetMillis: Int, val primitiveId: Int, val scale: Float)

    internal const val PRIMITIVE_CLICK = 1
    internal const val PRIMITIVE_THUD = 2
    internal const val PRIMITIVE_QUICK_RISE = 4
    internal const val PRIMITIVE_SLOW_RISE = 5
    internal const val PRIMITIVE_QUICK_FALL = 6
    internal const val PRIMITIVE_TICK = 7
    internal const val PRIMITIVE_LOW_TICK = 8

    fun serializeVersion1(description: String, events: List<MochiHeBuilderScope.HeEvent>): String {
        val sorted = events.sortedBy { it.relativeTimeMillis }
        val sb = StringBuilder(256)
        sb.append("""{"Metadata":{"Version":1,"Created":"2026-01-01","Description":""")
        sb.append(JSONObject.quote(description))
        sb.append("""},"Pattern":[""")
        for (i in sorted.indices) {
            if (i > 0) sb.append(',')
            when (val ev = sorted[i]) {
                is MochiHeBuilderScope.HeEvent.Transient -> {
                    sb.append("""{"Event":{"Type":"transient","RelativeTime":""")
                    sb.append(ev.relativeTimeMillis)
                    sb.append(""","Parameters":{"Intensity":""")
                    sb.append(ev.intensity)
                    sb.append(""","Frequency":""")
                    sb.append(ev.frequency)
                    sb.append("""}}}""")
                }

                is MochiHeBuilderScope.HeEvent.Continuous -> {
                    sb.append("""{"Event":{"Type":"continuous","RelativeTime":""")
                    sb.append(ev.relativeTimeMillis)
                    sb.append(""","Duration":""")
                    sb.append(ev.durationMillis)
                    sb.append(""","Parameters":{"Intensity":""")
                    sb.append(ev.intensity)
                    sb.append(""","Frequency":""")
                    sb.append(ev.frequency)
                    sb.append(""","Curve":[""")
                    for (cIdx in ev.curve.indices) {
                        if (cIdx > 0) sb.append(',')
                        val cp = ev.curve[cIdx]
                        sb.append("""{"Time":""")
                        sb.append(cp.timeMillis)
                        sb.append(""","Intensity":""")
                        if (cp.intensity == 0f) {
                            sb.append('0')
                        } else {
                            sb.append(((cp.intensity * 1000f).roundToInt() / 1000f))
                        }
                        sb.append(""","Frequency":""")
                        sb.append(cp.frequencyOffset)
                        sb.append('}')
                    }
                    sb.append("""]}}}""")
                }
            }
        }
        sb.append("""]}""")
        return sb.toString()
    }

    fun parseEvents(heJson: String): List<MochiHeBuilderScope.HeEvent> = runCatching {
        val root = JSONObject(heJson)
        val out = ArrayList<MochiHeBuilderScope.HeEvent>(6)
        val v1Pattern = root.optJSONArray("Pattern")
        if (v1Pattern != null) {
            parsePatternArray(v1Pattern, baseTime = 0, out = out)
        } else {
            val patternList = root.optJSONArray("PatternList") ?: return emptyList()
            for (i in 0 until patternList.length()) {
                val entry = patternList.optJSONObject(i) ?: continue
                val absTime = entry.optInt("AbsoluteTime", 0).coerceAtLeast(0)
                val arr = entry.optJSONArray("Pattern") ?: continue
                parsePatternArray(arr, baseTime = absTime, out = out)
            }
        }
        out.sortedBy { it.relativeTimeMillis }
    }.getOrDefault(emptyList())

    private fun parsePatternArray(arr: JSONArray, baseTime: Int, out: MutableList<MochiHeBuilderScope.HeEvent>) {
        for (i in 0 until arr.length()) {
            val wrapper = arr.optJSONObject(i) ?: continue
            val ev = wrapper.optJSONObject("Event") ?: wrapper
            val type = ev.optString("Type", "")
            val relTime = baseTime + ev.optInt("RelativeTime", 0).coerceAtLeast(0)
            val params = ev.optJSONObject("Parameters") ?: continue
            val intensity = params.optInt("Intensity", 60).coerceIn(0, 100)
            val frequency = params.optInt("Frequency", 50).coerceIn(0, 100)
            when (type) {
                "transient" -> out.add(MochiHeBuilderScope.HeEvent.Transient(relTime, intensity, frequency))

                "continuous" -> {
                    val duration = ev.optInt("Duration", 30).coerceIn(15, 5000)
                    val curveArr = params.optJSONArray("Curve")
                    val scope = MochiHeCurveScope(duration)
                    if (curveArr != null) {
                        for (c in 0 until curveArr.length()) {
                            val cp = curveArr.optJSONObject(c) ?: continue
                            scope.point(
                                timeMillis = cp.optInt("Time", 0),
                                intensity = cp.optDouble("Intensity", 0.0).toFloat(),
                                frequencyOffset = cp.optInt("Frequency", 0),
                            )
                        }
                    }
                    out.add(MochiHeBuilderScope.HeEvent.Continuous(relTime, duration, intensity, frequency, scope.buildNormalized()))
                }
            }
        }
    }

    fun compileToEnvelope(heJson: String, amplitudeScale: Float = 1f, freqOffset: Int = 0): MochiHapticEffect.CustomEnvelope? {
        val events = parseEvents(heJson)
        if (events.isEmpty()) return null
        val scale = amplitudeScale.coerceIn(0.05f, 1.5f)
        val points = ArrayList<MochiEnvelopePoint>(12)
        var cursorMs = 0
        var initialSharpness = -1f

        for (ev in events) {
            if (ev.relativeTimeMillis > cursorMs) {
                val gap = ev.relativeTimeMillis - cursorMs
                val s = points.lastOrNull()?.sharpness ?: (
                    ev.let {
                        val f = when (it) {
                            is MochiHeBuilderScope.HeEvent.Transient -> it.frequency
                            is MochiHeBuilderScope.HeEvent.Continuous -> it.frequency
                        }
                        ((f + freqOffset) / 100f).coerceIn(0f, 1f)
                    }
                    )
                if (initialSharpness < 0f) initialSharpness = s
                points.add(MochiEnvelopePoint(0f, s, gap.toLong()))
                cursorMs = ev.relativeTimeMillis
            }
            when (ev) {
                is MochiHeBuilderScope.HeEvent.Transient -> {
                    val s = ((ev.frequency + freqOffset) / 100f).coerceIn(0f, 1f)
                    if (initialSharpness < 0f) initialSharpness = s
                    val peak = ((ev.intensity / 100f) * scale).coerceIn(0.05f, 1f)
                    points.add(MochiEnvelopePoint(peak, s, 10L))
                    points.add(MochiEnvelopePoint(0f, s, 10L))
                    cursorMs += 20
                }

                is MochiHeBuilderScope.HeEvent.Continuous -> {
                    val baseFreq = ev.frequency + freqOffset
                    val baseAmp = (ev.intensity / 100f) * scale
                    var prevT = 0
                    for (cp in ev.curve) {
                        val dt = cp.timeMillis - prevT
                        if (dt <= 0) {
                            if (initialSharpness < 0f) {
                                initialSharpness = ((baseFreq + cp.frequencyOffset) / 100f).coerceIn(0f, 1f)
                            }
                            continue
                        }
                        val s = ((baseFreq + cp.frequencyOffset) / 100f).coerceIn(0f, 1f)
                        if (initialSharpness < 0f) initialSharpness = s
                        val amp = (baseAmp * cp.intensity).coerceIn(0f, 1f)
                        points.add(MochiEnvelopePoint(amp, s, dt.toLong()))
                        prevT = cp.timeMillis
                    }
                    cursorMs = max(cursorMs, ev.relativeTimeMillis + ev.durationMillis)
                }
            }
        }
        if (points.isEmpty()) return null
        if (points.last().intensity != 0f) {
            points.add(MochiEnvelopePoint(0f, points.last().sharpness, 10L))
        }
        val capped = if (points.size <= 16) points else points.take(15) + MochiEnvelopePoint(0f, points.last().sharpness, 12L)
        return MochiHapticEffect.CustomEnvelope(
            initialSharpness = if (initialSharpness < 0f) 0.5f else initialSharpness,
            controlPoints = capped.toImmutableList(),
        )
    }

    fun compileToPrimitives(heJson: String, amplitudeScale: Float = 1f): ImmutableList<CompiledPrimitiveStep> {
        val events = parseEvents(heJson)
        if (events.isEmpty()) return persistentListOf()
        val steps = ArrayList<CompiledPrimitiveStep>(events.size)
        for (ev in events) {
            when (ev) {
                is MochiHeBuilderScope.HeEvent.Transient -> {
                    val prim = when {
                        ev.frequency < 34 -> PRIMITIVE_LOW_TICK
                        ev.intensity >= 72 -> PRIMITIVE_CLICK
                        else -> PRIMITIVE_TICK
                    }
                    val s = ((ev.intensity / 100f) * amplitudeScale).coerceIn(0.10f, 1.0f)
                    steps.add(CompiledPrimitiveStep(ev.relativeTimeMillis, prim, s))
                }

                is MochiHeBuilderScope.HeEvent.Continuous -> {
                    val peakIdx = ev.curve.indices.maxByOrNull { ev.curve[it].intensity } ?: 0
                    val peakTimeFrac =
                        ev.curve.getOrNull(peakIdx)?.let { it.timeMillis.toFloat() / ev.durationMillis.coerceAtLeast(1) } ?: 0.5f
                    val prim = when {
                        ev.durationMillis >= 180 && peakTimeFrac >= 0.55f -> PRIMITIVE_SLOW_RISE
                        peakTimeFrac >= 0.52f -> PRIMITIVE_QUICK_RISE
                        ev.frequency <= 28 -> PRIMITIVE_THUD
                        else -> PRIMITIVE_QUICK_FALL
                    }
                    val peakFactor = ev.curve.maxOfOrNull { it.intensity } ?: 1f
                    val s = ((ev.intensity / 100f) * peakFactor * amplitudeScale).coerceIn(0.12f, 1.0f)
                    steps.add(CompiledPrimitiveStep(ev.relativeTimeMillis, prim, s))
                }
            }
        }
        return steps.take(8).toImmutableList()
    }
}
