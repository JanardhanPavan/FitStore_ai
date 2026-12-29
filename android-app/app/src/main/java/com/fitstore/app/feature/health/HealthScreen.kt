package com.fitstore.app.feature.health

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.fitstore.app.core.data.WearableRepository
import com.fitstore.app.core.designsystem.ButtonKind
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.FitScreen
import com.fitstore.app.core.designsystem.GlassButton
import com.fitstore.app.core.designsystem.GlassCard
import com.fitstore.app.core.designsystem.IconBadge
import com.fitstore.app.core.designsystem.LineChart
import com.fitstore.app.core.designsystem.ListRow
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.ProgressLine
import com.fitstore.app.core.designsystem.SampleNote
import com.fitstore.app.core.designsystem.SectionHeader
import com.fitstore.app.core.designsystem.Skeleton
import com.fitstore.app.core.designsystem.Space
import com.fitstore.app.core.designsystem.Stat
import com.fitstore.app.core.designsystem.StatRow
import com.fitstore.app.core.designsystem.Tag
import com.fitstore.app.core.designsystem.ToggleRow
import com.fitstore.app.core.domain.grouped
import com.fitstore.app.core.domain.hoursMinutes
import com.fitstore.app.core.model.DeviceKind
import com.fitstore.app.core.model.HealthData
import com.fitstore.app.core.model.WearableState
import com.fitstore.app.navigation.Navigator
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HealthViewModel @Inject constructor(val repo: WearableRepository) : ViewModel() {
    /** The last minute of beats while a device is connected. */
    val beats: StateFlow<List<Int>> = repo.state.flatMapLatest { s ->
        if (s is WearableState.Connected) repo.heartRate.runningFold(emptyList<Int>()) { list, bpm -> (list + bpm).takeLast(60) } else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(2_000), emptyList())
}

private val Zones = listOf("Easy" to 0..107, "Fat burn" to 108..132, "Cardio" to 133..157, "Hard" to 158..250)

private fun iconFor(kind: DeviceKind) = if (kind == DeviceKind.Strap) FitIcons.HeartPulse else FitIcons.Watch

@Composable
fun HealthScreen(go: Navigator, vm: HealthViewModel = hiltViewModel()) {
    val state by vm.repo.state.collectAsStateWithLifecycle()
    val beats by vm.beats.collectAsStateWithLifecycle()
    val sharing by vm.repo.sharing.collectAsStateWithLifecycle()
    val today by vm.repo.today.collectAsStateWithLifecycle()
    FitScreen(Pillar.Run, "Watch and health", onBack = go::back) {
        when (val s = state) {
            is WearableState.Connected -> {
                item(key = "live") {
                    GlassCard(tint = Fit.colors.danger.copy(alpha = 0.08f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Stat("${beats.lastOrNull() ?: "--"}", "Heart rate now", Modifier.weight(1f), unit = "bpm", accent = Fit.colors.danger, large = true)
                            beats.lastOrNull()?.let { bpm -> Tag(Zones.first { bpm in it.second }.first, color = Fit.colors.danger) }
                        }
                        LineChart(beats.map { it.toFloat() }, "Heart rate over the last minute", color = Fit.colors.danger, range = 50f..110f)
                        Text("Last minute", style = Fit.type.labelSmall, color = Fit.colors.textMuted)
                    }
                }
                item(key = "device") {
                    GlassCard {
                        ListRow(s.device.name, detail = "Connected, battery ${s.device.battery}%", leading = { IconBadge(iconFor(s.device.kind), Fit.colors.positive) })
                        GlassButton("Disconnect", vm.repo::disconnect, Modifier.fillMaxWidth(), ButtonKind.Glass)
                    }
                }
            }
            is WearableState.Found -> {
                item(key = "found-title") { SectionHeader("Devices nearby", action = "Search again", onAction = vm.repo::scan) }
                items(s.devices.size, key = { s.devices[it].id }) { i ->
                    val d = s.devices[i]
                    GlassCard { ListRow(d.name, detail = "${d.kind.label}, battery ${d.battery}%", leading = { IconBadge(iconFor(d.kind), Fit.accent) }, trailing = { GlassButton("Connect", { vm.repo.connect(d) }) }) }
                }
            }
            is WearableState.Connecting -> item(key = "connecting") {
                GlassCard { ListRow("Connecting to ${s.device.name}", detail = "Keep it close to your phone", leading = { IconBadge(FitIcons.Bluetooth, Fit.accent) }) }
            }
            WearableState.Scanning -> {
                item(key = "scan") { GlassCard { ListRow("Looking for devices", detail = "Keep your watch or band close and awake", leading = { IconBadge(FitIcons.Bluetooth, Fit.accent) }) } }
                items(2) { Skeleton(height = 76.dp) }
            }
            WearableState.None -> item(key = "none") {
                GlassCard(tint = Fit.accent.copy(alpha = 0.10f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.l), verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(FitIcons.Watch, Fit.accent, size = 58.dp)
                        Text("Connect a watch, band or chest strap to see your heart rate live in runs and workouts.", Modifier.weight(1f), style = Fit.type.bodyLarge, color = Fit.colors.text)
                    }
                    GlassButton("Find my device", vm.repo::scan, Modifier.fillMaxWidth(), icon = FitIcons.Bluetooth)
                }
            }
        }
        item(key = "today-title") { SectionHeader("Today") }
        item(key = "today") {
            GlassCard {
                StatRow {
                    Stat(grouped(today.steps), "Steps", Modifier.weight(1f))
                    Stat("${today.restingHeartRate}", "Resting heart rate", Modifier.weight(1.3f), unit = "bpm")
                }
                ProgressLine(today.steps / 10_000f)
                Text("Slept ${hoursMinutes(today.sleepMinutes)}", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
            }
        }
        item(key = "hc-title") { SectionHeader("Health Connect") }
        item(key = "hc") {
            GlassCard {
                Text("Choose what FitStore may read. Everything is off until you turn it on.", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                HealthData.entries.forEach { d -> ToggleRow(d.label, d.detail, d in sharing, { vm.repo.setSharing(d, it) }) }
            }
        }
        item(key = "note") { SampleNote("Devices and readings here are samples. Bluetooth and Health Connect plug in behind this screen.") }
    }
}
