package com.fitstore.app.feature.run

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitstore.app.core.designsystem.bleed
import com.fitstore.app.core.designsystem.ChipRow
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
import com.fitstore.app.core.designsystem.MapCanvas
import com.fitstore.app.core.designsystem.MessageState
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.ProgressLine
import com.fitstore.app.core.designsystem.SampleNote
import com.fitstore.app.core.designsystem.SectionHeader
import com.fitstore.app.core.designsystem.Space
import com.fitstore.app.core.designsystem.Stat
import com.fitstore.app.core.designsystem.StatRow
import com.fitstore.app.core.designsystem.Stepper
import com.fitstore.app.core.designsystem.Tag
import com.fitstore.app.core.designsystem.ToggleRow
import com.fitstore.app.core.designsystem.restingGlass
import com.fitstore.app.core.domain.clock
import com.fitstore.app.core.domain.dayOf
import com.fitstore.app.core.domain.km
import com.fitstore.app.core.domain.pace
import com.fitstore.app.core.domain.timeOf
import com.fitstore.app.core.model.Friend
import com.fitstore.app.core.model.RunPhase
import com.fitstore.app.core.model.SharedRun
import com.fitstore.app.navigation.Navigator
import com.fitstore.app.navigation.Routes
import java.time.LocalDate

@Composable
fun Avatar(friend: Friend, size: Dp = 40.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(Color(friend.colorHex)), contentAlignment = Alignment.Center) {
        Text(friend.initials, style = Fit.type.labelMedium, color = Color(0xFF14110F))
    }
}

@Composable
fun RunScreen(go: Navigator, vm: RunViewModel = hiltViewModel()) {
    val live by vm.live.collectAsStateWithLifecycle()
    val setup by vm.setup.collectAsStateWithLifecycle()
    val shared by vm.shared.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val draft by vm.draft.collectAsStateWithLifecycle()
    var starting by remember { mutableStateOf(false) }
    var planning by remember { mutableStateOf(false) }
    FitScreen(
        Pillar.Run,
        "Run",
        tab = true,
        actions = { GlassIconButton(FitIcons.UserPlus, "Plan a shared run", { planning = true }) },
        overlay = {
            GlassSheet(starting, "Who's running?", { starting = false }) {
                Text("${setup.route.name}, ${setup.route.km} km. Go alone or pick friends who are online.", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                vm.friends.filter { it.online }.forEach { f ->
                    ToggleRow(f.name, "Usual pace ${pace(f.paceSecPerKm)} /km", f.id in setup.with, { vm.toggle(f) }, leading = { Avatar(f) })
                }
                if (setup.with.isNotEmpty()) {
                    ToggleRow("Share my live location", "Only with the friends above, only until this run ends. You can stop any time.", setup.share, vm::share, leading = { IconBadge(FitIcons.MapPin, Fit.accent, size = 40.dp) })
                }
                GlassButton("Start run", { starting = false; vm.start(); go.to(Routes.LIVE_RUN) }, Modifier.fillMaxWidth(), icon = FitIcons.Play)
            }
            GlassSheet(planning, "Plan a shared run", { planning = false }) {
                GlassField(draft.title, { t -> vm.draft { it.copy(title = t) } }, "Name", hint = draft.route.name)
                Text("Route", style = Fit.type.titleSmall, color = Fit.colors.textMuted)
                ChipRow {
                    vm.routes.forEach { r -> GlassChip("${r.name}, ${r.km} km", r == draft.route, { vm.draft { it.copy(route = r) } }) }
                }
                ListRow("Date", detail = dayOf(LocalDate.now().plusDays(draft.daysAhead.toLong())), trailing = { Stepper("+${draft.daysAhead}", "date", { d -> vm.draft { it.copy(daysAhead = it.daysAhead + d) } }, canDecrease = draft.daysAhead > 1, canIncrease = draft.daysAhead < 14) })
                ListRow("Start time", detail = if (draft.hour < 12) "Morning" else "Evening", trailing = { Stepper("${draft.hour}:00", "start hour", { d -> vm.draft { it.copy(hour = it.hour + d) } }, canDecrease = draft.hour > 4, canIncrease = draft.hour < 21, valueWidth = 62.dp) })
                Text("Invite", style = Fit.type.titleSmall, color = Fit.colors.textMuted)
                vm.friends.forEach { f ->
                    ToggleRow(f.name, null, f.id in draft.invited, { vm.draft { d -> d.copy(invited = if (f.id in d.invited) d.invited - f.id else d.invited + f.id) } }, leading = { Avatar(f, 36.dp) })
                }
                GlassButton("Plan this run", { vm.savePlan(); planning = false }, Modifier.fillMaxWidth())
            }
        },
    ) {
        if (live.phase != RunPhase.Idle) {
            item(key = "live") {
                GlassCard(onClick = { go.to(Routes.LIVE_RUN) }, tint = Fit.accent.copy(alpha = 0.18f)) {
                    ListRow(if (live.phase == RunPhase.Paused) "Run paused" else "Run in progress", detail = "${km(live.meters.toInt())} km in ${clock(live.seconds)}", leading = { IconBadge(FitIcons.Route, Fit.accent) }, trailing = { Chevron() })
                }
            }
        }
        item(key = "map") {
            GlassCard(padding = PaddingValues(8.dp)) {
                Box(Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(20.dp))) {
                    MapCanvas(setup.route.points, "Map of ${setup.route.name}", seed = setup.route.seed)
                }
                Row(Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(setup.route.name, style = Fit.type.headlineMedium, color = Fit.colors.text)
                        Text("${setup.route.area}, ${setup.route.climbM} m climb", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                    }
                    Stat("${setup.route.km}", "Distance", unit = "km")
                }
                GlassButton("Start run", { if (live.phase == RunPhase.Idle) starting = true else go.to(Routes.LIVE_RUN) }, Modifier.fillMaxWidth(), icon = FitIcons.Play)
            }
        }
        item(key = "routes") {
            LazyRow(Modifier.bleed(Space.gutter), contentPadding = PaddingValues(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                items(vm.routes, key = { it.id }) { r -> GlassChip("${r.name}, ${r.km} km", r == setup.route, { vm.route(r) }) }
            }
        }
        item(key = "shared-title") { SectionHeader("Run together", action = "Plan one", onAction = { planning = true }) }
        items(shared, key = { it.id }) { run -> SharedRunCard(run) { vm.join(run) } }
        item(key = "history-title") { SectionHeader("Recent runs") }
        if (history.isEmpty()) item(key = "none") { MessageState(FitIcons.Route, "No runs yet", "Your first one shows up here with its map and splits.") }
        items(history, key = { "h${it.id}" }) { r ->
            GlassCard(onClick = { go.to(Routes.runSummary(r.id)) }, padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                ListRow(
                    r.route.name, detail = "${dayOf(r.date.toLocalDate())}, ${pace(r.paceSecPerKm)} /km",
                    leading = { Box(Modifier.size(58.dp).restingGlass(RoundedCornerShape(16.dp))) { MapCanvas(r.route.points, "", seed = r.route.seed, showEnds = false) } },
                    trailing = { Text("${km(r.meters)} km", style = Fit.type.titleLarge, color = Fit.colors.text); Chevron() },
                )
            }
        }
    }
}

@Composable
private fun SharedRunCard(run: SharedRun, onJoin: () -> Unit) {
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(run.title, style = Fit.type.titleLarge, color = Fit.colors.text)
                Text("${dayOf(run.startsAt.toLocalDate())}, ${timeOf(run.startsAt)}", style = Fit.type.bodyMedium, color = Fit.accent)
                Text("${run.route.name}, ${run.route.km} km", style = Fit.type.bodySmall, color = Fit.colors.textMuted)
            }
            GlassButton(if (run.joined) "Leave" else "Join", onJoin, kind = if (run.joined) ButtonKind.Glass else ButtonKind.Primary)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            run.runners.forEach { Avatar(it, 32.dp) }
            Box(Modifier.width(4.dp))
            val names = run.runners.map { it.name.substringBefore(" ") } + if (run.joined) listOf("you") else emptyList()
            Text(names.joinToString(", ").ifEmpty { "Nobody yet" }, style = Fit.type.bodySmall, color = Fit.colors.textMuted)
        }
    }
}

