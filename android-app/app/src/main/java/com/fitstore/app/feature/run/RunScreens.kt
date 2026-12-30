package com.fitstore.app.feature.run

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitstore.app.core.data.LocationAccess
import com.fitstore.app.core.designsystem.ButtonKind
import com.fitstore.app.core.designsystem.GlassChip
import com.fitstore.app.core.domain.paceOrSpeed
import com.fitstore.app.core.model.Sport
import com.fitstore.app.core.designsystem.Chevron
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.FitMap
import com.fitstore.app.core.designsystem.FitScreen
import com.fitstore.app.core.designsystem.GlassButton
import com.fitstore.app.core.designsystem.GlassCard
import com.fitstore.app.core.designsystem.GlassIconButton
import com.fitstore.app.core.designsystem.GlassSheet
import com.fitstore.app.core.designsystem.IconBadge
import com.fitstore.app.core.designsystem.ListRow
import com.fitstore.app.core.designsystem.MapCredits
import com.fitstore.app.core.designsystem.MapFocus
import com.fitstore.app.core.designsystem.MapPin
import com.fitstore.app.core.designsystem.MessageState
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.ProgressLine
import com.fitstore.app.core.designsystem.RouteShape
import com.fitstore.app.core.designsystem.SampleNote
import com.fitstore.app.core.designsystem.SectionHeader
import com.fitstore.app.core.designsystem.Stat
import com.fitstore.app.core.designsystem.StatRow
import com.fitstore.app.core.designsystem.Tag
import com.fitstore.app.core.designsystem.ToggleRow
import com.fitstore.app.core.designsystem.restingGlass
import com.fitstore.app.core.domain.clock
import com.fitstore.app.core.domain.dayOf
import com.fitstore.app.core.domain.distance
import com.fitstore.app.core.domain.km
import com.fitstore.app.core.domain.pace
import com.fitstore.app.core.domain.timeOf
import com.fitstore.app.core.model.Friend
import com.fitstore.app.core.model.RunPhase
import com.fitstore.app.core.model.RunPlan
import com.fitstore.app.navigation.Navigator
import com.fitstore.app.navigation.Routes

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
    val plans by vm.plans.collectAsStateWithLifecycle()
    val removed by vm.removed.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val here by vm.here.collectAsStateWithLifecycle()
    val access by vm.access.collectAsStateWithLifecycle()
    var starting by remember { mutableStateOf(false) }
    val sport by vm.sport.collectAsStateWithLifecycle()
    val askLocation = rememberLocationAsk(vm::located)
    val begin = rememberRunStart(vm::located) { vm.start(); go.to(Routes.LIVE_RUN) }
    fun prepare(plan: RunPlan?) {
        if (live.phase == RunPhase.Idle) { vm.prepare(plan); starting = true } else go.to(Routes.LIVE_RUN)
    }
    FitScreen(
        Pillar.Run,
        "Run",
        tab = true,
        actions = { GlassIconButton(FitIcons.Plus, "Plan a run", { go.to(Routes.PLAN_RUN) }) },
        overlay = {
            GlassSheet(starting, setup.plan?.title ?: "Open ${setup.sport.verb}", { starting = false }) {
                Text(
                    setup.plan?.let { "${distance(it.goalMeters)} from ${it.start.name}${via(it)}." } ?: "${setup.sport.label} wherever you like. Your way and distance are recorded with GPS.",
                    style = Fit.type.bodyMedium, color = Fit.colors.textMuted,
                )
                if (setup.plan?.path?.isNotEmpty() == true) {
                    vm.friends.filter { it.online }.forEach { f ->
                        ToggleRow(f.name, "Usual pace ${pace(f.paceSecPerKm)} /km", f.id in setup.with, { vm.toggle(f) }, leading = { Avatar(f) })
                    }
                    if (setup.with.isNotEmpty()) {
                        ToggleRow("Share my live location", "Only with the friends above, only until this run ends. You can stop any time.", setup.share, vm::share, leading = { IconBadge(FitIcons.MapPin, Fit.accent, size = 40.dp) })
                    }
                    SampleNote("These friends are examples. Your location is not sent to anyone yet.")
                }
                if (access != LocationAccess.Ready) LocationHelp(access, vm::located)
                GlassButton("Start ${setup.sport.verb}", { begin { starting = false } }, Modifier.fillMaxWidth(), icon = FitIcons.Play)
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
                Box(Modifier.fillMaxWidth().height(290.dp).clip(RoundedCornerShape(20.dp))) {
                    val at = here?.at
                    // Follows in steps, so the map does not twitch with every reading.
                    val focus = remember(at?.let { (it.lat * 2_000).toInt() to (it.lon * 2_000).toInt() }) { at?.let { MapFocus(listOf(it), closest = 15.0) } }
                    FitMap(if (here == null) "Map" else "Map of where you are now", focus, me = here, gestures = false)
                    Box(Modifier.matchParentSize().clickable(onClickLabel = "Plan a run") { go.to(Routes.PLAN_RUN) })
                    if (access != LocationAccess.Ready) {
                        GlassButton(if (access == LocationAccess.Off) "Turn on location" else "Show where I am", askLocation, Modifier.align(Alignment.Center), icon = FitIcons.Locate)
                    }
                }
                SportChips(sport, vm::pick, Modifier.padding(horizontal = 4.dp))
                Row(Modifier.padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassButton("Plan a route", { go.to(Routes.PLAN_RUN) }, Modifier.weight(1f), ButtonKind.Glass, FitIcons.MapPin)
                    GlassButton("Start ${sport.verb}", { prepare(null) }, Modifier.weight(1f), icon = FitIcons.Play)
                }
                MapCredits(Modifier.padding(horizontal = 10.dp))
            }
        }
        item(key = "plans-title") { SectionHeader("Your plans", action = if (plans.isEmpty()) null else "Plan one", onAction = { go.to(Routes.PLAN_RUN) }) }
        removed?.let { gone ->
            item(key = "undo") { GlassCard(padding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)) { ListRow("${gone.title} deleted", trailing = { GlassButton("Undo", vm::undo, kind = ButtonKind.Glass) }) } }
        }
        if (plans.isEmpty() && removed == null) {
            item(key = "no-plans") {
                GlassCard { ListRow("No plans yet", detail = "Pick a start and a destination on the map, then set the time and distance.", onClick = { go.to(Routes.PLAN_RUN) }, leading = { IconBadge(FitIcons.MapPin, Fit.accent) }, trailing = { Chevron() }) }
            }
        }
        items(plans, key = { "p${it.id}" }) { plan -> PlanCard(plan, { prepare(plan) }, { vm.delete(plan) }) }
        item(key = "history-title") { SectionHeader("Recent runs") }
        if (history.isEmpty()) item(key = "none") { MessageState(FitIcons.Route, "No runs yet", "Your first one shows up here with its map and splits.") }
        items(history, key = { "h${it.id}" }) { r ->
            GlassCard(onClick = { go.to(Routes.runSummary(r.id)) }, padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                ListRow(
                    r.title, detail = "${r.sport.label}, ${dayOf(r.date.toLocalDate())}, ${paceOrSpeed(r.sport, r.paceSecPerKm).let { (v, u) -> "$v $u" }}",
                    leading = { Box(Modifier.size(58.dp).restingGlass(RoundedCornerShape(16.dp))) { RouteShape(r.track) } },
                    trailing = { Text("${km(r.meters)} km", style = Fit.type.titleLarge, color = Fit.colors.text); Chevron() },
                )
            }
        }
    }
}

