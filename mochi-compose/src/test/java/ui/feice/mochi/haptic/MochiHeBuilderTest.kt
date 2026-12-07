// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.haptic

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MochiHeBuilderTest {

    @Test
    fun mochiHeEffectGeneratesValidVersion1TransientAndNormalizedContinuous() {
        val json = mochiHeEffect("TestPattern") {
            transient(relativeTimeMillis = 125, intensity = 80, frequency = 60)
            continuous(relativeTimeMillis = 0, durationMillis = 120, intensity = 75, frequency = 42) {
                point(timeMillis = 40, intensity = 0.85f, frequencyOffset = 12)
                point(timeMillis = 90, intensity = 0.45f, frequencyOffset = -8)
            }
        }

        val root = JSONObject(json)
        val metadata = root.getJSONObject("Metadata")
        assertEquals(1, metadata.getInt("Version"))
        assertEquals("TestPattern", metadata.getString("Description"))

        val pattern = root.getJSONArray("Pattern")
        assertEquals(2, pattern.length())

        // Events are sorted by RelativeTime: continuous (0ms) comes before transient (125ms)
        val contEvent = pattern.getJSONObject(0).getJSONObject("Event")
        assertEquals("continuous", contEvent.getString("Type"))
        assertEquals(0, contEvent.getInt("RelativeTime"))
        assertEquals(120, contEvent.getInt("Duration"))
        val contParams = contEvent.getJSONObject("Parameters")
        assertEquals(75, contParams.getInt("Intensity"))
        assertEquals(42, contParams.getInt("Frequency"))

        val curve = contParams.getJSONArray("Curve")
        assertEquals(4, curve.length())
        val firstPt = curve.getJSONObject(0)
        assertEquals(0, firstPt.getInt("Time"))
        assertEquals(0.0, firstPt.getDouble("Intensity"), 1e-4)

        val lastPt = curve.getJSONObject(curve.length() - 1)
        assertEquals(120, lastPt.getInt("Time"))
        assertEquals(0.0, lastPt.getDouble("Intensity"), 1e-4)

        // Transient event must NOT contain Duration or Curve fields
        val transEvent = pattern.getJSONObject(1).getJSONObject("Event")
        assertEquals("transient", transEvent.getString("Type"))
        assertEquals(125, transEvent.getInt("RelativeTime"))
        assertFalse(transEvent.has("Duration"))
        val transParams = transEvent.getJSONObject("Parameters")
        assertEquals(80, transParams.getInt("Intensity"))
        assertEquals(60, transParams.getInt("Frequency"))
        assertFalse(transParams.has("Curve"))
    }

    @Test
    fun continuousCurveCapsControlPointsAt16AndForcesZeroEndpoints() {
        val json = mochiHeEffect("DenseCurve") {
            continuous(relativeTimeMillis = 0, durationMillis = 400, intensity = 90, frequency = 50) {
                // Non-zero boundary inputs and > 16 interior points
                point(timeMillis = 0, intensity = 0.9f, frequencyOffset = 5)
                for (step in 1..24) {
                    point(timeMillis = step * 15, intensity = (step / 25f).coerceIn(0.1f, 1f), frequencyOffset = step - 12)
                }
                point(timeMillis = 400, intensity = 0.8f, frequencyOffset = -5)
            }
        }

        val curve = JSONObject(json)
            .getJSONArray("Pattern")
            .getJSONObject(0)
            .getJSONObject("Event")
            .getJSONObject("Parameters")
            .getJSONArray("Curve")

        assertTrue("Curve point count must be <= 16, got ${curve.length()}", curve.length() in 3..16)
        assertEquals(0, curve.getJSONObject(0).getInt("Time"))
        assertEquals(0.0, curve.getJSONObject(0).getDouble("Intensity"), 1e-4)
        assertEquals(400, curve.getJSONObject(curve.length() - 1).getInt("Time"))
        assertEquals(0.0, curve.getJSONObject(curve.length() - 1).getDouble("Intensity"), 1e-4)

        var prevTime = -1
        for (i in 0 until curve.length()) {
            val t = curve.getJSONObject(i).getInt("Time")
            assertTrue("Control point times must strictly increase", t > prevTime)
            prevTime = t
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun emptyMochiHeEffectThrowsIllegalArgumentException() {
        mochiHeEffect("Empty") {
            // No events added
        }
    }

    @Test
    fun parseEventsSupportsVersion1AndVersion2WithAbsoluteTime() {
        val v1Json = mochiHeEffect("V1") {
            transient(relativeTimeMillis = 10, intensity = 55, frequency = 40)
            continuous(relativeTimeMillis = 45, durationMillis = 60, intensity = 70, frequency = 50) {
                point(timeMillis = 25, intensity = 0.9f, frequencyOffset = 6)
            }
        }
        val v1Events = MochiHeCompiler.parseEvents(v1Json)
        assertEquals(2, v1Events.size)
        val v1First = v1Events[0] as MochiHeBuilderScope.HeEvent.Transient
        assertEquals(10, v1First.relativeTimeMillis)
        assertEquals(55, v1First.intensity)
        assertEquals(40, v1First.frequency)
        val v1Second = v1Events[1] as MochiHeBuilderScope.HeEvent.Continuous
        assertEquals(45, v1Second.relativeTimeMillis)
        assertEquals(60, v1Second.durationMillis)

        val v2Json = """
            {
              "Metadata": { "Version": 2 },
              "PatternList": [
                {
                  "AbsoluteTime": 120,
                  "Pattern": [
                    {
                      "Event": {
                        "Type": "transient",
                        "RelativeTime": 15,
                        "Parameters": { "Intensity": 88, "Frequency": 72 }
                      }
                    }
                  ]
                },
                {
                  "AbsoluteTime": 30,
                  "Pattern": [
                    {
                      "Event": {
                        "Type": "continuous",
                        "RelativeTime": 10,
                        "Duration": 50,
                        "Parameters": {
                          "Intensity": 64,
                          "Frequency": 35,
                          "Curve": [
                            { "Time": 0, "Intensity": 0.0, "Frequency": 0 },
                            { "Time": 25, "Intensity": 0.8, "Frequency": 10 },
                            { "Time": 50, "Intensity": 0.0, "Frequency": 0 }
                          ]
                        }
                      }
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val v2Events = MochiHeCompiler.parseEvents(v2Json)
        assertEquals(2, v2Events.size)
        // Sorted by resolved relativeTimeMillis: 30 + 10 = 40ms first, 120 + 15 = 135ms second
        val firstV2 = v2Events[0] as MochiHeBuilderScope.HeEvent.Continuous
        assertEquals(40, firstV2.relativeTimeMillis)
        assertEquals(50, firstV2.durationMillis)
        assertEquals(64, firstV2.intensity)

        val secondV2 = v2Events[1] as MochiHeBuilderScope.HeEvent.Transient
        assertEquals(135, secondV2.relativeTimeMillis)
        assertEquals(88, secondV2.intensity)
        assertEquals(72, secondV2.frequency)

        assertTrue(MochiHeCompiler.parseEvents("{not-valid-json").isEmpty())
    }

    @Test
    fun compileToEnvelopeAndPrimitivesMapTransientsAndEndAtZero() {
        val heJson = mochiHeEffect("TranspilerCheck") {
            transient(relativeTimeMillis = 0, intensity = 45, frequency = 24) // freq < 34 -> LOW_TICK
            transient(relativeTimeMillis = 40, intensity = 55, frequency = 55) // mid intensity & freq >= 34 -> TICK
            transient(relativeTimeMillis = 90, intensity = 85, frequency = 65) // intensity >= 72 & freq >= 34 -> CLICK
        }

        val envelope = MochiHeCompiler.compileToEnvelope(heJson, amplitudeScale = 1.0f, freqOffset = 0)
        assertNotNull(envelope)
        requireNotNull(envelope)
        assertTrue(envelope.initialSharpness in 0f..1f)
        assertTrue(envelope.controlPoints.isNotEmpty())
        assertEquals(0f, envelope.controlPoints.last().intensity, 0f)
        assertTrue(envelope.controlPoints.all { it.durationMillis > 0L })

        val primitives = MochiHeCompiler.compileToPrimitives(heJson, amplitudeScale = 1.0f)
        assertEquals(3, primitives.size)
        assertEquals(MochiHeCompiler.PRIMITIVE_LOW_TICK, primitives[0].primitiveId)
        assertEquals(0, primitives[0].startOffsetMillis)
        assertEquals(MochiHeCompiler.PRIMITIVE_TICK, primitives[1].primitiveId)
        assertEquals(40, primitives[1].startOffsetMillis)
        assertEquals(MochiHeCompiler.PRIMITIVE_CLICK, primitives[2].primitiveId)
        assertEquals(90, primitives[2].startOffsetMillis)
    }

    @Test
    fun allStandardEffectsProduceParseableHePayloadsAndValidEnvelopeTraces() {
        val discreteEffects = standardDiscreteEffects()
        assertEquals("Expected all 27 discrete standard effects", 27, discreteEffects.size)

        // Verify Tap, Selection, and LightClick crisp gentle envelopes and standard rank
        assertEquals(MochiHapticRecipes.RANK_STANDARD, MochiHapticRecipes.rankOf(MochiHapticEffect.Tap))
        assertEquals(MochiHapticRecipes.RANK_STANDARD, MochiHapticRecipes.rankOf(MochiHapticEffect.Selection))
        assertEquals(MochiHapticRecipes.RANK_STANDARD, MochiHapticRecipes.rankOf(MochiHapticEffect.LightClick))

        val (_, tapPoints) = MochiHapticEffect.Tap.envelopeTrace()
        assertEquals(11L, tapPoints.sumOf { it.durationMillis })
        assertEquals(0.14f, tapPoints.first().intensity, 1e-4f)

        val (_, selectionPoints) = MochiHapticEffect.Selection.envelopeTrace()
        assertEquals(13L, selectionPoints.sumOf { it.durationMillis })
        assertEquals(0.24f, selectionPoints.first().intensity, 1e-4f)

        val (_, lightClickPoints) = MochiHapticEffect.LightClick.envelopeTrace()
        assertEquals(12L, lightClickPoints.sumOf { it.durationMillis })
        assertEquals(0.20f, lightClickPoints.first().intensity, 1e-4f)
        assertEquals(0.64f, lightClickPoints.first().sharpness, 1e-4f)

        val spec = MochiHapticSpec.Default
        for (effect in discreteEffects) {
            val payload = MochiHapticRecipes.toHePayload(effect, spec)
            assertNotNull("Expected non-null .he payload for $effect", payload)
            requireNotNull(payload)
            assertTrue(payload.amplitude in 1..255)
            assertTrue(payload.freqOffset in -50..50)

            val parsed = MochiHeCompiler.parseEvents(payload.heJson)
            assertTrue("Expected non-empty parsed events for $effect", parsed.isNotEmpty())
        }

        // Also verify ContinuousTexture loop recipe and envelopeTrace across all standard effects
        assertTrue(MochiHeCompiler.parseEvents(MochiHapticRecipes.heContinuousGrainLoop).isNotEmpty())

        val allEffectsForEnvelope = discreteEffects + MochiHapticEffect.ContinuousTexture(intensity = 0.6f, sharpness = 0.45f)
        for (effect in allEffectsForEnvelope) {
            val (initialSharpness, points) = effect.envelopeTrace()
            assertTrue("initialSharpness out of bounds for $effect", initialSharpness in 0f..1f)
            assertTrue("controlPoints empty for $effect", points.isNotEmpty())
            assertTrue("all durations must be > 0 for $effect", points.all { it.durationMillis > 0L })
            assertTrue("total duration must be > 0 for $effect", points.sumOf { it.durationMillis } > 0L)
            assertEquals("last point intensity must be 0f for $effect", 0f, points.last().intensity, 0f)
        }
    }

    @Test
    fun allRecipeHeTemplatesHaveNonOverlappingEventsAndMinimumContinuousDuration() {
        val namedTemplates = buildList {
            for (effect in standardDiscreteEffects()) {
                val payload = requireNotNull(MochiHapticRecipes.toHePayload(effect, MochiHapticSpec.Default))
                add(effect.toString() to payload.heJson)
            }
            add("LongPressCharge(80)" to MochiHapticRecipes.buildLongPressChargeHe(80))
            add("ContinuousGrainLoop" to MochiHapticRecipes.heContinuousGrainLoop)
        }

        for ((name, heJson) in namedTemplates) {
            val pattern = JSONObject(heJson).getJSONArray("Pattern")
            assertTrue("Pattern must not be empty for $name", pattern.length() > 0)

            var prevEndMs = 0
            for (i in 0 until pattern.length()) {
                val event = pattern.getJSONObject(i).getJSONObject("Event")
                val type = event.getString("Type")
                val startMs = event.getInt("RelativeTime")
                assertTrue("Event $i in $name must start at >= 0ms, got $startMs", startMs >= 0)
                assertTrue(
                    "Event $i ($type at ${startMs}ms) in $name overlaps previous event ending at ${prevEndMs}ms",
                    startMs >= prevEndMs,
                )

                prevEndMs = when (type) {
                    "transient" -> startMs + 22

                    "continuous" -> {
                        val durationMs = event.getInt("Duration")
                        assertTrue(
                            "Continuous event $i in $name must have Duration >= 22ms, got ${durationMs}ms",
                            durationMs >= 22,
                        )
                        startMs + durationMs
                    }

                    else -> throw AssertionError("Unexpected .he event Type '$type' in $name")
                }
            }
        }
    }

    private fun standardDiscreteEffects(): List<MochiHapticEffect> = listOf(
        MochiHapticEffect.Tap,
        MochiHapticEffect.Selection,
        MochiHapticEffect.MicroTick,
        MochiHapticEffect.Tick(velocity = 0.6f, sharpness = 0.5f),
        MochiHapticEffect.LowTick,
        MochiHapticEffect.LightClick,
        MochiHapticEffect.Click,
        MochiHapticEffect.HeavyClick,
        MochiHapticEffect.Boundary(impactVelocity = 0.75f),
        MochiHapticEffect.ToggleOn,
        MochiHapticEffect.ToggleOff,
        MochiHapticEffect.ThresholdActivate,
        MochiHapticEffect.ThresholdDeactivate,
        MochiHapticEffect.DetentSnap,
        MochiHapticEffect.DetentPullOut,
        MochiHapticEffect.LiquidCoalesce(velocity = 0.5f),
        MochiHapticEffect.LiquidPinchOff(velocity = 0.5f),
        MochiHapticEffect.LongPressCharge(durationMillis = 360),
        MochiHapticEffect.LongPressPop,
        MochiHapticEffect.DragPickup,
        MochiHapticEffect.DragDrop,
        MochiHapticEffect.OverscrollBounce(velocity = 0.65f),
        MochiHapticEffect.Success,
        MochiHapticEffect.Warning,
        MochiHapticEffect.Error,
        MochiHapticEffect.Destructive,
        MochiHapticEffect.Heartbeat,
    )
}
