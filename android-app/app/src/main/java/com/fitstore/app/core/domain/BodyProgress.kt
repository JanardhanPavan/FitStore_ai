package com.fitstore.app.core.domain

import com.fitstore.app.core.model.BodyRecord
import com.fitstore.app.core.model.Muscle
import com.fitstore.app.core.model.Physique
import com.fitstore.app.core.model.Profile
import com.fitstore.app.core.model.TrainedDay
import com.fitstore.app.core.model.WorkoutSession
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.exp
import kotlin.math.pow

/** The figure to draw, with how far each muscle is on the way to a muscular build (0 to 1) and the sets behind it. */
data class BodyNow(val figure: Physique, val level: Map<Muscle, Float>, val sets: Map<Muscle, Float>)

/**
 * Decides how the figure looks. It always shows the person in good shape, never their shape today,
 * and each muscle moves from there towards a muscular build as they train it. This is a picture of
 * progress to keep people going, not a measurement.
 */
object BodyProgress {
    private const val PACE = 420f
    /** The share of the levelling curve that counts as fully built: about six months of steady training. */
    private const val BUILT = 0.5f
    /** Sets past this in one day add nothing. */
    private const val DAY_LIMIT = 10f
    private const val HOLDS_DAYS = 21L
    private const val HALF_LOST_DAYS = 90f

    fun now(profile: Profile, record: BodyRecord, today: LocalDate): BodyNow {
        val own = Physique.fromStats(profile.weightKg, profile.heightCm)
        val level = Muscle.entries.associateWith { level(it, record.trained, today) }.filterValues { it > 0f }
        val sets = Muscle.entries.associateWith { m -> record.trained.sumOf { (it.sets[m] ?: 0f).toDouble() }.toFloat() }.filterValues { it > 0f }
        return BodyNow(own.fit.towards(goal(profile)) { level[it] ?: 0f }, level, sets)
    }

    /** The muscular body at the target weight, which the figure builds towards. */
    fun goal(p: Profile): Physique = Physique.fromStats(p.weightKg, p.heightCm).muscularAt(p.goalKg, p.heightCm)

    private fun level(muscle: Muscle, days: List<TrainedDay>, today: LocalDate): Float {
        var work = 0f
        var last: LocalDate? = null
        fun rest(until: LocalDate) {
            val idle = last?.let { ChronoUnit.DAYS.between(it, until) } ?: return
            if (idle > HOLDS_DAYS) work *= 0.5f.pow((idle - HOLDS_DAYS) / HALF_LOST_DAYS)
        }
        days.sortedBy { it.date }.forEach { day ->
            val sets = day.sets[muscle] ?: return@forEach
            rest(day.date)
            work += sets.coerceAtMost(DAY_LIMIT)
            last = day.date
        }
        rest(today)
        return ((1f - exp(-work / PACE)) / BUILT).coerceAtMost(1f)
    }

    fun sets(session: WorkoutSession): Map<Muscle, Float> = buildMap {
        session.exercises.forEach { e ->
            val done = e.sets.count { it.done }.toFloat()
            if (done > 0) {
                merge(e.exercise.muscle, done, Float::plus)
                e.exercise.also.forEach { merge(it, done / 2, Float::plus) }
            }
        }
    }
}
