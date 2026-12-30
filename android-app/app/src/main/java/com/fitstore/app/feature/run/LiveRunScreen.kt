package com.fitstore.app.feature.run

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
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
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitstore.app.core.data.LocationAccess
import com.fitstore.app.core.designsystem.ButtonKind
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.FitMap
import com.fitstore.app.core.designsystem.GlassButton
import com.fitstore.app.core.designsystem.GlassIconButton
import com.fitstore.app.core.designsystem.GlassSheet
import com.fitstore.app.core.designsystem.GlassStage
import com.fitstore.app.core.designsystem.IconBadge
import com.fitstore.app.core.designsystem.ListRow
import com.fitstore.app.core.designsystem.MapCredits
import com.fitstore.app.core.designsystem.MapFocus
import com.fitstore.app.core.designsystem.MapPin
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.ProgressLine
import com.fitstore.app.core.designsystem.SampleNote
import com.fitstore.app.core.designsystem.SplitButton
import com.fitstore.app.core.designsystem.SplitPart
import com.fitstore.app.core.designsystem.Stat
import com.fitstore.app.core.designsystem.StatRow
import com.fitstore.app.core.designsystem.ToggleRow
import com.fitstore.app.core.designsystem.floatingGlass
import com.fitstore.app.core.domain.RunTracker
import com.fitstore.app.core.domain.along
import com.fitstore.app.core.domain.clock
import com.fitstore.app.core.domain.distance
import com.fitstore.app.core.domain.km
import com.fitstore.app.core.domain.metersBetween
import com.fitstore.app.core.domain.pace
import com.fitstore.app.core.domain.paceOrSpeed
import com.fitstore.app.core.model.LiveRun
import com.fitstore.app.core.model.RunPhase
import com.fitstore.app.navigation.Navigator
import com.fitstore.app.navigation.Routes
import kotlin.math.abs
import kotlin.math.roundToInt

private fun gap(r: LiveRun, meters: Float): String {
    val d = (meters - r.meters).roundToInt()
    return if (abs(d) < 5) "Right beside you" else "${abs(d)} m ${if (d > 0) "ahead" else "behind"}"
}

private fun signal(r: LiveRun, access: LocationAccess): String = when {
    access == LocationAccess.Off -> "Location is off, distance is not counted"
    access == LocationAccess.NotAllowed -> "FitStore may not use your location"
    r.here == null -> "Looking for GPS"
    r.here.accuracyM > RunTracker.WORST_ACCURACY_M -> "Weak GPS, go out in the open"
    else -> "GPS on, within ${r.here.accuracyM.roundToInt()} m"
}

/** The next stop and how far it is in a straight line, or that all of them are done. */
@Composable
private fun StopLine(r: LiveRun) {
    val next = r.stops.getOrNull(r.stopsReached)
    val away = r.here?.let { here -> next?.let { metersBetween(here.at, it.at).roundToInt() } }
    ListRow(
        next?.let { "Next stop: ${it.name}" } ?: if (r.stops.size == 1) "You reached your stop" else "You reached all ${r.stops.size} stops",
        detail = next?.let { listOfNotNull("Stop ${r.stopsReached + 1} of ${r.stops.size}", away?.let { m -> "${distance(m)} away in a straight line" }).joinToString(", ") },
        leading = { IconBadge(if (next == null) FitIcons.Check else FitIcons.MapPin, PinStop) },
    )
}

private val TideMark = Color(0xFF5CC8F5)

