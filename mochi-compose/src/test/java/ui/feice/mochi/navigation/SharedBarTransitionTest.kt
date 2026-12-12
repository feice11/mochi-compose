// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.GlassFill
import ui.feice.mochi.effect.glass.GlassSource
import ui.feice.mochi.effect.glass.blobExposure
import ui.feice.mochi.effect.glass.blobPairFuse
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SharedBarTransitionTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun overlappingAndContainedBlobsDoNotBulgeWithSmoothMin() {
        val circle = Rect(300f, 16f, 344f, 60f)
        val group = Rect(248f, 16f, 344f, 60f)

        assertEquals(0f, blobExposure(circle, circle), 0.001f)
        assertEquals(0f, blobPairFuse(circle, circle, maxFuse = 20f, reach = 20f), 0.001f)
        assertEquals(0f, blobExposure(group, circle), 0.001f)
        assertEquals(0f, blobPairFuse(group, circle, maxFuse = 20f, reach = 20f), 0.001f)

        val slightPeek = Rect(292f, 16f, 336f, 60f)
        val slightFuse = blobPairFuse(circle, slightPeek, maxFuse = 20f, reach = 20f)
        assertTrue("Expected subtle fuse on slight overlap, got $slightFuse", slightFuse in 0.1f..5f)

        val touching = Rect(256f, 16f, 300f, 60f)
        assertEquals(20f, blobPairFuse(circle, touching, maxFuse = 20f, reach = 20f), 0.001f)

        val separated = Rect(230f, 16f, 274f, 60f)
        assertEquals(0f, blobPairFuse(circle, separated, maxFuse = 20f, reach = 20f), 0.001f)
    }

    @Test
    fun morphStepPreservesEndpointIdentityAndSymmetricLinearMotion() {
        val mid = 200f
        val single = listOf(shape(Rect(340f, 16f, 384f, 60f), leading = false))
        val pair = listOf(
            target(Rect(268f, 16f, 312f, 60f)),
            target(Rect(320f, 16f, 384f, 60f)),
        )

        // m = 0 keeps exact input shapes without spawning stacked duplicates.
        val atZero = morphStep(single, pair, m = 0f, mid = mid)
        assertEquals(1, atZero.shapes.size)
        assertEquals(single[0].baseRect, atZero.shapes[0].baseRect)

        // Splitting at m = 0.5 produces two separated live shapes that never move backwards.
        val midStep = morphStep(single, pair, m = 0.5f, mid = mid)
        assertEquals(2, midStep.shapes.size)
        val firstLeft = midStep.shapes[0].baseRect.left
        assertTrue(firstLeft in 320f..340f)
        val splitLeft = midStep.shapes[1].baseRect.left
        assertTrue(splitLeft in 268f..340f)

        // Merging 2 -> 1 drops the absorbed ghost at m = 1.
        val pairShapes = pair.map { shape(it.rect, leading = false) }
        val singleTarget = listOf(target(Rect(288f, 16f, 384f, 60f)))
        val mergingMid = morphStep(pairShapes, singleTarget, m = 0.5f, mid = mid)
        assertEquals(2, mergingMid.shapes.size)
        assertEquals(1, mergingMid.shapes.count { !it.absorbing })
        assertEquals(1, mergingMid.shapes.count { it.absorbing })

        val mergedEnd = morphStep(pairShapes, singleTarget, m = 1f, mid = mid)
        assertEquals(1, mergedEnd.shapes.size)
        assertEquals(singleTarget[0].rect, mergedEnd.shapes[0].baseRect)
        assertFalse(mergedEnd.shapes[0].absorbing)
    }

    @Test
    fun chainedTransitionsNeverCompoundSwellAndStayContinuousWhenIntermediateFinishes() {
        val mid = 200f
        val bar0 = listOf(
            shape(Rect(16f, 16f, 60f, 60f), leading = true),
            shape(Rect(288f, 16f, 384f, 60f), leading = false),
        )
        val bar1 = listOf(
            target(Rect(16f, 16f, 60f, 60f)),
            target(Rect(340f, 16f, 384f, 60f)),
        )
        val bar2 = listOf(
            target(Rect(16f, 16f, 60f, 60f)),
            target(Rect(268f, 16f, 312f, 60f)),
            target(Rect(320f, 16f, 384f, 60f)),
        )
        val bar3 = listOf(
            target(Rect(16f, 16f, 60f, 60f)),
            target(Rect(288f, 16f, 384f, 60f)),
        )

        val step1 = morphStep(bar0, bar1, m = 0.5f, mid = mid)
        val step2 = morphStep(step1.shapes, bar2, m = 0.5f, mid = mid)
        val step3 = morphStep(step2.shapes, bar3, m = 0.5f, mid = mid)
        val finalShapes = step3.shapes.map { it.withFinalSwell() }

        val maxAllowedHeight = 44f * (1f + SwellY) + 0.01f
        for (s in finalShapes) {
            assertTrue("Height ${s.rect.height} exceeded bounded swell $maxAllowedHeight", s.rect.height <= maxAllowedHeight)
        }
        // Unchanged back button stays exact 44f without swelling.
        val back = finalShapes.first { it.leading }
        assertEquals(44f, back.rect.height, 0.001f)

        // Continuity when bar2 finishes merging into bar3 while bar3 starts morphing to bar2:
        val beforeFinish1 = morphStep(bar2.map { shape(it.rect, it.rect.center.x < mid) }, bar3, m = 0.998f, mid = mid)
        val beforeFinish2 = morphStep(beforeFinish1.shapes, bar2, m = 0.4f, mid = mid)
        val afterFinish = morphStep(bar3.map { shape(it.rect, it.rect.center.x < mid) }, bar2, m = 0.4f, mid = mid)
        assertEquals(afterFinish.shapes.size, beforeFinish2.shapes.size)
        for (i in afterFinish.shapes.indices) {
            assertEquals(afterFinish.shapes[i].baseRect.left, beforeFinish2.shapes[i].baseRect.left, 0.5f)
            assertEquals(afterFinish.shapes[i].baseRect.right, beforeFinish2.shapes[i].baseRect.right, 0.5f)
        }
    }

    @Test
    fun morphSwellRampsSmoothlyWithoutBinaryThresholdJump() {
        val base = Rect(340f, 16f, 384f, 60f)
        val tinyShift = Rect(338.5f, 16f, 382.5f, 60f)
        val swell = morphSwell(base, tinyShift, m = 0.5f)
        assertTrue("Tiny 1.5px delta should not trigger full swell, got $swell", swell < 0.05f)
        assertEquals(0f, morphSwell(base, Rect(288f, 16f, 384f, 60f), m = 0f), 0.001f)
        assertEquals(0f, morphSwell(base, Rect(288f, 16f, 384f, 60f), m = 1f), 0.001f)
    }

    @Test
    fun glassSlotAssignmentKeepsLeadingAndTrailingSlotsStableAcrossFadeAndSplit() {
        val dummyBackdrop = object : Backdrop {
            override val isCoordinatesDependent: Boolean = false

            override fun DrawScope.drawBackdrop(
                density: Density,
                coordinates: LayoutCoordinates?,
                layerBlock: (GraphicsLayerScope.() -> Unit)?,
            ) = Unit
        }
        val source = GlassSource(dummyBackdrop, dummyBackdrop)
        val fill = GlassFill(MochiGlass(), source)
        val leading = MorphShape(
            baseRect = Rect(16f, 16f, 60f, 60f),
            rect = Rect(16f, 16f, 60f, 60f),
            corner = -1f,
            color = Color.White,
            alpha = 1f,
            leading = true,
            glass = fill,
            shadow = 0f,
        )
        val trailingA = MorphShape(
            baseRect = Rect(268f, 16f, 312f, 60f),
            rect = Rect(268f, 16f, 312f, 60f),
            corner = -1f,
            color = Color.White,
            alpha = 0.6f,
            leading = false,
            glass = fill,
            shadow = 0.2f,
        )
        val trailingB = MorphShape(
            baseRect = Rect(320f, 16f, 384f, 60f),
            rect = Rect(320f, 16f, 384f, 60f),
            corner = -1f,
            color = Color.White,
            alpha = 0.6f,
            leading = false,
            glass = fill,
            shadow = 0.2f,
        )

        val midFadeSlots = assignGlassSlots(SharedBarFrame(listOf(leading, trailingA, trailingB), emptyList(), 0.8f), fill)
        assertNotNull(midFadeSlots[0])
        assertNotNull(midFadeSlots[1])
        assertNull(midFadeSlots[2])
        assertEquals(1, midFadeSlots[0]!!.blobs.size)
        assertEquals(2, midFadeSlots[1]!!.blobs.size)
        assertEquals(0f, midFadeSlots[0]!!.shadow, 0.001f)
        assertEquals(0.2f, midFadeSlots[1]!!.shadow, 0.001f)

        // When trailing shapes disappear, leading stays in slot 0.
        val leadingOnly = assignGlassSlots(SharedBarFrame(listOf(leading), emptyList(), 0.5f), fill)
        assertNotNull(leadingOnly[0])
        assertNull(leadingOnly[1])
    }

    @Test
    fun navHostSharedBarStaysContinuousAcrossRapidPushesAndPopToRoot() {
        lateinit var nav: MochiNavigator
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false, materials = mochiGlassMaterials()) {
                nav = rememberMochiNavigator("root")
                Box(Modifier.size(360.dp, 640.dp)) {
                    MochiNavHost(nav, Modifier.fillMaxSize()) { route ->
                        Box(Modifier.fillMaxSize()) {
                            MochiTitleBar(
                                title = route,
                                navigationIcon = {
                                    if (route != "root") MochiBackButton()
                                },
                                actions = {
                                    when (route) {
                                        "bar/0" -> MochiBarGroup(navId = "trailing") {
                                            MochiBarGroupItem(onClick = {}, navId = "a", contentKey = "a") { Text("A") }
                                            MochiBarGroupItem(onClick = {}, navId = "b", contentKey = "b") { Text("B") }
                                        }

                                        "bar/1" -> MochiBarIconButton(onClick = {}, navId = "trailing", contentKey = "b") { Text("B") }

                                        "bar/2" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            MochiBarIconButton(onClick = {}, navId = "add", contentKey = "add") { Text("+") }
                                            MochiBarButton("编辑", onClick = {}, navId = "edit")
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        fun pumpLayoutFrames() {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }

        rule.mainClock.autoAdvance = false
        rule.runOnIdle {
            nav.push("bar/0")
        }
        pumpLayoutFrames()
        rule.runOnIdle {
            assertTrue(nav.hasSlideTransition)
            val entry0 = nav.entries.last()
            assertNotNull("Newly pushed page contentCoords should be attached", entry0.contentCoords)
            runBlocking { entry0.progress.snapTo(0.5f) }
            val frame = sharedBarFrame(nav, 360f * rule.density.density, 12f * rule.density.density)
            assertNotNull(frame)
            assertTrue(frame!!.shapes.any { it.leading })
            assertTrue(frame.shapes.any { !it.leading })
        }

        // Rapid chain push bar/1 and bar/2 while bar/0 is mid-transition.
        rule.runOnIdle {
            nav.push("bar/1")
            nav.push("bar/2")
        }
        pumpLayoutFrames()
        rule.runOnIdle {
            val e1 = nav.entries[2]
            val e2 = nav.entries[3]
            runBlocking {
                e1.progress.snapTo(0.5f)
                e2.progress.snapTo(0.5f)
            }
            val frame = sharedBarFrame(nav, 360f * rule.density.density, 12f * rule.density.density)
            assertNotNull(frame)
            val maxH = 44f * rule.density.density * (1f + SwellY) + 1f
            frame!!.shapes.forEach { s ->
                assertTrue("Chained bar shape height ${s.rect.height} exceeded $maxH", s.rect.height <= maxH)
            }
        }

        // Settle to bar/2 (so root is uncomposed), then popTo(0) and verify recovery.
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.runOnIdle {
            assertTrue(nav.popTo(0))
            // Before restored root is laid out, in-page buttons must not be hidden by isBarCarried.
            val topBars = nav.barsOf(nav.entries.last())
            assertTrue(topBars.isNotEmpty())
            assertTrue(topBars.none { nav.isBarCarried(it) })
        }
        pumpLayoutFrames()
        rule.runOnIdle {
            val root = nav.entries.first()
            assertNotNull("Restored root page must attach contentCoords on popTo(0)", root.contentCoords)
            val frame = sharedBarFrame(nav, 360f * rule.density.density, 12f * rule.density.density)
            assertNotNull("Shared bar frame must not drop on popTo(0)", frame)
            assertTrue(nav.barsOf(nav.entries.last()).any { nav.isBarCarried(it) })
        }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals(listOf("root"), nav.backStack)
            assertFalse(nav.hasSlideTransition)
        }
    }

    @Test
    fun dropletCoalesceAndCapillarySplitFollowHysteresisAndOvershoot() {
        val mid = 200f
        val leftCircle = Rect(266f, 16f, 310f, 60f)
        val rightPill = Rect(320f, 16f, 386f, 60f)
        val moreCircle = Rect(342f, 16f, 386f, 60f)

        val twoShapes = listOf(shape(leftCircle, leading = false), shape(rightPill, leading = false))
        val oneTarget = listOf(target(moreCircle))

        // 1. Early 2 -> 1 coalesce: satellite waits at full 44f base size with subtle outward wind-up and does NOT prematurely fuse.
        val earlyCoalesce = morphStep(twoShapes, oneTarget, m = 0.2f, mid = mid, reverse = false)
        assertEquals(2, earlyCoalesce.shapes.size)
        val earlySat = earlyCoalesce.shapes.first { it.absorbing }
        val earlyMain = earlyCoalesce.shapes.first { !it.absorbing }
        assertEquals(44f, earlySat.baseRect.height, 0.01f)
        assertEquals(leftCircle.center.x, earlySat.baseRect.center.x, 0.01f)
        assertTrue("Expected subtle outward anticipation wind-up on satellite", earlySat.cohesionShiftX < -0.5f)
        val earlyNeck = sharedBarPairFuse(
            aRect = earlySat.withFinalSwell().rect,
            bRect = earlyMain.withFinalSwell().rect,
            splitting = false,
            absorbing = true,
            envelope = fuseEnvelope(0.2f),
            density = 1f,
            absorbProgress = earlySat.absorbProgress,
            coalesceProgress = earlySat.coalesceProgress,
        )
        assertEquals(0f, earlyNeck, 0.001f)

        // 2. Late 2 -> 1 coalesce (m = 0.78): satellite shrinks into a smaller water droplet (< 30f) and forms a visible dumbbell neck.
        val lateCoalesce = morphStep(twoShapes, oneTarget, m = 0.78f, mid = mid, reverse = false)
        val lateSat = lateCoalesce.shapes.first { it.absorbing }.withFinalSwell()
        val lateMain = lateCoalesce.shapes.first { !it.absorbing }.withFinalSwell()
        assertTrue("Expected shrinking droplet height < 30f, got ${lateSat.baseRect.height}", lateSat.baseRect.height < 30f)
        assertTrue(lateSat.contentScale < 0.7f)
        val lateCoalesceNeck = sharedBarPairFuse(
            aRect = lateSat.rect,
            bRect = lateMain.rect,
            splitting = false,
            absorbing = true,
            envelope = fuseEnvelope(0.78f),
            density = 1f,
            absorbProgress = lateSat.absorbProgress,
            coalesceProgress = lateSat.coalesceProgress,
        )
        assertTrue("Expected active dumbbell meniscus bridge at m = 0.78, got $lateCoalesceNeck", lateCoalesceNeck > 3f)

        // 3. Reverse 1 -> 2 split (m = 0.45, q = 0.55, reverse = true): budding lobe grows, main lobe tugs inward and maintains neck.
        val midSplit = morphStep(twoShapes, oneTarget, m = 0.45f, mid = mid, reverse = true)
        assertEquals(2, midSplit.shapes.size)
        val splitMain = midSplit.shapes[0].withFinalSwell()
        val splitBud = midSplit.shapes[1].withFinalSwell()
        assertTrue("Expected inward cohesive tug on split main lobe", splitMain.cohesionShiftX < -1f)
        assertTrue("Expected swelled height > 48f at mid-split, got ${splitMain.rect.height}", splitMain.rect.height > 48f)
        val splitNeck = sharedBarPairFuse(
            aRect = splitBud.rect,
            bRect = splitMain.rect,
            splitting = true,
            absorbing = false,
            envelope = fuseEnvelope(0.45f),
            density = 1f,
            splitProgress = splitBud.splitProgress,
        )
        assertTrue("Expected active capillary neck during split, got $splitNeck", splitNeck > 5f)

        // 4. Post-snap elastic recoil (q = 0.76, m = 0.24, reverse = true): neck has snapped (0f), main lobe recoiling rightward,
        // and by visual completion (q = 0.88, m = 0.12) both buttons have already settled to exact rest X without late rightward drift.
        val postSnap = morphStep(twoShapes, oneTarget, m = 0.24f, mid = mid, reverse = true)
        val snapMain = postSnap.shapes[0].withFinalSwell()
        val snapBud = postSnap.shapes[1].withFinalSwell()
        val postSnapNeck = sharedBarPairFuse(
            aRect = snapBud.rect,
            bRect = snapMain.rect,
            splitting = true,
            absorbing = false,
            envelope = fuseEnvelope(0.24f),
            density = 1f,
            splitProgress = snapBud.splitProgress,
        )
        assertEquals("Expected neck cleanly pinched off at q = 0.76", 0f, postSnapNeck, 0.001f)
        assertTrue("Expected post-snap inward shift still recoiling back to rest", snapMain.cohesionShiftX < -0.5f)

        val tailSettled = morphStep(twoShapes, oneTarget, m = 0.12f, mid = mid, reverse = true)
        val settledMain = tailSettled.shapes[0].withFinalSwell()
        val settledBud = tailSettled.shapes[1].withFinalSwell()
        assertEquals(0f, settledMain.cohesionShiftX, 0.01f)
        assertEquals(0f, settledBud.cohesionShiftX, 0.01f)
        assertEquals(rightPill.right, settledMain.rect.right, 0.05f)
        assertEquals(leftCircle.left, settledBud.rect.left, 0.05f)

        // 5. Explicit rawM < 0 overshoot support keeps unchanged leading button fixed.
        val withBack = listOf(shape(Rect(16f, 16f, 60f, 60f), leading = true)) + twoShapes
        val targetWithBack = listOf(target(Rect(16f, 16f, 60f, 60f))) + oneTarget
        val overshot = morphStep(withBack, targetWithBack, m = -0.035f, mid = mid, reverse = true)
        val backBtn = overshot.shapes.first { it.leading }
        val overshotBud = overshot.shapes.last { !it.leading }
        assertEquals(16f, backBtn.baseRect.left, 0.001f)
        assertTrue("Expected leftward overshoot past 266f, got ${overshotBud.baseRect.left}", overshotBud.baseRect.left < 265f)
    }

    @Test
    fun sixtyFpsSplitAndCoalesceTimelinesMatchStoryboardChoreography() {
        val mid = 200f
        val leftCircle = Rect(261f, 16f, 305f, 60f) // 44dp circle
        val rightPill = Rect(317f, 16f, 385f, 60f) // 12dp gap + 68dp Edit pill
        val moreCircle = Rect(341f, 16f, 385f, 60f) // 44dp More circle
        val twoShapes = listOf(shape(leftCircle, leading = false), shape(rightPill, leading = false))
        val oneTarget = listOf(target(moreCircle))

        fun critSpring(tSec: Float, response: Float = 0.43f): Float {
            val w = (2.0 * kotlin.math.PI / response)
            return (1.0 - (1.0 + w * tSec) * kotlin.math.exp(-w * tSec)).toFloat()
        }

        // Verify 2 -> 1 Coalesce across 60fps frames: gap widens first, then >= 4 consecutive fused dumbbell/tadpole frames.
        var maxPreFuseGap = 0f
        var coalesceFusedFrames = 0
        for (f in 1..22) {
            val m = critSpring(f / 60f)
            val step = morphStep(twoShapes, oneTarget, m = m, mid = mid, reverse = false)
            if (step.shapes.size == 2) {
                val main = step.shapes.first { !it.absorbing }.withFinalSwell()
                val sat = step.shapes.first { it.absorbing }.withFinalSwell()
                val gap = main.rect.left - sat.rect.right
                val k = sharedBarPairFuse(
                    aRect = sat.rect,
                    bRect = main.rect,
                    splitting = false,
                    absorbing = true,
                    envelope = fuseEnvelope(m),
                    density = 1f,
                    absorbProgress = sat.absorbProgress,
                    coalesceProgress = sat.coalesceProgress,
                )
                if (k <= 0.1f) {
                    maxPreFuseGap = maxOf(maxPreFuseGap, gap)
                } else if (blobExposure(sat.rect, main.rect) > 1.5f) {
                    coalesceFusedFrames++
                }
            }
        }
        assertTrue("Expected gap to widen past 18dp before coalesce flight, got $maxPreFuseGap", maxPreFuseGap > 18f)
        assertTrue("Expected >= 4 consecutive 60fps fused dumbbell/tadpole frames, got $coalesceFusedFrames", coalesceFusedFrames >= 4)

        // Verify 1 -> 2 Split across 60fps frames: neck snaps mid-transition (frame 9..13), recoils to 12dp gap, and settles without tail drift.
        var splitSnapFrame = -1
        var gapAtSnap = 0f
        var gapAtFrame18 = 0f
        for (f in 1..28) {
            val q = critSpring(f / 60f)
            val m = 1f - q
            val step = morphStep(twoShapes, oneTarget, m = m, mid = mid, reverse = true)
            val main = step.shapes[0].withFinalSwell()
            val bud = step.shapes[1].withFinalSwell()
            val k = sharedBarPairFuse(
                aRect = bud.rect,
                bRect = main.rect,
                splitting = true,
                absorbing = false,
                envelope = fuseEnvelope(m),
                density = 1f,
                splitProgress = bud.splitProgress,
            )
            val gap = main.rect.left - bud.rect.right
            val rMid = 22f
            val neckAlive = gap <= 0f || (rMid + 0.25f * k) > (rMid + 0.5f * gap)
            if (!neckAlive && splitSnapFrame < 0) {
                splitSnapFrame = f
                gapAtSnap = gap
            }
            if (f == 18) gapAtFrame18 = gap
            if (f >= 18) {
                assertEquals("Button must not drift right after frame 18 (f=$f)", rightPill.right, main.rect.right, 0.05f)
            }
        }
        assertTrue("Expected pinch-off around 60fps frame 9..13, got frame $splitSnapFrame", splitSnapFrame in 9..13)
        assertTrue("Expected post-snap elastic gap opening from $gapAtSnap to $gapAtFrame18", gapAtFrame18 - gapAtSnap > 4.0f)
    }

    @Test
    fun rapidAlternatingPushesStayContinuousWithoutTextTwitchOrEndingGlassDrop() {
        lateinit var nav: MochiNavigator
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false, materials = mochiGlassMaterials()) {
                nav = rememberMochiNavigator("folder/0")
                Box(Modifier.size(390.dp, 640.dp)) {
                    MochiNavHost(nav, Modifier.fillMaxSize()) { route ->
                        val depth = route.removePrefix("folder/").toIntOrNull() ?: 0
                        val singleMore = depth % 2 == 1
                        Box(Modifier.fillMaxSize()) {
                            MochiTitleBar(
                                title = route,
                                navigationIcon = {
                                    if (depth > 0) MochiBackButton()
                                },
                                actions = {
                                    if (singleMore) {
                                        MochiBarIconButton(onClick = {}, navId = "trailing", contentKey = "more") { Text("⋯") }
                                    } else {
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            MochiBarIconButton(onClick = {}, navId = "folder.add", contentKey = "folder-add") { Text("+") }
                                            MochiBarButton("编辑", onClick = {}, navId = "edit")
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        fun pumpTwoFrames() {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }

        rule.mainClock.autoAdvance = false
        val widthPx = 390f * rule.density.density
        val blurPx = 15f * rule.density.density

        // Push folder/1 (2 -> 1), advance 128ms, push folder/2 (1 -> 2), advance 128ms, push folder/3 (2 -> 1)
        var prevRightEdge = Float.NaN
        var maxRightJumpDp = 0f

        for (stepIdx in 1..4) {
            rule.runOnIdle { nav.push("folder/$stepIdx") }
            repeat(8) {
                rule.mainClock.advanceTimeByFrame()
                rule.waitForIdle()
                rule.runOnIdle {
                    val frame = sharedBarFrame(nav, widthPx, blurPx) ?: return@runOnIdle
                    val trailing = frame.shapes.filter { !it.leading }
                    if (trailing.isNotEmpty()) {
                        val maxR = trailing.maxOf { it.rect.right }
                        if (!prevRightEdge.isNaN()) {
                            val jumpDp = kotlin.math.abs(maxR - prevRightEdge) / rule.density.density
                            maxRightJumpDp = maxOf(maxRightJumpDp, jumpDp)
                        }
                        prevRightEdge = maxR
                    }
                    // Any newly appearing incoming item (alpha in 0.05..0.55) that is not a carried back button must carry blur > 0.
                    for (c in frame.contents) {
                        if (c.handle.id != BackBarItemId && !c.exiting && c.alpha in 0.08f..0.50f) {
                            assertTrue(
                                "Content '${c.handle.id}' flashed at alpha=${c.alpha} without blur (${c.blur})",
                                c.blur > blurPx * 0.15f,
                            )
                        }
                    }
                }
            }
        }

        assertTrue("Rapid consecutive pushes caused right-edge twitch of ${maxRightJumpDp}dp", maxRightJumpDp < 6.5f)

        // Let all animations finish and verify suppression is cleared and final page's glass buttons remain attached and visible.
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        pumpTwoFrames()
        rule.runOnIdle {
            assertFalse(nav.hasSlideTransition)
            assertFalse(nav.isTransitioning)
            assertEquals(0, ui.feice.mochi.effect.glass.GlassDrawSuppression.depth)
            val topEntry = nav.entries.last()
            val topCoords = topEntry.contentCoords
            assertNotNull(topCoords)
            val topShapeHandles = nav.barsOf(topEntry).filterIsInstance<BarShapeHandle>()
            assertEquals("Expected 3 resting top-bar buttons (back + folder.add + edit) on folder/4", 3, topShapeHandles.size)
            assertTrue(topShapeHandles.none { nav.isBarCarried(it) })
            assertTrue(
                topShapeHandles.all {
                    val r = it.restRect(topCoords!!)
                    r != null && r.width > 1f && r.height > 1f
                },
            )

            // Verify GlassDrawSuppression wakeup contract directly so suppressed child glass layers always redraw on handoff end.
            var signalReads = 0
            var woken = 0
            val wakeups = LinkedHashSet<() -> Unit>()
            ui.feice.mochi.effect.glass.GlassDrawSuppression.withSignal({
                signalReads++
                true
            }, wakeups) {
                assertEquals(1, ui.feice.mochi.effect.glass.GlassDrawSuppression.depth)
                ui.feice.mochi.effect.glass.GlassDrawSuppression.observe { woken++ }
            }
            assertEquals(0, ui.feice.mochi.effect.glass.GlassDrawSuppression.depth)
            assertEquals(1, signalReads)
            assertEquals(1, wakeups.size)
            wakeups.forEach { it() }
            assertEquals(1, woken)
        }
    }

    private fun shape(rect: Rect, leading: Boolean) = MorphShape(
        baseRect = rect,
        rect = rect,
        corner = -1f,
        color = Color.White,
        alpha = 1f,
        leading = leading,
        shadow = 0f,
    )

    private fun target(rect: Rect) = MorphTarget(rect = rect, cornerRadius = -1f, color = Color.White, shadow = 0f)
}
