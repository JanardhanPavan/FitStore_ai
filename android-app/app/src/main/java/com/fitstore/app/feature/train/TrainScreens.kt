package com.fitstore.app.feature.train

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.FlowRow
import com.fitstore.app.core.domain.WeekPlanner
import com.fitstore.app.core.domain.WeekPlan
import java.util.Locale
import java.time.format.TextStyle
import java.time.LocalDate
import java.time.DayOfWeek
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
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
import com.fitstore.app.core.designsystem.SheetAction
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
    val week by vm.week.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf<WorkoutPlan?>(null) }
    var planning by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<DayOfWeek?>(null) }
    var editingShown by remember { mutableStateOf(DayOfWeek.MONDAY) }
    val date by vm.date.collectAsStateWithLifecycle()
    val today = remember(week, date) { vm.planFor(date) }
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
            WeekSheet(planning, week, date.dayOfWeek, covered = editing != null, { planning = false }) { editingShown = it; editing = it }
            DaySheet(editing != null, editingShown, week[editingShown].orEmpty(), { editing = null }) { vm.setDay(editingShown, it) }
        },
    ) {
        active?.let { s ->
            item(key = "active") {
                GlassCard(onClick = { go.to(Routes.SESSION) }, tint = Fit.accent.copy(alpha = 0.18f)) {
                    ListRow("Continue ${s.name.lowercase()}", detail = "${s.setsDone} of ${s.setsTotal} sets done", leading = { IconBadge(FitIcons.Timer, Fit.accent) }, trailing = { Chevron() })
                }
            }
        }
        item(key = "today") {
            GlassCard(tint = Fit.accent.copy(alpha = 0.12f)) {
                val day = date.dayOfWeek
                Text("Today, ${dayName(day)}", style = Fit.type.labelLarge, color = Fit.accent)
                when {
                    today != null -> {
                        Text(today.name, style = Fit.type.headlineMedium, color = Fit.colors.text)
                        Text("${today.exercises.size} exercises, about ${today.minutes} min", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                        GlassButton("See today's workout", { shown = today; open = today }, Modifier.fillMaxWidth(), icon = FitIcons.Play)
                    }
                    week.isEmpty() -> {
                        Text("Plan your week", style = Fit.type.headlineMedium, color = Fit.colors.text)
                        Text("Pick what you train on each day, like chest and triceps on Monday. Home then shows the day's workout.", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                        GlassButton("Set up my week", { planning = true }, Modifier.fillMaxWidth())
                    }
                    else -> {
                        Text("Rest day", style = Fit.type.headlineMedium, color = Fit.colors.text)
                        Text(nextTraining(week, day)?.let { (d, m) -> "Next: ${WeekPlanner.name(m).lowercase()} on ${dayName(d)}." } ?: "Recover well.", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                    }
                }
            }
        }
        item(key = "week") {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Your week", style = Fit.type.titleLarge, color = Fit.colors.text)
                    Text(weekLine(week, date.dayOfWeek), style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                }
                WeekDots(week, date.dayOfWeek)
                GlassButton("Set workout", { planning = true }, Modifier.fillMaxWidth(), icon = FitIcons.Dumbbell)
            }
        }
        item(key = "muscles-title") { SectionHeader("Train a muscle group") }
        item(key = "muscles") {
            ChipRow {
                Muscle.entries.forEach { m -> GlassChip("${m.label} (${vm.count(m)})", false, { vm.workoutFor(setOf(m))?.let { shown = it; open = it } }) }
                WeekPlanner.Combos.forEach { (name, muscles) -> GlassChip(name, false, { vm.workoutFor(muscles)?.let { shown = it; open = it } }) }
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

private fun dayName(d: DayOfWeek): String = d.getDisplayName(TextStyle.FULL, Locale.ENGLISH)

/** The next day in the week plan with training, after [from]. */
private fun nextTraining(week: WeekPlan, from: DayOfWeek): Pair<DayOfWeek, Set<Muscle>>? =
    (1..7).map { from.plus(it.toLong()) }.firstNotNullOfOrNull { d -> week[d]?.takeIf { it.isNotEmpty() }?.let { d to it } }

private fun weekLine(week: WeekPlan, today: DayOfWeek): String {
    val days = week.count { it.value.isNotEmpty() }
    if (days == 0) return "Choose what you train on each day"
    val next = nextTraining(week, today)?.first
    val count = "$days training ${if (days == 1) "day" else "days"}"
    return if (next == null || next == today) count else "$count, next is ${dayName(next)}"
}

/** The week at a glance: training days carry a dumbbell, today is filled. */
@Composable
private fun WeekDots(week: WeekPlan, today: DayOfWeek) {
    val c = Fit.colors
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = DayOfWeek.entries.joinToString(". ") { "${dayName(it)}, ${WeekPlanner.name(week[it].orEmpty())}" } },
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        DayOfWeek.entries.forEach { d ->
            val trains = !week[d].isNullOrEmpty()
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    Modifier.size(34.dp).clip(CircleShape).background(
                        when {
                            trains && d == today -> Fit.accent
                            trains -> Fit.accent.copy(alpha = 0.26f)
                            else -> c.textMuted.copy(alpha = 0.12f)
                        },
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (trains) FitIcons.Dumbbell else FitIcons.Moon, null, Modifier.size(16.dp), tint = if (!trains) c.textMuted else if (d == today) c.onAccent else Fit.accent)
                }
                Text(dayName(d).take(1), style = Fit.type.labelSmall, color = if (d == today) c.text else c.textMuted)
            }
        }
    }
}

/** The whole week. A tap on a day opens that day on top. */
@Composable
private fun BoxScope.WeekSheet(visible: Boolean, week: WeekPlan, today: DayOfWeek, covered: Boolean, onDone: () -> Unit, onDay: (DayOfWeek) -> Unit) {
    GlassSheet(visible, "Your week", onDone, SheetAction("Done", onDone), covered) {
        Column {
            DayOfWeek.entries.forEach { d ->
                val muscles = week[d].orEmpty()
                ListRow(
                    dayName(d), detail = WeekPlanner.name(muscles), onClick = { onDay(d) },
                    leading = { IconBadge(if (muscles.isEmpty()) FitIcons.Moon else FitIcons.Dumbbell, if (muscles.isEmpty()) Fit.colors.textMuted else Fit.accent) },
                    trailing = { if (d == today) Tag("Today"); Chevron() },
                )
            }
        }
    }
}

/** Picks what to train on one day: a ready pair, any mix of muscles, or rest. */
@Composable
private fun BoxScope.DaySheet(visible: Boolean, day: DayOfWeek, chosen: Set<Muscle>, onDone: () -> Unit, onChange: (Set<Muscle>) -> Unit) {
    GlassSheet(visible, dayName(day), onDone, SheetAction("Done", onDone)) {
        Text(WeekPlanner.name(chosen), style = Fit.type.titleLarge, color = Fit.colors.text)
        Text("Ready pairs", style = Fit.type.labelLarge, color = Fit.colors.textMuted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            WeekPlanner.Combos.forEach { (name, muscles) -> GlassChip(name, chosen == muscles, { onChange(if (chosen == muscles) emptySet() else muscles) }) }
        }
        Text("Or pick muscles, as many as you like", style = Fit.type.labelLarge, color = Fit.colors.textMuted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Muscle.entries.forEach { m -> GlassChip(m.label, m in chosen, { onChange(if (m in chosen) chosen - m else chosen + m) }) }
        }
        GlassChip("Rest day", chosen.isEmpty(), { onChange(emptySet()) }, icon = FitIcons.Moon)
    }
}
