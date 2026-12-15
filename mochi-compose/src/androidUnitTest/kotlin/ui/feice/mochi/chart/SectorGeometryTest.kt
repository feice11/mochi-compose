// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.chart

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Test

class SectorGeometryTest {
    @Test
    fun scalingWeightsPreservesAnglesHitTargetsAndDescriptions() {
        val geo = SectorGeometry()
        for (scale in listOf(1e-5f, 1f, 1e38f)) {
            val snapshot = sectorSnapshot(
                persistentListOf(MochiChartPoint("A", scale), MochiChartPoint("B", 3f * scale)),
            )
            val weights = snapshot.values.single()
            var reads = 0
            geo.compute(200f, 200f, 0f, 0.5f, weights.size) {
                reads++
                weights[it]
            }
            assertEquals(2, reads)
            assertEquals(2, geo.activeCount)
            assertEquals(PI.toFloat() / 2f, geo.endAngles[0], 1e-6f)
            assertEquals(PI.toFloat() * 2f, geo.endAngles[1], 1e-6f)
            assertEquals(0, geo.hitIndexAt(Offset(150f, 50f)))
            assertEquals(1, geo.hitIndexAt(Offset(50f, 150f)))
            val total = weights.sumOf { it.toDouble() }
            assertEquals("A, a, 25%", describeSector(snapshot, total, 0) { "a" })
            assertEquals("B, b, 75%", describeSector(snapshot, total, 1) { "b" })
        }
    }

    @Test
    fun emptyWeightsClearPreviousHitTargets() {
        val geo = SectorGeometry()
        geo.compute(200f, 200f, 0f, 0.5f, 3) { 1f }
        val snapshot = sectorSnapshot(
            persistentListOf(
                MochiChartPoint("A", Float.NaN),
                MochiChartPoint("B", Float.POSITIVE_INFINITY),
                MochiChartPoint("C", -1f),
            ),
        )
        geo.compute(200f, 200f, 0f, 0.5f, 3) { snapshot.values[0][it] }
        assertEquals(0, geo.activeCount)
        assertEquals(-1, geo.hitIndexAt(Offset(150f, 50f)))
        assertEquals("A, 0.0, 0%", describeSector(snapshot, 0.0, 0) { it.toString() })
    }

    @Test
    fun transitionLandsOnSmallTargetAfterLargeValue() {
        val initial = sectorSnapshot(persistentListOf(MochiChartPoint("A", Float.MAX_VALUE)))
        val transition = ChartTransition(initial, entering = false, reduce = false, growFromZero = false)
        transition.retarget(sectorSnapshot(persistentListOf(MochiChartPoint("A", 1e-5f))), reduce = false)
        assertEquals(1e-5f, transition.value(0, 0, 1f), 0f)
    }
}
