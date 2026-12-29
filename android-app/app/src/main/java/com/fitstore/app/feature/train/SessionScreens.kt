package com.fitstore.app.feature.train

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitstore.app.core.designsystem.ChipRow
import com.fitstore.app.core.designsystem.ButtonKind
import com.fitstore.app.core.designsystem.ContentMaxWidth
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.FitScreen
import com.fitstore.app.core.designsystem.GlassButton
import com.fitstore.app.core.designsystem.GlassCard
import com.fitstore.app.core.designsystem.GlassChip
import com.fitstore.app.core.designsystem.GlassIconButton
import com.fitstore.app.core.designsystem.GlassSheet
import com.fitstore.app.core.designsystem.ListRow
import com.fitstore.app.core.designsystem.MessageState
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.PoseFigure
import com.fitstore.app.core.designsystem.ProgressLine
import com.fitstore.app.core.designsystem.RingValue
import com.fitstore.app.core.designsystem.Rings
import com.fitstore.app.core.designsystem.SampleNote
import com.fitstore.app.core.designsystem.SectionHeader
import com.fitstore.app.core.designsystem.Space
import com.fitstore.app.core.designsystem.Stat
import com.fitstore.app.core.designsystem.StatRow
import com.fitstore.app.core.designsystem.Stepper
import com.fitstore.app.core.designsystem.Tag
import com.fitstore.app.core.designsystem.floatingGlass
import com.fitstore.app.core.domain.clock
import com.fitstore.app.core.domain.dayOf
import com.fitstore.app.core.domain.grouped
import com.fitstore.app.core.domain.kg
import com.fitstore.app.core.domain.timeOf
import com.fitstore.app.core.model.Exercise
import com.fitstore.app.core.model.SetEntry
import com.fitstore.app.navigation.Navigator
import com.fitstore.app.navigation.Routes
import kotlin.math.abs

@Composable
fun SessionScreen(go: Navigator, vm: SessionViewModel = hiltViewModel()) {
    val session by vm.session.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val beat by vm.heartRate.collectAsStateWithLifecycle()
    var ending by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    var wasResting by remember { mutableStateOf(false) }
    LaunchedEffect(ui.rest) {
        if (wasResting && ui.rest == 0) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        wasResting = ui.rest > 0
    }
    val s = session
    val finish = {
        val id = vm.finish()
        if (id == null) go.back() else go.replace(Routes.sessionReport(id))
    }
    BackHandler(ending) { ending = false }
    FitScreen(
        Pillar.Train,
        s?.name ?: "Workout",
        onBack = go::back,
        actions = { if (s != null) GlassButton("Finish", { if (s.setsDone == s.setsTotal) finish() else ending = true }, kind = if (s.setsDone == s.setsTotal) ButtonKind.Primary else ButtonKind.Glass) },
        overlay = {
            AnimatedVisibility(ui.rest > 0 && !ending, Modifier.align(Alignment.BottomCenter)) {
                Row(
                    Modifier.navigationBarsPadding().padding(Space.gutter).widthIn(max = ContentMaxWidth).fillMaxWidth().floatingGlass(RoundedCornerShape(34.dp)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Rings(listOf(RingValue(ui.rest / ui.restTotal.toFloat(), Fit.accent)), "Rest timer", Modifier.size(56.dp), stroke = 6.dp)
                    Column(Modifier.weight(1f)) {
                        Text(clock(ui.rest), style = Fit.type.displaySmall, color = Fit.colors.text)
                        Text("Rest", style = Fit.type.labelMedium, color = Fit.colors.textMuted)
                    }
                    GlassButton("+15 s", vm::moreRest, kind = ButtonKind.Glass)
                    GlassIconButton(FitIcons.Forward, "Skip rest", vm::stopRest, floating = false, fill = Fit.accent, tint = Fit.colors.onAccent)
                }
            }
            GlassSheet(ending, "Finish now?", { ending = false }) {
                val left = (s?.setsTotal ?: 0) - (s?.setsDone ?: 0)
                Text(if (s?.setsDone == 0) "No sets are ticked yet, so there is nothing to save." else "$left sets are still open. Your report will include the ones you did.", style = Fit.type.bodyLarge, color = Fit.colors.textMuted)
                if (s?.setsDone != 0) GlassButton("Finish and see report", { ending = false; finish() }, Modifier.fillMaxWidth())
                GlassButton("Keep training", { ending = false }, Modifier.fillMaxWidth(), ButtonKind.Glass)
                GlassButton("Discard workout", { ending = false; vm.discard(); go.back() }, Modifier.fillMaxWidth(), ButtonKind.Danger)
            }
        },
    ) {
        if (s == null) {
            item { MessageState(FitIcons.Dumbbell, "No workout running", "Pick a plan and it opens here.", action = "Choose a workout", onAction = go::back) }
            return@FitScreen
        }
        val index = ui.current.coerceIn(s.exercises.indices)
        val current = s.exercises[index]
        item(key = "clock") {
            Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
                StatRow {
                    Stat(clock(ui.elapsed), "Time", Modifier.weight(1.4f), large = true)
                    Stat("${s.setsDone}/${s.setsTotal}", "Sets", Modifier.weight(1f))
                    Stat("${s.copy(seconds = ui.elapsed).calories}", "Est. burned", Modifier.weight(1f), unit = "kcal")
                }
                ProgressLine(s.setsDone / s.setsTotal.toFloat())
                beat?.let { Tag("${it.bpm} bpm", color = Fit.colors.danger, icon = FitIcons.HeartPulse) }
            }
        }
        item(key = "tabs") {
            ChipRow {
                s.exercises.forEachIndexed { i, e -> GlassChip(e.exercise.name, i == index, { vm.select(i) }, icon = if (e.sets.all { it.done }) FitIcons.Check else null) }
            }
        }
        item(key = "figure") {
            GlassCard(padding = PaddingValues(start = 20.dp, end = 10.dp, top = 10.dp, bottom = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(current.exercise.name, style = Fit.type.headlineMedium, color = Fit.colors.text)
                        Text(current.exercise.steps[1], style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                        if (current.exercise.coached) GlassButton("Coach me", { go.to(Routes.coach(current.exercise.id)) }, kind = ButtonKind.Glass, icon = FitIcons.Camera)
                    }
                    PoseFigure(current.exercise, Modifier.size(136.dp))
                }
            }
        }
        items(current.sets.size, key = { "set-$index-$it" }) { i ->
            SetRow(current.exercise, i, current.sets[i], { vm.edit(index, i, it) }) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                vm.toggle(index, i)
            }
        }
        item(key = "add") { GlassButton("Add a set", { vm.addSet(index) }, Modifier.fillMaxWidth(), ButtonKind.Glass, FitIcons.Plus) }
        if (ui.rest > 0) item(key = "space") { Box(Modifier.size(90.dp)) }
    }
}

