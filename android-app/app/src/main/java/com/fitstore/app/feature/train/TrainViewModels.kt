package com.fitstore.app.feature.train

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitstore.app.core.data.WearableRepository
import com.fitstore.app.core.data.WorkoutRepository
import com.fitstore.app.core.domain.WeekPlan
import com.fitstore.app.core.domain.WeekPlanner
import com.fitstore.app.core.domain.today
import com.fitstore.app.core.model.Beat
import com.fitstore.app.core.model.Equipment
import com.fitstore.app.core.model.Exercise
import com.fitstore.app.core.model.Muscle
import com.fitstore.app.core.model.SetEntry
import com.fitstore.app.core.model.WorkoutPlan
import com.fitstore.app.core.model.WorkoutSession
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class TrainViewModel @Inject constructor(private val repo: WorkoutRepository) : ViewModel() {
    val plans: List<WorkoutPlan> = repo.plans
    val coached: List<Exercise> = repo.exercises.filter { it.coached }
    val history: StateFlow<List<WorkoutSession>> = repo.history
    val active: StateFlow<WorkoutSession?> = repo.active
    val week: StateFlow<WeekPlan> = repo.week
    fun start(plan: WorkoutPlan) = repo.start(plan)
    fun setDay(day: DayOfWeek, muscles: Set<Muscle>) = repo.setDay(day, muscles)
    val date: StateFlow<LocalDate> = today().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LocalDate.now())
    fun planFor(date: LocalDate): WorkoutPlan? = repo.planFor(date)
    /** A workout for one muscle group or a mix, started from the Train tab. */
    fun workoutFor(muscles: Set<Muscle>): WorkoutPlan? = WeekPlanner.workout(muscles, repo.exercises, LocalDate.now())
    fun count(muscle: Muscle): Int = repo.exercises.count { it.muscle == muscle }
}

data class LibraryFilter(val query: String = "", val muscle: Muscle? = null, val noEquipment: Boolean = false)

@HiltViewModel
class LibraryViewModel @Inject constructor(private val repo: WorkoutRepository) : ViewModel() {
    val filter = MutableStateFlow(LibraryFilter())

    fun find(f: LibraryFilter): List<Exercise> = repo.exercises.filter { e ->
        (f.query.isBlank() || e.name.contains(f.query.trim(), ignoreCase = true)) &&
            (f.muscle == null || e.muscle == f.muscle || f.muscle in e.also) &&
            (!f.noEquipment || e.equipment == Equipment.None)
    }

    fun change(block: (LibraryFilter) -> LibraryFilter) = filter.update(block)
}

@HiltViewModel
class ExerciseViewModel @Inject constructor(handle: SavedStateHandle, private val repo: WorkoutRepository) : ViewModel() {
    val exercise: Exercise? = repo.exercises.find { it.id == handle.get<String>("id") }
    val busy: Boolean get() = repo.active.value != null
    fun start() {
        exercise?.let(repo::startSingle)
    }
}

data class SessionUi(val elapsed: Int = 0, val current: Int = 0, val rest: Int = 0, val restTotal: Int = 90)

@HiltViewModel
class SessionViewModel @Inject constructor(private val repo: WorkoutRepository, wearables: WearableRepository) : ViewModel() {
    val heartRate: StateFlow<Beat?> = wearables.heartRate
    val session: StateFlow<WorkoutSession?> = repo.active
    val ui = MutableStateFlow(SessionUi(current = repo.active.value?.exercises?.indexOfFirst { e -> e.sets.any { !it.done } }?.coerceAtLeast(0) ?: 0))
    private var resting: Job? = null

    init {
        viewModelScope.launch {
            while (true) {
                session.value?.let { s -> ui.update { it.copy(elapsed = Duration.between(s.startedAt, LocalDateTime.now()).seconds.toInt()) } }
                delay(500)
            }
        }
    }

    fun select(i: Int) = ui.update { it.copy(current = i) }

    fun edit(exercise: Int, set: Int, entry: SetEntry) = repo.updateSet(exercise, set, entry)

    fun addSet(exercise: Int) = repo.addSet(exercise)

    fun toggle(exercise: Int, set: Int) {
        val s = session.value ?: return
        val entry = s.exercises[exercise].sets[set]
        repo.updateSet(exercise, set, entry.copy(done = !entry.done))
        val after = session.value ?: return
        if (entry.done || after.setsDone == after.setsTotal) return stopRest()
        if (after.exercises[exercise].sets.all { it.done }) {
            // Move on by itself to the next exercise with work left.
            val next = after.exercises.indices.firstOrNull { it > exercise && after.exercises[it].sets.any { x -> !x.done } }
                ?: after.exercises.indices.first { after.exercises[it].sets.any { x -> !x.done } }
            select(next)
        }
        rest()
    }

    private fun rest() {
        resting?.cancel()
        ui.update { it.copy(rest = REST_SECONDS, restTotal = REST_SECONDS) }
        resting = viewModelScope.launch {
            while (ui.value.rest > 0) {
                delay(1000)
                ui.update { it.copy(rest = (it.rest - 1).coerceAtLeast(0)) }
            }
        }
    }

    fun moreRest() = ui.update { it.copy(rest = it.rest + 15, restTotal = maxOf(it.restTotal, it.rest + 15)) }

    fun stopRest() {
        resting?.cancel()
        ui.update { it.copy(rest = 0) }
    }

    fun finish(): Long? = repo.finish()?.id
    fun discard() = repo.discard()

    private companion object {
        const val REST_SECONDS = 75
    }
}

@HiltViewModel
class SessionReportViewModel @Inject constructor(handle: SavedStateHandle, repo: WorkoutRepository) : ViewModel() {
    val session: WorkoutSession? = repo.history.value.find { it.id == handle.get<String>("id")?.toLongOrNull() }

    /** Lifted weight compared with the last session of the same name, when there is one. */
    val change: Int? = session?.let { s ->
        repo.history.value.filter { it.name == s.name && it.startedAt < s.startedAt }.maxByOrNull { it.startedAt }?.let { s.volumeKg - it.volumeKg }
    }
}
