package com.fitstore.app

import com.fitstore.app.core.domain.BodyProgress
import com.fitstore.app.core.model.BodyRecord
import com.fitstore.app.core.model.Goal
import com.fitstore.app.core.model.Muscle
import com.fitstore.app.core.model.Profile
import com.fitstore.app.core.model.TrainedDay
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyTest {
    private val today = LocalDate.of(2027, 3, 31)
    private val me = Profile(weightKg = 70, heightCm = 172)

    private fun weeks(count: Int, until: LocalDate = today) = (0 until count * 7).filter { it % 7 in listOf(0, 2, 4) }.map { TrainedDay(until.minusDays(it.toLong()), mapOf(Muscle.Chest to 4f)) }

    @Test
    fun `progress is steady, levels off and fades with a long break`() {
        fun chest(r: BodyRecord, at: LocalDate = today) = BodyProgress.now(me, r, at).level[Muscle.Chest] ?: 0f
        val ten = chest(BodyRecord(trained = weeks(10)))
        assertTrue("$ten", ten in 0.35f..0.65f)
        assertTrue(chest(BodyRecord(trained = weeks(20))) in ten * 1.3f..ten * 2)
        assertEquals(1f, chest(BodyRecord(trained = weeks(60))), 0f)
        assertEquals(ten, chest(BodyRecord(trained = weeks(10)), today.plusDays(14)), 1e-6f)
        assertTrue(chest(BodyRecord(trained = weeks(10)), today.plusDays(120)) < ten * 0.6f)
        // Fifty sets in one day do not count as fifty.
        assertTrue(chest(BodyRecord(trained = listOf(TrainedDay(today, mapOf(Muscle.Chest to 50f))))) < 0.06f)
    }

    @Test
    fun `the figure is always fit and the goal is always more muscular`() {
        for (weight in listOf(42, 60, 95, 130, 180)) for (target in listOf(54, 70, 90, 150)) {
            val p = Profile(weightKg = weight, heightCm = 170, targetKg = target)
            val figure = BodyProgress.now(p, BodyRecord(), today).figure
            val goal = BodyProgress.goal(p)
            assertTrue("$weight", figure.waist in 0.150f..0.166f && figure.waistDepth <= 0.125f)
            assertTrue("$weight to $target", goal.shoulders > figure.shoulders && goal.arm > figure.arm && goal.chestDepth > figure.chestDepth && goal.waist <= figure.waist)
        }
    }

    @Test
    fun `a higher target makes a bigger goal body with the same waist`() {
        val small = BodyProgress.goal(me.copy(targetKg = 62))
        val big = BodyProgress.goal(me.copy(targetKg = 82))
        assertTrue(big.arm > small.arm && big.thigh > small.thigh && big.chest > small.chest)
        assertEquals(small.waist, big.waist, 0f)
    }

    @Test
    fun `the target is suggested until chosen and never unhealthy`() {
        assertEquals(73, me.copy(goal = Goal.BuildMuscle).goalKg)
        assertEquals(66, me.copy(goal = Goal.LoseFat).goalKg)
        assertEquals(99, me.copy(weightKg = 110, goal = Goal.LoseFat).goalKg)
        assertEquals(55, me.copy(weightKg = 45, goal = Goal.LoseFat).goalKg)
        assertEquals(80, me.copy(targetKg = 80).goalKg)
        assertEquals(55, me.copy(targetKg = 40).goalKg)
        // A taller height lifts a target that would now be too low.
        assertEquals(74, me.copy(targetKg = 60, heightCm = 200).goalKg)
    }

    @Test
    fun `weight progress runs from the start to the target`() {
        val p = me.copy(weightKg = 90, startKg = 90, targetKg = 80)
        assertEquals(0f, p.weightProgress, 0f)
        assertEquals(20, p.weeksToGoal)
        assertEquals(0.5f, p.copy(weightKg = 85).weightProgress, 0f)
        assertEquals(1f, p.copy(weightKg = 80).weightProgress, 0f)
        assertEquals(0f, p.copy(weightKg = 95).weightProgress, 0f)
        assertEquals(0.5f, me.copy(weightKg = 65, startKg = 60, targetKg = 70).weightProgress, 0f)
    }

    @Test
    fun `only the trained part builds up`() {
        val fresh = BodyProgress.now(me, BodyRecord(), today).figure
        val now = BodyProgress.now(me, BodyRecord(weeks(10)), today).figure
        assertTrue(now.chestDepth > fresh.chestDepth)
        assertEquals(fresh.calf, now.calf, 0f)
    }
}