@Composable
fun LiveRunScreen(go: Navigator, vm: LiveRunViewModel = hiltViewModel()) {
    val r by vm.run.collectAsStateWithLifecycle()
    var ending by remember { mutableStateOf(false) }
    var people by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (vm.run.value.phase == RunPhase.Idle) go.back() }
    val access by vm.access.collectAsStateWithLifecycle()
    var follow by remember { mutableStateOf(true) }
    val c = Fit.colors
    GlassStage(
        Pillar.Run,
        behind = {
            val at = r.here?.at
            val focus = remember(at, follow, r.path) { if (!follow) null else if (at != null) MapFocus(listOf(at), closest = 16.5) else if (r.path.isNotEmpty()) MapFocus(r.path) else null }
            val pins = remember(r.path, r.stops, r.friendMeters) {
                listOfNotNull(r.path.firstOrNull()?.let { MapPin(it, "A", Color.White) }) + stopPins(r.stops) + listOfNotNull(r.path.lastOrNull()?.let { MapPin(it, "B", TideMark) }) +
                    r.friends.mapNotNull { f -> along(r.path, (r.friendMeters[f.id] ?: 0f).toDouble())?.let { MapPin(it, f.initials, Color(f.colorHex)) } }
            }
            FitMap("Live map. You are ${km(r.meters.toInt())} kilometres in.", focus, route = r.path, track = r.track, pins = pins, me = r.here, covered = 90.dp to (if (r.stops.isEmpty()) 330.dp else 395.dp), onMoved = { follow = false })
        },
        overlay = {
            GlassSheet(ending, "Finish this run?", { ending = false }) {
                Text(if (r.meters < 20) "This run is too short to save." else "${km(r.meters.toInt())} km in ${clock(r.seconds)}.", style = Fit.type.bodyLarge, color = c.textMuted)
                GlassButton(if (r.meters < 20) "End run" else "Save run", {
                    if (!leaving) {
                        leaving = true
                        val id = vm.finish()
                        if (id == null) go.back() else go.replace(Routes.runSummary(id))
                    }
                }, Modifier.fillMaxWidth())
                GlassButton("Keep running", { ending = false; vm.resume() }, Modifier.fillMaxWidth(), ButtonKind.Glass)
            }
            GlassSheet(people, "Running with you", { people = false }) {
                r.friends.forEach { f -> ListRow(f.name, detail = gap(r, r.friendMeters[f.id] ?: 0f), leading = { Avatar(f) }) }
                ToggleRow("Share my live location", "Friends will see your dot until the run ends", r.sharing, vm::share)
                SampleNote("These friends are examples. Your location is not sent to anyone yet.")
            }
        },
    ) {
        Row(Modifier.align(Alignment.TopCenter).systemBarsPadding().padding(14.dp).widthIn(max = 640.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassIconButton(FitIcons.Back, "Back, the run keeps going", go::back)
            Column(Modifier.weight(1f).floatingGlass(RoundedCornerShape(24.dp)).padding(horizontal = 18.dp, vertical = 8.dp)) {
                Text(r.title, style = Fit.type.titleMedium, color = c.text, maxLines = 1)
                Text(signal(r, access), style = Fit.type.labelMedium, color = if (access != LocationAccess.Ready || (r.here?.accuracyM ?: 99f) > RunTracker.WORST_ACCURACY_M) c.warning else c.textMuted, maxLines = 1)
            }
            if (r.friends.isNotEmpty()) GlassIconButton(FitIcons.Users, "Friends on this run", { people = true }, badge = r.friends.size)
        }
        Column(Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(14.dp).widthIn(max = 640.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!follow) GlassIconButton(FitIcons.Locate, "Follow me on the map", { follow = true }, Modifier.align(Alignment.End))
        Column(
            Modifier.fillMaxWidth().floatingGlass(RoundedCornerShape(36.dp)).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(km(r.meters.toInt()), Modifier.alignByBaseline(), style = Fit.type.displayLarge, color = c.text)
                        Text("km", Modifier.alignByBaseline(), style = Fit.type.titleLarge, color = c.textMuted)
                    }
                }
                Stat(clock(r.seconds), if (r.phase == RunPhase.Paused) "Paused" else "Time", large = true)
            }
            r.goalMeters?.let { goal ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProgressLine(r.progress ?: 0f, height = 6.dp)
                    Text(if (r.meters >= goal) "You reached your ${distance(goal)}" else "${distance((goal - r.meters).toInt())} to go of ${distance(goal)}", style = Fit.type.labelMedium, color = c.textMuted)
                }
            }
            if (r.stops.isNotEmpty()) StopLine(r)
            StatRow {
                paceOrSpeed(r.sport, r.currentPace).let { (v, u) -> Stat(v, if (r.sport.showsSpeed) "Speed now" else "Pace now", Modifier.weight(1f), unit = u) }
                paceOrSpeed(r.sport, r.avgPace).let { (v, u) -> Stat(v, "Average", Modifier.weight(1f), unit = u) }
                Stat("${r.heartRate ?: "--"}", "Heart rate", Modifier.weight(1f), unit = "bpm", accent = c.danger)
            }
            r.friends.minByOrNull { abs((r.friendMeters[it.id] ?: 0f) - r.meters) }?.let { f ->
                ListRow(f.name, detail = gap(r, r.friendMeters[f.id] ?: 0f), leading = { Avatar(f) })
            }
            SplitButton(
                split = r.phase == RunPhase.Paused,
                whole = SplitPart("Pause", FitIcons.Pause, Fit.accent, vm::pause),
                left = SplitPart("Resume", FitIcons.Play, Fit.accent, vm::resume),
                right = SplitPart("Finish", FitIcons.Stop, c.danger) { ending = true },
            )
            MapCredits()
        }
        }
    }
}
