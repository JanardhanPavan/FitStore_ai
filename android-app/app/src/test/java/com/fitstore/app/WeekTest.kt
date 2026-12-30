package com.fitstore.app

import com.fitstore.app.core.data.FoodFile
import com.fitstore.app.core.data.SampleExercises
import com.fitstore.app.core.data.SampleFoods
import com.fitstore.app.core.data.WorkoutFile
import com.fitstore.app.core.domain.WeekPlanner
import com.fitstore.app.core.model.FoodDay
import com.fitstore.app.core.model.FoodEntry
import com.fitstore.app.core.model.Meal
import com.fitstore.app.core.model.Muscle
import com.fitstore.app.core.model.SessionExercise
import com.fitstore.app.core.model.SetEntry
import com.fitstore.app.core.model.WorkoutSession
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class WeekTest {
    private val monday = LocalDate.of(2027, 1, 4)

    @Test
    fun `a day of chest and triceps has both and no other muscle`() {
        val plan = WeekPlanner.workout(setOf(Muscle.Chest, Muscle.Triceps), SampleExercises, monday)!!
        assertEquals("Chest and triceps", plan.name)
        assertEquals(setOf(Muscle.Chest, Muscle.Triceps), plan.exercises.map { it.exercise.muscle }.toSet())
        assertEquals(6, plan.exercises.size)
        assertTrue(plan.exercises.first().exercise.coached)
        assertNull(WeekPlanner.workout(emptySet(), SampleExercises, monday))
    }

    @Test
    fun `every muscle has several exercises and a name`() {
        Muscle.entries.forEach { m ->
            assertTrue("$m", SampleExercises.count { it.muscle == m } >= 3)
            assertEquals(1, WeekPlanner.workout(setOf(m), SampleExercises, monday)!!.exercises.map { it.exercise.muscle }.toSet().size)
        }
        assertEquals("Back, biceps and core", WeekPlanner.name(setOf(Muscle.Core, Muscle.Back, Muscle.Biceps)))
        assertEquals("Legs day", WeekPlanner.name(setOf(Muscle.Legs)))
    }

    @Test
    fun `workouts, the week and food survive a restart`() {
        val session = WorkoutSession(7, "Push", LocalDateTime.of(2027, 1, 4, 7, 30), 1800,
            listOf(SessionExercise(SampleExercises.first { it.id == "pushup" }, listOf(SetEntry(12, 0f, true), SetEntry(10, 0f, false)))), 70)
        val week = mapOf(DayOfWeek.MONDAY to setOf(Muscle.Chest, Muscle.Triceps), DayOfWeek.THURSDAY to setOf(Muscle.Back))
        val (h, w) = WorkoutFile.read(WorkoutFile.write(listOf(session), week), SampleExercises)
        assertEquals(listOf(session), h)
        assertEquals(week, w)
        val days = listOf(FoodDay(monday, listOf(FoodEntry(3, SampleFoods.first(), 1.5f, Meal.Lunch)), 750))
        assertEquals(days, FoodFile.read(FoodFile.write(days)))
    }
}
