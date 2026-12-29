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

    fun begin(mode: CoachMode) {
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
        state.update { it.copy(pose = pose, reading = reading, seconds = ((SystemClock.elapsedRealtime() - startedAt) / 1000).toInt()) }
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
        if (!wasDemo) workouts.saveCoached(exercise, count, s.seconds.coerceAtLeast(1))
        state.update { it.copy(mode = CoachMode.Summary, pose = null) }
    }

    val isDemo: Boolean get() = wasDemo
}
