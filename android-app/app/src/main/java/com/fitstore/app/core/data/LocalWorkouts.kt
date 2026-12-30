package com.fitstore.app.core.data

import android.content.Context
import android.util.Log
import com.fitstore.app.core.domain.WeekPlan
import com.fitstore.app.core.domain.WeekPlanner
import com.fitstore.app.core.model.Exercise
import com.fitstore.app.core.model.Muscle
import com.fitstore.app.core.model.PlannedExercise
import com.fitstore.app.core.model.SessionExercise
import com.fitstore.app.core.model.SetEntry
import com.fitstore.app.core.model.WorkoutPlan
import com.fitstore.app.core.model.WorkoutSession
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** Workouts, starting empty, and the week plan. Both are kept in a file on this phone. */
@Singleton
class LocalWorkoutRepository @Inject constructor(
    @ApplicationContext context: Context,
    @AppScope scope: CoroutineScope,
    private val account: AccountRepository,
    private val body: BodyRepository,
) : WorkoutRepository {
    private val file = JsonFile(context, "workouts.json", scope)
    private val ids = AtomicLong(System.currentTimeMillis())
    override val exercises = SampleExercises
    override val plans = SamplePlans

    override val history = MutableStateFlow<List<WorkoutSession>>(emptyList())
    override val active = MutableStateFlow<WorkoutSession?>(null)
    override val week = MutableStateFlow<WeekPlan>(emptyMap())

    init {
        file.read()?.let { text ->
            runCatching { WorkoutFile.read(text, exercises) }
                .onSuccess { (h, w) -> history.value = h; week.value = w }
                .onFailure { Log.w("Workouts", "Saved workouts could not be read", it) }
        }
        // The next person to sign in on this phone starts fresh.
        scope.launch {
            account.step.collect { step ->
                if (step == AuthStep.SignedOut && (history.value.isNotEmpty() || week.value.isNotEmpty())) {
                    active.value = null
                    history.value = emptyList()
                    week.value = emptyMap()
                    save()
                }
            }
        }
    }

    private fun save() = file.write(WorkoutFile.write(history.value, week.value))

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
        save()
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
        save()
        body.trained(session)
    }

    override fun setDay(day: DayOfWeek, muscles: Set<Muscle>) {
        week.update { if (muscles.isEmpty()) it - day else it + (day to muscles) }
        save()
    }

    override fun planFor(date: LocalDate): WorkoutPlan? = week.value[date.dayOfWeek]?.let { WeekPlanner.workout(it, exercises, date) }
}

/** The saved format. Exercises are kept by id, so a renamed one still loads. */
object WorkoutFile {
    fun write(history: List<WorkoutSession>, week: WeekPlan): String = JSONObject()
        .put("version", 1)
        .put("history", JSONArray(history.take(500).map { s ->
            JSONObject().put("id", s.id).put("name", s.name).put("startedAt", s.startedAt.toString()).put("seconds", s.seconds).put("bodyWeightKg", s.bodyWeightKg)
                .put("exercises", JSONArray(s.exercises.map { e ->
                    JSONObject().put("id", e.exercise.id).put("sets", JSONArray(e.sets.map { JSONObject().put("reps", it.reps).put("kg", it.weightKg.toDouble()).put("done", it.done) }))
                }))
        }))
        .put("week", JSONObject(week.entries.associate { (day, muscles) -> day.name to JSONArray(muscles.map { it.name }) }))
        .toString()

    fun read(text: String, library: List<Exercise>): Pair<List<WorkoutSession>, WeekPlan> {
        val json = JSONObject(text)
        val byId = library.associateBy { it.id }
        val history = json.optJSONArray("history")?.let { list ->
            List(list.length()) { list.getJSONObject(it) }.mapNotNull { s ->
                val items = s.getJSONArray("exercises").let { ex -> List(ex.length()) { ex.getJSONObject(it) } }.mapNotNull { e ->
                    val exercise = byId[e.getString("id")] ?: return@mapNotNull null
                    val sets = e.getJSONArray("sets").let { a -> List(a.length()) { a.getJSONObject(it) } }
                    SessionExercise(exercise, sets.map { SetEntry(it.getInt("reps"), it.getDouble("kg").toFloat(), it.getBoolean("done")) })
                }
                if (items.isEmpty()) null
                else WorkoutSession(s.getLong("id"), s.getString("name"), LocalDateTime.parse(s.getString("startedAt")), s.getInt("seconds"), items, s.getInt("bodyWeightKg"))
            }
        }.orEmpty()
        val week = json.optJSONObject("week")?.let { w ->
            DayOfWeek.entries.filter { w.has(it.name) }.associateWith { day ->
                val a = w.getJSONArray(day.name)
                List(a.length()) { a.getString(it) }.mapNotNull { name -> Muscle.entries.find { it.name == name } }.toSet()
            }.filterValues { it.isNotEmpty() }
        }.orEmpty()
        return history to week
    }
}
