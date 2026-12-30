package com.fitstore.app.feature.coach

import android.os.SystemClock
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitstore.app.core.data.SettingsRepository
import com.fitstore.app.core.data.WorkoutRepository
import com.fitstore.app.core.domain.CoachReading
import com.fitstore.app.core.domain.FormCoach
import com.fitstore.app.core.domain.Joint
import com.fitstore.app.core.domain.Motions
import com.fitstore.app.core.domain.PoseFrame
import com.fitstore.app.core.model.Exercise
import com.fitstore.app.core.model.Motion
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class CoachMode { Intro, Camera, Demo, Summary }

data class CoachState(
    val mode: CoachMode = CoachMode.Intro,
    val reading: CoachReading = CoachReading(),
    val pose: PoseFrame? = null,
    val frontCamera: Boolean = true,
    val seconds: Int = 0,
    val problem: String? = null,
    /** Inside a workout: "Set 2 of 4, 6 of 10 reps". Null when the coach runs on its own. */
    val set: String? = null,
    /** Sets the coach ticked off in the workout during this round. */
    val setsTicked: Int = 0,
)

@HiltViewModel
class CoachViewModel @Inject constructor(handle: SavedStateHandle, private val workouts: WorkoutRepository, private val settings: SettingsRepository) : ViewModel() {
    val exercise: Exercise = workouts.exercises.find { it.id == handle.get<String>("id") && it.coached } ?: workouts.exercises.first { it.coached }
    val state = MutableStateFlow(CoachState())
    val voice = settings.settings.map { it.voiceCues }
    private var coach = FormCoach(exercise.motion)
    val watched: Triple<Joint, Joint, Joint>? = coach.watched
    private var startedAt = 0L
    private var demo: Job? = null
    private var wasDemo = false

    /** The exercise's place in the running workout, when it has sets left. Its sets then fill in by themselves. */
    private val linked: Int? get() = workouts.active.value?.exercises?.indexOfFirst { e -> e.exercise.id == exercise.id && e.sets.any { !it.done } }?.takeIf { it >= 0 }
    /** Reps or seconds already written into finished sets during this round. */
    private var used = 0

    val inWorkout: Boolean get() = workouts.active.value?.exercises?.any { it.exercise.id == exercise.id } == true

    private fun counted(r: CoachReading) = if (exercise.timed) r.holdSeconds else r.reps

    /** Writes [count] into the next open set of this exercise and ticks it. Returns false when none is left. */
    private fun tick(count: Int): Boolean {
        val index = linked ?: return false
        val sets = workouts.active.value?.exercises?.get(index)?.sets ?: return false
        val open = sets.indexOfFirst { !it.done }.takeIf { it >= 0 } ?: return false
        workouts.updateSet(index, open, sets[open].copy(reps = count, done = true))
        return true
    }

    private fun setLabel(r: CoachReading): String? {
        val session = workouts.active.value ?: return null
        val e = session.exercises.find { it.exercise.id == exercise.id } ?: return null
        val open = e.sets.indexOfFirst { !it.done }
        if (open < 0) return "All ${e.sets.size} sets done"
        val unit = if (exercise.timed) "seconds" else "reps"
        return "Set ${open + 1} of ${e.sets.size}, ${counted(r) - used} of ${e.sets[open].reps} $unit"
    }

    fun begin(mode: CoachMode) {
        used = 0
        coach = FormCoach(exercise.motion)
        startedAt = SystemClock.elapsedRealtime()
        wasDemo = mode == CoachMode.Demo
        state.update { CoachState(mode = mode, frontCamera = it.frontCamera) }
        demo?.cancel()
        if (mode == CoachMode.Demo) demo = viewModelScope.launch { playDemo() }
    }

    /** Called for every camera picture, with joint positions only. */
    fun onPose(pose: PoseFrame?, timeMs: Long) {
        val mode = state.value.mode
        if (mode != CoachMode.Camera && mode != CoachMode.Demo) return
        val reading = coach.onFrame(pose ?: PoseFrame(emptyMap()), timeMs)
        var ticked = 0
        // In a workout the set ticks itself off once its target is reached, and the count starts again for the next set.
        if (mode == CoachMode.Camera) {
            val index = linked
            val target = index?.let { i -> workouts.active.value?.exercises?.get(i)?.sets?.firstOrNull { !it.done }?.reps }
            val now = counted(reading) - used
            if (target != null && now >= target && tick(now)) {
                used += now
                ticked = 1
            }
        }
        state.update {
            it.copy(
                pose = pose, reading = reading, seconds = ((SystemClock.elapsedRealtime() - startedAt) / 1000).toInt(),
                set = if (mode == CoachMode.Camera) setLabel(reading) else null, setsTicked = it.setsTicked + ticked,
            )
        }
    }

    private suspend fun playDemo() {
        val start = SystemClock.elapsedRealtime()
        while (true) {
            val now = SystemClock.elapsedRealtime()
            val phase = (now - start) / 3200f
            // Every third rep stops short, to show what a correction looks like.
            val reach = if (phase.toInt() % 3 == 2 && exercise.motion != Motion.Plank) 0.55f else 1f
            onPose(Motions.frame(exercise.motion, Motions.wave(phase % 1f) * reach), now)
            delay(33)
        }
    }

    fun flip() = state.update { it.copy(frontCamera = !it.frontCamera) }
    fun toggleVoice() = settings.update { it.copy(voiceCues = !it.voiceCues) }
    fun cameraFailed() = state.update { it.copy(mode = CoachMode.Intro, problem = "The camera did not start. Close other apps that use it and try again, or watch the demo.") }
    fun denied() = state.update { it.copy(problem = "Form coach needs the camera to see your joints. You can allow it in your phone's settings, or watch the demo.") }

    fun finish() {
        demo?.cancel()
        val s = state.value
        val count = if (exercise.timed) s.reading.holdSeconds else s.reading.reps
        // Demo reps belong to the demo figure, so they never reach your history.
        if (!wasDemo) {
            if (inWorkout) {
                // The reps after the last full set still count, as a shorter set.
                val rest = count - used
                if (rest > 0 && tick(rest)) used += rest
            } else {
                workouts.saveCoached(exercise, count, s.seconds.coerceAtLeast(1))
            }
        }
        state.update { it.copy(mode = CoachMode.Summary, pose = null) }
    }

    val isDemo: Boolean get() = wasDemo
}