private fun via(plan: RunPlan) = if (plan.stops.isEmpty()) "" else ", with ${stopCount(plan.stops.size)}"

@Composable
private fun PlanCard(plan: RunPlan, onStart: () -> Unit, onDelete: () -> Unit) {
    GlassCard {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(64.dp).restingGlass(RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                if (plan.path.isEmpty()) IconBadge(FitIcons.Run, Fit.accent, size = 40.dp) else RouteShape(plan.path)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(plan.title, style = Fit.type.titleLarge, color = Fit.colors.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(plan.startsAt?.let { "${dayOf(it.toLocalDate())}, ${timeOf(it)}" } ?: "Any time", style = Fit.type.bodyMedium, color = Fit.accent)
                Text("${plan.sport.label}, ${distance(plan.goalMeters)} from ${plan.start.name}${via(plan)}", style = Fit.type.bodySmall, color = Fit.colors.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            GlassIconButton(FitIcons.Close, "Delete ${plan.title}", onDelete, size = 44.dp, floating = false)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            plan.invited.forEach { Avatar(it, 32.dp) }
            Box(Modifier.weight(1f))
            GlassButton("Start ${plan.sport.verb}", onStart, icon = FitIcons.Play)
        }
    }
}

@Composable
fun RunSummaryScreen(go: Navigator, vm: RunSummaryViewModel = hiltViewModel()) {
    val r = vm.run
    FitScreen(
        Pillar.Run, r?.let { "${it.sport.label} summary" } ?: "Summary", onBack = go::back,
        actions = { if (r != null) GlassIconButton(FitIcons.Share, "Share this ${r?.sport?.verb ?: "run"}", { go.to(Routes.runShare(r.id)) }) },
        bottomAction = {
            if (r != null) GlassButton("Share", { go.to(Routes.runShare(r.id)) }, Modifier.weight(1f), ButtonKind.Glass, FitIcons.Share)
            GlassButton("Done", go::back, Modifier.weight(1f))
        },
    ) {
        if (r == null) {
            item { MessageState(FitIcons.Route, "Run not found", "It may have been removed.") }
            return@FitScreen
        }
        item {
            Box(Modifier.fillMaxWidth().height(280.dp).restingGlass()) { 
                val focus = remember(r) { MapFocus(r.track) }
                FitMap("Map of where you ran", focus, track = r.track, pins = listOfNotNull(r.track.firstOrNull()?.let { MapPin(it, "A", Color.White) }, r.track.lastOrNull()?.let { MapPin(it, "B", Fit.accent) }), covered = 24.dp to 0.dp)
             }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(r.title, style = Fit.type.headlineLarge, color = Fit.colors.text)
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
                    paceOrSpeed(r.sport, r.paceSecPerKm).let { (v, u) -> Stat(v, if (r.sport.showsSpeed) "Speed" else "Pace", Modifier.weight(1f), unit = u) }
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
        item { MapCredits() }
    }
}

/** Run, walk or ride. */
@Composable
fun SportChips(selected: Sport, onPick: (Sport) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Sport.entries.forEach { s -> GlassChip(s.label, s == selected, { onPick(s) }, icon = if (s == selected) FitIcons.Check else null) }
    }
}