@Composable
fun RunSummaryScreen(go: Navigator, vm: RunSummaryViewModel = hiltViewModel()) {
    val r = vm.run
    FitScreen(Pillar.Run, "Run summary", onBack = go::back, bottomAction = { GlassButton("Done", go::back, Modifier.weight(1f)) }) {
        if (r == null) {
            item { MessageState(FitIcons.Route, "Run not found", "It may have been removed.") }
            return@FitScreen
        }
        item {
            Box(Modifier.fillMaxWidth().height(230.dp).restingGlass()) { MapCanvas(r.route.points, "Map of the run on ${r.route.name}", seed = r.route.seed, done = (r.meters / (r.route.km * 1000)).coerceIn(0.01f, 1f)) }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(r.route.name, style = Fit.type.headlineLarge, color = Fit.colors.text)
                Text("${dayOf(r.date.toLocalDate())}, ${timeOf(r.date)}", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
            }
        }
        item {
            GlassCard {
                StatRow {
                    Stat(km(r.meters), "Distance", Modifier.weight(1f), unit = "km", large = true)
                    Stat(clock(r.seconds), "Time", Modifier.weight(1f), large = true)
                }
                StatRow {
                    Stat(pace(r.paceSecPerKm), "Pace", Modifier.weight(1f), unit = "/km")
                    Stat("${r.avgHeartRate ?: "--"}", "Heart rate", Modifier.weight(1f), unit = "bpm")
                    Stat("${r.calories}", "Burned, est.", Modifier.weight(1f), unit = "kcal")
                }
            }
        }
        if (r.withFriends.isNotEmpty()) {
            item { GlassCard { r.withFriends.forEach { f -> ListRow("You ran with ${f.name}", leading = { Avatar(f) }) } } }
        }
        if (r.splits.isNotEmpty()) {
            item { SectionHeader("Splits") }
            item {
                GlassCard {
                    val best = r.splits.min()
                    r.splits.forEachIndexed { i, sec ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("${i + 1} km", Modifier.width(44.dp), style = Fit.type.labelMedium, color = Fit.colors.textMuted)
                            ProgressLine((best.toFloat() / sec - 0.8f) / 0.2f, Modifier.weight(1f), height = 10.dp)
                            Text(pace(sec), Modifier.width(46.dp), style = Fit.type.titleMedium, color = Fit.colors.text)
                            Box(Modifier.width(62.dp)) { if (sec == best) Tag("Fastest") }
                        }
                    }
                }
            }
        }
        item { SampleNote("Map is a drawing. Real maps and GPS come with the live version.") }
    }
}