@Composable
private fun SetRow(e: Exercise, i: Int, set: SetEntry, onChange: (SetEntry) -> Unit, onDone: () -> Unit) {
    val step = if (e.timed) 5 else 1
    GlassCard(tint = if (set.done) Fit.accent.copy(alpha = 0.16f) else Color.Transparent, padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${i + 1}", Modifier.width(22.dp), style = Fit.type.titleLarge, color = Fit.colors.textMuted)
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Stepper("${set.reps}", if (e.timed) "seconds" else "reps", { onChange(set.copy(reps = (set.reps + it * step).coerceIn(step, 300))) }, valueWidth = 36.dp, buttonSize = 40.dp)
                    Text(if (e.timed) "seconds" else "reps", style = Fit.type.labelSmall, color = Fit.colors.textMuted)
                }
                if (set.weightKg > 0) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Stepper(kg(set.weightKg), "weight", { onChange(set.copy(weightKg = (set.weightKg + it * 2.5f).coerceIn(2.5f, 300f))) }, valueWidth = 44.dp, buttonSize = 40.dp)
                        Text("kg", style = Fit.type.labelSmall, color = Fit.colors.textMuted)
                    }
                }
            }
            GlassIconButton(
                FitIcons.Check, if (set.done) "Set ${i + 1} done, tap to undo" else "Mark set ${i + 1} done", onDone,
                floating = false, fill = if (set.done) Fit.accent else Color.Transparent, tint = if (set.done) Fit.colors.onAccent else Fit.colors.text,
            )
        }
    }
}

@Composable
fun SessionReportScreen(go: Navigator, vm: SessionReportViewModel = hiltViewModel()) {
    val s = vm.session
    FitScreen(Pillar.Train, "Session report", onBack = go::back, bottomAction = { GlassButton("Done", go::back, Modifier.weight(1f)) }) {
        if (s == null) {
            item { MessageState(FitIcons.Chart, "Report not found", "It may have been removed.") }
            return@FitScreen
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(s.name, style = Fit.type.headlineLarge, color = Fit.colors.text)
                Text("${dayOf(s.startedAt.toLocalDate())}, ${timeOf(s.startedAt)}", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
            }
        }
        item {
            GlassCard(tint = Fit.accent.copy(alpha = 0.12f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Rings(listOf(RingValue(s.setsDone / s.setsTotal.toFloat(), Fit.accent)), "${s.setsDone} of ${s.setsTotal} sets done", Modifier.size(128.dp), stroke = 14.dp) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${s.calories}", style = Fit.type.displaySmall, color = Fit.colors.text)
                            Text("kcal, est.", style = Fit.type.labelSmall, color = Fit.colors.textMuted)
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Stat(clock(s.seconds), "Time")
                        Stat("${s.setsDone}/${s.setsTotal}", "Sets done")
                    }
                }
                StatRow {
                    Stat(grouped(s.reps), "Reps", Modifier.weight(1f))
                    Stat(grouped(s.volumeKg), "Total lifted", Modifier.weight(1f), unit = "kg")
                }
            }
        }
        vm.change?.takeIf { it != 0 }?.let { diff ->
            item { GlassCard { Text("You lifted ${grouped(abs(diff))} kg ${if (diff > 0) "more" else "less"} than last time.", style = Fit.type.titleMedium, color = Fit.colors.text) } }
        }
        if (s.setsByMuscle.isNotEmpty()) {
            item { SectionHeader("What you worked") }
            item {
                GlassCard {
                    val most = s.setsByMuscle.first().second.toFloat()
                    s.setsByMuscle.forEach { (muscle, sets) ->
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row {
                                Text(muscle.label, Modifier.weight(1f), style = Fit.type.titleSmall, color = Fit.colors.text)
                                Text("$sets ${if (sets == 1) "set" else "sets"}", style = Fit.type.labelMedium, color = Fit.colors.textMuted)
                            }
                            ProgressLine(sets / most)
                        }
                    }
                }
            }
        }
        item { SectionHeader("Exercises") }
        item {
            GlassCard {
                s.exercises.forEach { e ->
                    val done = e.sets.filter { it.done }
                    ListRow(
                        e.exercise.name,
                        detail = if (done.isEmpty()) "Skipped" else done.joinToString(", ") { if (e.exercise.timed) "${it.reps} s" else if (it.weightKg > 0) "${it.reps} x ${kg(it.weightKg)} kg" else "${it.reps}" },
                        leading = { PoseFigure(e.exercise, Modifier.size(48.dp), moving = false) },
                    )
                }
            }
        }
        item { SampleNote("Calories are an estimate from time, effort and body weight.") }
    }
}
