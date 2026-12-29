package com.fitstore.app.core.data

import com.fitstore.app.core.model.Exercise
import com.fitstore.app.core.model.PlannedExercise
import com.fitstore.app.core.model.SessionExercise
import com.fitstore.app.core.model.SetEntry
import com.fitstore.app.core.model.WorkoutPlan
import com.fitstore.app.core.model.WorkoutSession
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

@Singleton
class SampleWorkoutRepository @Inject constructor(private val account: AccountRepository, private val body: BodyRepository) : WorkoutRepository {
    private val ids = AtomicLong(100)
    override val exercises = SampleExercises
    override val plans = SamplePlans

    private fun past(id: Long, plan: WorkoutPlan, daysAgo: Long, hour: Int, minutes: Int) = WorkoutSession(
        id, plan.name, LocalDateTime.now().minusDays(daysAgo).withHour(hour).withMinute(12), minutes * 60,
        plan.exercises.map { p -> SessionExercise(p.exercise, List(p.sets) { SetEntry(p.reps, p.weightKg, true) }) }, 70,
    )

    override val history = MutableStateFlow(
        listOf(past(3, SamplePlans[1], 1, 7, 41), past(2, SamplePlans[3], 3, 19, 22), past(1, SamplePlans[0], 5, 7, 44)),
    )
    override val active = MutableStateFlow<WorkoutSession?>(null)

    private fun begin(name: String, items: List<PlannedExercise>) {
        active.value = WorkoutSession(
            ids.getAndIncrement(), name, LocalDateTime.now(), 0,
            items.map { p -> SessionExercise(p.exercise, List(p.sets) { SetEntry(p.reps, p.weightKg) }) },
            account.profile.value.weightKg,
        )
    }

    override fun start(plan: WorkoutPlan) = begin(plan.name, plan.exercises)

    override fun startSingle(exercise: Exercise) {
        val planned = plans.flatMap { it.exercises }.find { it.exercise.id == exercise.id }
        begin(exercise.name, listOf(planned ?: PlannedExercise(exercise, 3, if (exercise.timed) 30 else 10, 0f)))
    }

    private fun changeSets(exercise: Int, block: (List<SetEntry>) -> List<SetEntry>) = active.update { s ->
        s?.copy(exercises = s.exercises.mapIndexed { i, e -> if (i == exercise) e.copy(sets = block(e.sets)) else e })
    }

    override fun updateSet(exercise: Int, set: Int, entry: SetEntry) = changeSets(exercise) { sets -> sets.mapIndexed { i, old -> if (i == set) entry else old } }

    override fun addSet(exercise: Int) = changeSets(exercise) { sets -> sets + (sets.lastOrNull()?.copy(done = false) ?: SetEntry(10, 0f)) }

    override fun finish(): WorkoutSession? {
        val current = active.value ?: return null
        active.value = null
        if (current.setsDone == 0) return null
        val done = current.copy(seconds = Duration.between(current.startedAt, LocalDateTime.now()).seconds.toInt().coerceAtLeast(1))
        history.update { listOf(done) + it }
        body.trained(done)
        return done
    }

    override fun discard() {
        active.value = null
    }

    override fun saveCoached(exercise: Exercise, reps: Int, seconds: Int) {
        if (reps <= 0) return
        val now = LocalDateTime.now()
        val session = WorkoutSession(
            ids.getAndIncrement(), "${exercise.name} with form coach", now.minusSeconds(seconds.toLong()), seconds,
            listOf(SessionExercise(exercise, listOf(SetEntry(reps, 0f, true)))), account.profile.value.weightKg,
        )
        history.update { listOf(session) + it }
        body.trained(session)
    }
}
