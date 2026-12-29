package com.fitstore.app

import com.fitstore.app.core.domain.CoachPhase
import com.fitstore.app.core.domain.CoachReading
import com.fitstore.app.core.domain.FormCoach
import com.fitstore.app.core.domain.Joint
import com.fitstore.app.core.domain.Motions
import com.fitstore.app.core.domain.PoseFrame
import com.fitstore.app.core.model.Motion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormCoachTest {
    /** Plays full cycles of a movement at 30 pictures a second and returns every reading. */
    private fun play(coach: FormCoach, motion: Motion, reps: Int, reach: Float = 1f, seconds: Float = 3.2f, from: Long = 0): List<CoachReading> {
        val frames = (reps * seconds * 30).toInt()
        return (0..frames).map { i ->
            val phase = i / (seconds * 30) % 1f
            coach.onFrame(Motions.frame(motion, Motions.wave(phase) * reach), from + i * 33L)
        }
    }

    @Test
    fun `counts every full rep of each coached movement`() {
        for (motion in listOf(Motion.Squat, Motion.Lunge, Motion.PushUp, Motion.Curl)) {
            val last = play(FormCoach(motion), motion, 3).last()
            assertEquals("$motion", 3, last.reps)
            assertEquals("$motion", 3, last.scores.size)
        }
    }

    @Test
    fun `a clean slow rep scores well`() {
        for (motion in listOf(Motion.Squat, Motion.PushUp, Motion.Curl)) {
            val last = play(FormCoach(motion), motion, 1).last()
            assertTrue("$motion scored ${last.lastScore}", (last.lastScore ?: 0) >= 80)
        }
    }

    @Test
    fun `a shallow squat is not counted and asks for depth`() {
        val readings = play(FormCoach(Motion.Squat), Motion.Squat, 1, reach = 0.5f)
        assertEquals(0, readings.last().reps)
        assertTrue(readings.any { it.cue == "Go a little lower" && !it.good })
    }

    @Test
    fun `a rushed rep costs points`() {
        val slow = play(FormCoach(Motion.Squat), Motion.Squat, 1).last().lastScore!!
        val fast = play(FormCoach(Motion.Squat), Motion.Squat, 1, seconds = 0.9f).firstNotNullOf { it.lastScore }
        assertTrue("fast $fast, slow $slow", fast < slow)
    }

    @Test
    fun `losing sight of the person keeps the count`() {
        val coach = FormCoach(Motion.Squat)
        play(coach, Motion.Squat, 2)
        val gone = coach.onFrame(PoseFrame(emptyMap()), 9_000)
        assertEquals(CoachPhase.FindingYou, gone.phase)
        assertEquals(2, gone.reps)
    }

    @Test
    fun `reads the far side when the near side is hidden`() {
        val coach = FormCoach(Motion.Squat)
        val readings = (0..96).map { i ->
            val frame = Motions.frame(Motion.Squat, Motions.wave(i / 96f))
            coach.onFrame(frame.copy(joints = frame.joints.mapValues { (j, p) -> if (j.name.endsWith("L")) p.copy(confidence = 0.1f) else p }), i * 33L)
        }
        assertEquals(1, readings.last().reps)
    }

    @Test
    fun `holding a plank adds up seconds`() {
        val coach = FormCoach(Motion.Plank)
        val last = (0..150).map { coach.onFrame(Motions.frame(Motion.Plank, 0f), it * 33L) }.last()
        assertEquals(4, last.holdSeconds)
        assertTrue(last.good)
    }

    @Test
    fun `standing up is not a plank`() {
        val reading = FormCoach(Motion.Plank).onFrame(Motions.frame(Motion.Curl, 0f), 0)
        assertEquals(0, reading.holdSeconds)
        assertTrue(!reading.good)
    }

    @Test
    fun `every movement has a full set of joints`() {
        Motion.entries.forEach { motion -> Joint.entries.forEach { assertNotNull(Motions.frame(motion, 0.5f)[it]) } }
    }
}
