package com.fitstore.app.feature.train

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitstore.app.core.designsystem.bleed
import com.fitstore.app.core.designsystem.ChipRow
import com.fitstore.app.core.designsystem.BodyFigure
import com.fitstore.app.core.designsystem.ButtonKind
import com.fitstore.app.core.designsystem.Chevron
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.FitScreen
import com.fitstore.app.core.designsystem.GlassButton
import com.fitstore.app.core.designsystem.GlassCard
import com.fitstore.app.core.designsystem.GlassChip
import com.fitstore.app.core.designsystem.GlassField
import com.fitstore.app.core.designsystem.GlassIconButton
import com.fitstore.app.core.designsystem.GlassSheet
import com.fitstore.app.core.designsystem.IconBadge
import com.fitstore.app.core.designsystem.ListRow
import com.fitstore.app.core.designsystem.MessageState
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.LocalPhysique
import com.fitstore.app.core.designsystem.MuscleKey
import com.fitstore.app.core.designsystem.PoseFigure
import com.fitstore.app.core.designsystem.SectionHeader
import com.fitstore.app.core.designsystem.Space
import com.fitstore.app.core.designsystem.Tag
import com.fitstore.app.core.domain.dayOf
import com.fitstore.app.core.domain.grouped
import com.fitstore.app.core.domain.kg
import com.fitstore.app.core.model.Muscle
import com.fitstore.app.core.model.PlannedExercise
import com.fitstore.app.core.model.WorkoutPlan
import com.fitstore.app.navigation.Navigator
import com.fitstore.app.navigation.Routes

fun target(p: PlannedExercise): String = when {
    p.exercise.timed -> "${p.sets} x ${p.reps} sec"
    p.weightKg > 0 -> "${p.sets} x ${p.reps}, ${kg(p.weightKg)} kg"
    else -> "${p.sets} x ${p.reps}"
}

@Composable
fun TrainScreen(go: Navigator, vm: TrainViewModel = hiltViewModel()) {
    val history by vm.history.collectAsStateWithLifecycle()
    val active by vm.active.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf<WorkoutPlan?>(null) }
    var shown by remember { mutableStateOf(vm.plans.first()) }
    FitScreen(
        Pillar.Train,
        "Train",
        tab = true,
        actions = { GlassIconButton(FitIcons.Search, "Find an exercise", { go.to(Routes.LIBRARY) }) },
        overlay = {
            GlassSheet(open != null, shown.name, { open = null }) {
                Text("${shown.focus}. About ${shown.minutes} minutes.", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                shown.exercises.forEach { p ->
                    ListRow(p.exercise.name, detail = target(p), leading = { PoseFigure(p.exercise, Modifier.size(52.dp), moving = false) })
                }
                if (active != null) {
                    Text("${active?.name} is still in progress. Finish it before starting another.", style = Fit.type.bodySmall, color = Fit.colors.warning)
                    GlassButton("Continue ${active?.name}", { open = null; go.to(Routes.SESSION) }, Modifier.fillMaxWidth())
                } else {
                    GlassButton("Start ${shown.name.lowercase()}", { vm.start(shown); open = null; go.to(Routes.SESSION) }, Modifier.fillMaxWidth(), icon = FitIcons.Play)
                }
            }
        },
    ) {
        active?.let { s ->
            item(key = "active") {
                GlassCard(onClick = { go.to(Routes.SESSION) }, tint = Fit.accent.copy(alpha = 0.18f)) {
                    ListRow("Continue ${s.name.lowercase()}", detail = "${s.setsDone} of ${s.setsTotal} sets done", leading = { IconBadge(FitIcons.Timer, Fit.accent) }, trailing = { Chevron() })
                }
            }
        }
        item(key = "coach") {
            GlassCard(tint = Fit.accent.copy(alpha = 0.12f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Form coach", style = Fit.type.headlineMedium, color = Fit.colors.text)
                        Text("Prop up your phone. It counts reps and corrects your form out loud.", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                    }
                    PoseFigure(vm.coached.first(), Modifier.size(104.dp), name = "the form coach")
                }
                LazyRow(Modifier.bleed(18.dp), contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    items(vm.coached, key = { it.id }) { e -> GlassChip(e.name, false, { go.to(Routes.coach(e.id)) }) }
                }
            }
        }
        item(key = "body") {
            GlassCard(onClick = { go.to(Routes.BODY) }) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    BodyFigure(LocalPhysique.current, "Your figure", Modifier.height(112.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("My body", style = Fit.type.titleLarge, color = Fit.colors.text)
                        Text("See yourself in shape, and more muscular with every workout", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                    }
                    Chevron()
                }
            }
        }
        item(key = "plans-title") { SectionHeader("Workouts") }
        items(vm.plans, key = { it.id }) { p ->
            GlassCard(onClick = { shown = p; open = p }, padding = PaddingValues(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(p.name, style = Fit.type.titleLarge, color = Fit.colors.text)
                        Text(p.focus, style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                        Text("${p.minutes} min, ${p.totalSets} sets", style = Fit.type.labelMedium, color = Fit.accent)
                    }
                    PoseFigure(p.exercises.first().exercise, Modifier.size(80.dp), moving = false, name = p.name)
                }
            }
        }
        item(key = "library") {
            GlassCard(onClick = { go.to(Routes.LIBRARY) }) {
                ListRow("Exercise library", detail = "See how each move is done", leading = { IconBadge(FitIcons.Dumbbell, Fit.accent) }, trailing = { Chevron() })
            }
        }
        item(key = "history-title") { SectionHeader("Recent sessions") }
        if (history.isEmpty()) item(key = "none") { MessageState(FitIcons.Dumbbell, "No sessions yet", "Finish a workout and its report lands here.") }
        items(history, key = { "h${it.id}" }) { s ->
            GlassCard(onClick = { go.to(Routes.sessionReport(s.id)) }, padding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)) {
                ListRow(s.name, detail = listOfNotNull(dayOf(s.startedAt.toLocalDate()), "${(s.seconds + 59) / 60} min", if (s.volumeKg > 0) "${grouped(s.volumeKg)} kg lifted" else "${s.reps} reps").joinToString(", "), trailing = {
                    Text("${s.calories} kcal", style = Fit.type.titleSmall, color = Fit.accent)
                    Box(Modifier.width(2.dp))
                    Chevron()
                })
            }
        }
    }
}

