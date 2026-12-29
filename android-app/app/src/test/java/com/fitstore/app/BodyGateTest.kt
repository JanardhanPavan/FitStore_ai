package com.fitstore.app

import com.fitstore.app.core.domain.BodyGate
import com.fitstore.app.core.domain.JointPoint
import com.fitstore.app.core.domain.Motions
import com.fitstore.app.core.domain.PersonBox
import com.fitstore.app.core.domain.PersonDecoder
import com.fitstore.app.core.domain.PoseFrame
import com.fitstore.app.core.model.Motion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyGateTest {
    private val standing = Motions.frame(Motion.Squat, 0f)

    private fun around(pose: PoseFrame, score: Float = 0.8f): PersonBox {
        val all = pose.joints.values
        return PersonBox(score, all.minOf { it.x } - 0.03f, all.minOf { it.y } - 0.06f, all.maxOf { it.x } + 0.03f, all.maxOf { it.y } + 0.04f)
    }

    /** Shows the same picture for a second and returns what came through at the end. */
    private fun BodyGate.watch(pose: PoseFrame?, people: List<PersonBox>?, from: Long = 0): PoseFrame? =
        (0..30).map { check(pose, people, from + it * 33L) }.last()

    private fun PoseFrame.sure(confidence: Float) = copy(joints = joints.mapValues { it.value.copy(confidence = confidence) })

    @Test
    fun `a person comes through`() = assertNotNull(BodyGate().watch(standing, listOf(around(standing))))

    @Test
    fun `a chair with a made-up body on it does not`() {
        assertNull(BodyGate().watch(standing, emptyList()))
        assertNull(BodyGate().watch(standing, listOf(around(standing, score = 0.3f))))
    }

    @Test
    fun `a hand seen as a person does not`() {
        // A small body imagined on the fingers, inside a much larger "person" that is really an arm.
        val tiny = PoseFrame(standing.joints.mapValues { JointPoint(0.4f + it.value.x * 0.25f, 0.4f + it.value.y * 0.25f) })
        assertNull(BodyGate().watch(tiny, listOf(PersonBox(0.9f, 0.1f, 0.2f, 0.9f, 0.9f))))
    }

    @Test
    fun `joints away from the person do not`() =
        assertNull(BodyGate().watch(standing, listOf(PersonBox(0.9f, 0.8f, 0f, 1f, 1f))))

    @Test
    fun `a body cut off at the hips does not`() {
        val cut = PoseFrame(standing.joints.mapValues { (j, p) -> if (j.name.startsWith("Knee")) p.copy(confidence = 0.1f) else p })
        assertNull(BodyGate().watch(cut, listOf(around(standing))))
    }

    @Test
    fun `one lucky picture is not enough`() {
        val gate = BodyGate()
        assertNull(gate.check(standing, listOf(around(standing)), 0))
        assertNull(gate.check(standing, emptyList(), 33))
        assertNull(gate.check(standing, listOf(around(standing)), 400))
    }

    @Test
    fun `a short miss is forgiven and leaving is noticed`() {
        val gate = BodyGate()
        gate.watch(standing, listOf(around(standing)))
        assertNotNull(gate.check(standing, emptyList(), 1_200))
        assertNull(gate.check(standing, emptyList(), 2_500))
        assertNull(gate.check(standing, listOf(around(standing)), 2_533))
    }

    @Test
    fun `every coached movement stays in view with looks 300 ms apart`() {
        for (motion in listOf(Motion.Squat, Motion.Lunge, Motion.PushUp, Motion.Curl, Motion.Plank)) {
            val gate = BodyGate()
            var box = emptyList<PersonBox>()
            for (i in 0..300) {
                // One full rep every 1.6 seconds, which is faster than the coach asks for.
                val pose = Motions.frame(motion, Motions.wave(i * 33 / 1600f % 1f))
                if (i % 9 == 0) box = listOf(around(pose, 0.5f))
                val seen = gate.check(pose, box, i * 33L)
                if (i > 15) assertNotNull("$motion at $i", seen)
            }
        }
    }

    @Test
    fun `without the person check only very sure joints count`() {
        assertNull(BodyGate().watch(standing.sure(0.8f), null))
        assertNotNull(BodyGate().watch(standing.sure(0.95f), null))
    }

    @Test
    fun `boxes land where the network points`() {
        assertEquals(19206, PersonDecoder.count)
        // Shape 0 is a 24 by 24 square around (4, 4). The second look-up moves it right by one width.
        val at = 9 * 100
        val found = PersonDecoder.decode({ if (it == at) 0.7f else 0f }, { _, k -> if (k == 1) 1f else 0f }, aspect = 0.75f).single()
        assertEquals(0.7f, found.score, 1e-6f)
        // Cell 20 of row 2: centre x 164 plus 24, centre y 20.
        assertEquals((188 - 12) / 320f * 0.75f, found.left, 1e-4f)
        assertEquals((20 + 12) / 320f, found.bottom, 1e-4f)
        assertTrue(PersonDecoder.decode({ 0.1f }, { _, _ -> 0f }, 1f).isEmpty())
    }
}
