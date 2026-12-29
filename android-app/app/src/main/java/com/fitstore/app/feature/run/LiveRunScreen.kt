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
import com.fitstore.app.core.designsystem.ButtonKind
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.GlassButton
import com.fitstore.app.core.designsystem.GlassIconButton
import com.fitstore.app.core.designsystem.GlassSheet
import com.fitstore.app.core.designsystem.GlassStage
import com.fitstore.app.core.designsystem.ListRow
import com.fitstore.app.core.designsystem.MapCanvas
import com.fitstore.app.core.designsystem.MapMarker
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.Stat
import com.fitstore.app.core.designsystem.StatRow
import com.fitstore.app.core.designsystem.ToggleRow
import com.fitstore.app.core.designsystem.floatingGlass
import com.fitstore.app.core.domain.clock
import com.fitstore.app.core.domain.km
import com.fitstore.app.core.domain.pace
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

@Composable
fun LiveRunScreen(go: Navigator, vm: LiveRunViewModel = hiltViewModel()) {
    val r by vm.run.collectAsStateWithLifecycle()
    var ending by remember { mutableStateOf(false) }
    var people by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (vm.run.value.phase == RunPhase.Idle) go.back() }
    val route = r.route
    val c = Fit.colors
    GlassStage(
        Pillar.Run,
        behind = {
            if (route != null) {
                val total = route.km * 1000
                val markers = r.friends.map { MapMarker((r.friendMeters[it.id] ?: 0f) / total, Color(it.colorHex), it.initials) } + MapMarker(r.progress, Fit.accent, "ME", big = true)
                MapCanvas(route.points, "Live map of ${route.name}. You are ${km(r.meters.toInt())} kilometres in.", seed = route.seed, done = r.progress.coerceAtLeast(0.001f), markers = markers, focusTop = 0.08f, focusBottom = 0.62f)
            }
        },
    ) {
        Row(Modifier.align(Alignment.TopCenter).systemBarsPadding().padding(14.dp).widthIn(max = 640.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassIconButton(FitIcons.Back, "Back, the run keeps going", go::back)
            Column(Modifier.weight(1f).floatingGlass(RoundedCornerShape(24.dp)).padding(horizontal = 18.dp, vertical = 8.dp)) {
                Text(route?.name.orEmpty(), style = Fit.type.titleMedium, color = c.text, maxLines = 1)
                Text(if (r.sharing) "Sharing location with ${r.friends.size}" else "Practice run, simulated GPS", style = Fit.type.labelMedium, color = if (r.sharing) Fit.colors.tide else c.textMuted, maxLines = 1)
            }
            if (r.friends.isNotEmpty()) GlassIconButton(FitIcons.Users, "Friends on this run", { people = true }, badge = r.friends.size)
        }
        Column(
            Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(14.dp).widthIn(max = 640.dp).fillMaxWidth().floatingGlass(RoundedCornerShape(36.dp)).padding(20.dp),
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
            StatRow {
                Stat(pace(r.currentPace), "Pace now", Modifier.weight(1f), unit = "/km")
                Stat(pace(r.avgPace), "Average", Modifier.weight(1f), unit = "/km")
                Stat("${r.heartRate ?: "--"}", "Heart rate", Modifier.weight(1f), unit = "bpm", accent = c.danger)
            }
            r.friends.minByOrNull { abs((r.friendMeters[it.id] ?: 0f) - r.meters) }?.let { f ->
                ListRow(f.name, detail = gap(r, r.friendMeters[f.id] ?: 0f), leading = { Avatar(f) })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (r.phase == RunPhase.Paused) {
                    GlassButton("Resume", vm::resume, Modifier.weight(1f), icon = FitIcons.Play)
                    GlassButton("Finish", { ending = true }, Modifier.weight(1f), ButtonKind.Danger, FitIcons.Stop)
                } else {
                    GlassButton("Pause", vm::pause, Modifier.weight(1f), icon = FitIcons.Pause)
                }
            }
        }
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
            ToggleRow("Share my live location", "Friends see your dot until this run ends", r.sharing, vm::share)
        }
    }
}
