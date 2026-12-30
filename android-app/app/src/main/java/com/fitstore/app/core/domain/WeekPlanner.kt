package com.fitstore.app.core.domain

import com.fitstore.app.core.model.Equipment
import com.fitstore.app.core.model.Exercise
import com.fitstore.app.core.model.Motion
import com.fitstore.app.core.model.Muscle
import com.fitstore.app.core.model.PlannedExercise
import com.fitstore.app.core.model.WorkoutPlan
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.IsoFields

/** What the person trains on each day of the week. A day that is missing, or empty, is a rest day. */
typealias WeekPlan = Map<DayOfWeek, Set<Muscle>>

object WeekPlanner {
    /** Pairs people often train together. */
    val Combos: List<Pair<String, Set<Muscle>>> = listOf(
        "Chest and triceps" to setOf(Muscle.Chest, Muscle.Triceps),
        "Back and biceps" to setOf(Muscle.Back, Muscle.Biceps),
        "Legs and glutes" to setOf(Muscle.Legs, Muscle.Glutes),
        "Shoulders and arms" to setOf(Muscle.Shoulders, Muscle.Biceps, Muscle.Triceps),
        "Legs and core" to setOf(Muscle.Legs, Muscle.Core),
        "Full body" to setOf(Muscle.Chest, Muscle.Back, Muscle.Shoulders, Muscle.Legs, Muscle.Core),
    )

    /** The day's name, such as "Chest and triceps" or "Back, biceps and core". */
    fun name(muscles: Set<Muscle>): String {
        if (muscles.isEmpty()) return "Rest day"
        Combos.find { it.second == muscles }?.let { return it.first }
        val words = Muscle.entries.filter { it in muscles }.mapIndexed { i, m -> if (i == 0) m.label else m.label.lowercase() }
        return if (words.size == 1) "${words[0]} day" else words.dropLast(1).joinToString(", ") + " and " + words.last()
    }

    private const val EXERCISES = 6

    /**
     * A workout for [muscles], about six exercises shared out between them. Exercises the live coach can follow come
     * first, and the rest change from week to week so the same day doesn't always repeat.
     */
    fun workout(muscles: Set<Muscle>, library: List<Exercise>, date: LocalDate): WorkoutPlan? {
        if (muscles.isEmpty()) return null
        val groups = Muscle.entries.filter { it in muscles }
        val each = maxOf(1, EXERCISES / groups.size)
        val week = date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
        val picked = groups.flatMap { m ->
            val options = library.filter { it.muscle == m }
            val (coached, other) = options.partition { it.coached }
            fun turn(list: List<Exercise>) = if (list.isEmpty()) list else list.indices.map { list[(it + week) % list.size] }
            (turn(coached) + turn(other)).take(each)
        }
        if (picked.isEmpty()) return null
        val items = picked.mapIndexed { i, e ->
            PlannedExercise(
                e, if (i == 0) 4 else 3,
                when {
                    e.timed -> 40
                    e.motion == Motion.Squat || e.motion == Motion.Lunge || e.motion == Motion.Bridge || e.motion == Motion.Crunch -> 12
                    e.motion == Motion.PullUp -> 6
                    else -> 10
                },
                when (e.equipment) {
                    Equipment.Dumbbells -> 8f
                    Equipment.Barbell -> 20f
                    else -> 0f
                },
            )
        }
        val sets = items.sumOf { it.sets }
        return WorkoutPlan("day-${date}", name(muscles), groups.joinToString(", ") { it.label }, (sets * 2.2f).toInt().coerceAtLeast(10), items)
    }
}