@Composable
fun LibraryScreen(go: Navigator, vm: LibraryViewModel = hiltViewModel()) {
    val f by vm.filter.collectAsStateWithLifecycle()
    val found = remember(f) { vm.find(f) }
    FitScreen(Pillar.Train, "Exercise library", onBack = go::back) {
        item(key = "search") {
            GlassField(f.query, { q -> vm.change { it.copy(query = q) } }, "Search exercises", hint = "Squat, row, plank", icon = FitIcons.Search, showLabel = false, keyboard = KeyboardOptions(imeAction = ImeAction.Search))
        }
        item(key = "filters") {
            ChipRow {
                GlassChip("No equipment", f.noEquipment, { vm.change { it.copy(noEquipment = !it.noEquipment) } })
                Muscle.entries.forEach { m -> GlassChip(m.label, f.muscle == m, { vm.change { it.copy(muscle = if (it.muscle == m) null else m) } }) }
            }
        }
        if (found.isEmpty()) item(key = "none") { MessageState(FitIcons.Search, "No exercise matches", "Loosen a filter or try another word.", action = "Clear filters", onAction = { vm.change { LibraryFilter() } }) }
        items(found, key = { it.id }) { e ->
            GlassCard(Modifier.animateItem(), onClick = { go.to(Routes.exercise(e.id)) }, padding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
                ListRow(
                    e.name, detail = "${e.muscle.label}, ${e.equipment.label.replaceFirstChar { it.lowercase() }}",
                    leading = { PoseFigure(e, Modifier.size(60.dp), moving = false) },
                    trailing = { if (e.coached) Tag("Form coach"); Chevron() },
                )
            }
        }
    }
}

@Composable
fun ExerciseScreen(go: Navigator, vm: ExerciseViewModel = hiltViewModel()) {
    val e = vm.exercise
    FitScreen(
        Pillar.Train,
        e?.name.orEmpty(),
        onBack = go::back,
        bottomAction = if (e == null) null else {
            {
                if (e.coached) GlassButton("Coach me", { go.to(Routes.coach(e.id)) }, Modifier.weight(1f), ButtonKind.Glass, FitIcons.Camera)
                GlassButton(if (vm.busy) "Open workout" else "Log sets", { if (!vm.busy) vm.start(); go.to(Routes.SESSION) }, Modifier.weight(1f))
            }
        },
    ) {
        if (e == null) {
            item { MessageState(FitIcons.Dumbbell, "Exercise not found", "Pick another one from the library.", action = "Open the library", onAction = { go.replace(Routes.LIBRARY) }) }
            return@FitScreen
        }
        item { GlassCard { PoseFigure(e, Modifier.align(Alignment.CenterHorizontally).size(280.dp)); MuscleKey(e) } }
        item { SectionHeader("How to do it") }
        items(e.steps.size) { i ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("${i + 1}", style = Fit.type.headlineSmall, color = Fit.accent)
                Text(e.steps[i], Modifier.weight(1f), style = Fit.type.bodyLarge, color = Fit.colors.text)
            }
        }
        item { Text("You need: ${e.equipment.label.lowercase()}. Stop if anything hurts.", Modifier.padding(top = Space.s), style = Fit.type.bodySmall, color = Fit.colors.textMuted) }
    }
}
