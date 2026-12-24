// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.about

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MochiPileTest {
    private val frame = 1f / 60f

    private fun settled() = MochiPile(6).apply {
        resize(328f, 340f)
        run(8f)
    }

    private fun MochiPile.run(seconds: Float) = repeat((seconds / frame).toInt()) { step(frame) }

    private fun MochiPile.drag(ball: MochiBall, x: Float, y: Float) {
        grab(ball, ball.x, ball.y)
        repeat(30) {
            moveTo(ball, ball.fingerX + (x - ball.fingerX) * 0.3f, ball.fingerY + (y - ball.fingerY) * 0.3f)
            step(frame)
        }
    }

    @Test
    fun pileSettlesInsideTheStageAndStopsRequestingFrames() {
        val pile = settled()
        assertFalse("静止后应停下", pile.awake)
        for (ball in pile.balls) {
            assertTrue("越界 ${ball.index}: ${ball.x},${ball.y}", ball.x in 10f..318f && ball.y in 10f..335f)
            assertTrue(ball.shape.all { it.isFinite() })
        }
    }

    @Test
    fun threeOnTheStickMakeASkewerAndPullingTakesOneOff() {
        val pile = settled()
        var full = 0
        pile.onSkewer = { if (it) full++ }
        repeat(3) {
            val ball = pile.balls.filter { !it.skewered }.minBy { it.y }
            pile.drag(ball, pile.stickX, 60f)
            pile.release(ball)
            pile.run(2f)
        }
        assertEquals(3, pile.skewer.size)
        assertEquals(1, full)
        pile.run(8f)
        assertFalse("串满后也应停下", pile.awake)
        val ys = pile.skewer.map { it.y }
        assertEquals("先串的在下面", ys.sortedDescending(), ys)

        pile.drag(pile.skewer.last(), 80f, 120f)
        assertEquals(2, pile.skewer.size)
    }

    @Test
    fun holdingStillIntroducesOnce() {
        val pile = settled()
        var count = 0
        pile.onIntroduce = { count++ }
        val ball = pile.balls.minBy { it.y }
        pile.grab(ball, ball.x, ball.y)
        pile.run(0.3f)
        assertEquals(0, count)
        pile.run(1f)
        assertEquals(1, count)
        assertTrue(ball.swell > 0.9f)
    }

    @Test
    fun hardThrowsNeverLeaveTheStage() {
        val pile = settled()
        for (round in 0 until 12) {
            val ball = pile.balls[round % 6]
            pile.grab(ball, ball.x, ball.y)
            pile.moveTo(ball, if (round % 2 == 0) 5000f else -5000f, if (round % 3 == 0) 5000f else -5000f)
            pile.run(0.1f)
            pile.release(ball)
            pile.run(0.5f)
        }
        pile.run(10f)
        assertFalse(pile.awake)
        for (ball in pile.balls) assertTrue("${ball.x},${ball.y}", ball.x in 10f..318f && ball.y in 10f..335f)
    }
}
