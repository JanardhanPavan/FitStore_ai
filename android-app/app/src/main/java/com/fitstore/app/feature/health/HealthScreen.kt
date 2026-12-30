package com.fitstore.app.feature.health

import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import com.fitstore.app.core.data.BluetoothPermissions
import com.fitstore.app.core.data.HealthRepository
import com.fitstore.app.core.data.WearableRepository
import com.fitstore.app.core.designsystem.ButtonKind
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.FitScreen
import com.fitstore.app.core.designsystem.GlassButton
import com.fitstore.app.core.designsystem.GlassCard
import com.fitstore.app.core.designsystem.GlassSheet
import com.fitstore.app.core.designsystem.IconBadge
import com.fitstore.app.core.designsystem.LineChart
import com.fitstore.app.core.designsystem.ListRow
import com.fitstore.app.core.designsystem.LoadingDots
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.ProgressLine
import com.fitstore.app.core.designsystem.SectionHeader
import com.fitstore.app.core.designsystem.Space
import com.fitstore.app.core.designsystem.Stat
import com.fitstore.app.core.designsystem.StatRow
import com.fitstore.app.core.designsystem.Tag
import com.fitstore.app.core.domain.dayOf
import com.fitstore.app.core.domain.grouped
import com.fitstore.app.core.domain.hoursMinutes
import com.fitstore.app.core.domain.timeOf
import com.fitstore.app.core.model.DayHealth
import com.fitstore.app.core.model.DeviceKind
import com.fitstore.app.core.model.HealthData
import com.fitstore.app.core.model.HealthLink
import com.fitstore.app.core.model.Wearable
import com.fitstore.app.core.model.WearableProblem
import com.fitstore.app.core.model.WearableState
import com.fitstore.app.navigation.Navigator
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn

private const val HEALTH_CONNECT = "com.google.android.apps.healthdata"
/** Watch apps sync often, so Health Connect is read again this often while the screen is open. */
private const val REFRESH_MS = 15_000L

@HiltViewModel
class HealthViewModel @Inject constructor(val watch: WearableRepository, val health: HealthRepository) : ViewModel() {
    /** The last minute of readings while a device is connected. */
    val beats: StateFlow<List<Int>> = watch.heartRate.runningFold(emptyList<Int>()) { list, beat -> if (beat == null) emptyList() else (list + beat.bpm).takeLast(60) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(2_000), emptyList())
}

private val Zones = listOf("Easy" to 0..107, "Fat burn" to 108..132, "Cardio" to 133..157, "Hard" to 158..250)

private fun iconFor(kind: DeviceKind) = if (kind == DeviceKind.Watch || kind == DeviceKind.Band) FitIcons.Watch else FitIcons.HeartPulse

private fun Context.open(intent: Intent) = runCatching { startActivity(intent) }.isSuccess

private val Guide = listOf(
    "Samsung Galaxy Watch" to "In Samsung Health, open Settings, then Health Connect, and allow it.",
    "Apple Watch" to "Apple lets it work only with an iPhone, so it cannot connect to an Android phone.",
    "Fitbit and Pixel Watch" to "In the Google Health app, open Connections, then Partner apps, and set up Health Connect.",
    "Garmin" to "Turn on Health Connect in the Garmin Connect app. For live heart rate, turn on Broadcast Heart Rate on the watch.",
    "Xiaomi, Redmi and Amazfit" to "Turn on Health Connect in Mi Fitness or Zepp. Many models can also broadcast heart rate, which you turn on in the watch or its app.",
    "Huawei" to "Turn on heart rate broadcast on the watch or band, then search here.",
    "Chest straps" to "Wet the strap and put it on, then search here.",
    "Any other watch or band" to "Look in the watch's own app for Health Connect or heart rate broadcast. If it has neither, the maker does not let other apps read it.",
)

@Composable
fun HealthScreen(go: Navigator, vm: HealthViewModel = hiltViewModel()) {
    val state by vm.watch.state.collectAsStateWithLifecycle()
    val last by vm.watch.last.collectAsStateWithLifecycle()
    val beats by vm.beats.collectAsStateWithLifecycle()
    val access by vm.health.access.collectAsStateWithLifecycle()
    val today by vm.health.today.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var guide by rememberSaveable { mutableStateOf(false) }
    // What to do once Android has asked for permission: search, or connect to the device used last time.
    var again by rememberSaveable { mutableStateOf(false) }
    // Android stops asking after two refusals. The person can then only allow it in its own settings.
    var refused by rememberSaveable { mutableStateOf(false) }

    fun begin() = last.let { if (again && it != null) vm.watch.connect(it) else vm.watch.scan() }
    val askBluetooth = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { begin() }
    val turnOn = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { begin() }
    val askHealth = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        refused = granted.isEmpty()
        vm.health.refresh()
    }
    fun search(lastOne: Boolean) {
        again = lastOne
        askBluetooth.launch(BluetoothPermissions.toTypedArray())
    }
    fun healthSettings() {
        context.open(HealthConnectClient.getHealthConnectManageDataIntent(context))
    }

    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                vm.health.refresh()
                delay(REFRESH_MS)
            }
        }
    }

    FitScreen(
        Pillar.Run, "Watch and health", onBack = go::back,
        overlay = {
            GlassSheet(guide, "Connect your watch", { guide = false }) {
                Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.m)) {
                    Guide.forEach { (brand, how) ->
                        Column {
                            Text(brand, style = Fit.type.titleMedium, color = Fit.colors.text)
                            Text(how, style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                        }
                    }
                }
                GlassButton("Got it", { guide = false }, Modifier.fillMaxWidth())
            }
        },
    ) {
        item(key = "live-title") { SectionHeader("Your watch or band") }
        when (val s = state) {
            is WearableState.Connected -> {
                item(key = "live") {
                    GlassCard(tint = Fit.colors.danger.copy(alpha = 0.08f)) {
                        val bpm = beats.lastOrNull()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Stat("${bpm ?: "--"}", "Heart rate now", Modifier.weight(1f), unit = "bpm", accent = Fit.colors.danger, large = true)
                            if (bpm != null) Tag(Zones.first { bpm in it.second }.first, color = Fit.colors.danger)
                        }
                        if (bpm == null) {
                            Text("Waiting for a reading. Wear the device snugly on bare skin.", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                        } else {
                            LineChart(beats.map { it.toFloat() }, "Heart rate over the last minute", color = Fit.colors.danger, range = (beats.min() - 15f)..(beats.max() + 15f))
                            Text("Last minute", style = Fit.type.labelSmall, color = Fit.colors.textMuted)
                        }
                    }
                }
                item(key = "device") {
                    GlassCard {
                        ListRow(s.device.name, detail = s.device.battery?.let { "Connected, battery $it%" } ?: "Connected", leading = { IconBadge(iconFor(s.device.kind), Fit.colors.positive) })
                        GlassButton("Disconnect", vm.watch::disconnect, Modifier.fillMaxWidth(), ButtonKind.Glass)
                    }
                }
            }
            is WearableState.Scanning -> {
                item(key = "scan") { GlassCard { ListRow("Looking for devices near you", detail = "Keep your watch or band awake and close to the phone", leading = { IconBadge(FitIcons.Bluetooth, Fit.accent) }, trailing = { LoadingDots(size = 36.dp) }) } }
                devices(s.devices, vm.watch::connect)
            }
            is WearableState.Found -> {
                if (s.devices.isEmpty()) {
                    item(key = "nothing") {
                        GlassCard {
                            Text("No device found", style = Fit.type.titleLarge, color = Fit.colors.text)
                            Text("Your watch may need heart rate broadcast turned on, or it may share its data through Health Connect instead.", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                            GlassButton("Search again", { search(false) }, Modifier.fillMaxWidth(), icon = FitIcons.Bluetooth)
                            GlassButton("Help with my watch", { guide = true }, Modifier.fillMaxWidth(), ButtonKind.Glass)
                        }
                    }
                } else {
                    devices(s.devices, vm.watch::connect)
                    item(key = "more") { GlassButton("Search again", { search(false) }, Modifier.fillMaxWidth(), ButtonKind.Glass) }
                }
            }
            is WearableState.Connecting -> item(key = "connecting") {
                GlassCard {
                    ListRow(if (s.again) "Lost ${s.device.name}" else "Connecting to ${s.device.name}", detail = if (s.again) "It connects again when it is back in reach" else "Keep it close to your phone", leading = { IconBadge(FitIcons.Bluetooth, Fit.accent) }, trailing = { LoadingDots(size = 36.dp) })
                    GlassButton("Cancel", vm.watch::disconnect, Modifier.fillMaxWidth(), ButtonKind.Glass)
                }
            }
            is WearableState.None -> item(key = "none") {
                GlassCard(tint = Fit.accent.copy(alpha = 0.10f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.l), verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(FitIcons.Watch, Fit.accent, size = 58.dp)
                        Text(s.problem?.let(::explain) ?: "Connect a watch, band or chest strap to see your heart rate live in runs and workouts.", Modifier.weight(1f), style = Fit.type.bodyLarge, color = Fit.colors.text)
                    }
                    when (s.problem) {
                        WearableProblem.NoBluetooth -> Unit
                        WearableProblem.BluetoothOff -> GlassButton("Turn on Bluetooth", { runCatching { turnOn.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) } }, Modifier.fillMaxWidth(), icon = FitIcons.Bluetooth)
                        WearableProblem.LocationOff -> GlassButton("Turn on location", { runCatching { turnOn.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) } }, Modifier.fillMaxWidth(), icon = FitIcons.MapPin)
                        WearableProblem.NotAllowed -> {
                            GlassButton("Ask me again", { search(again) }, Modifier.fillMaxWidth(), icon = FitIcons.Bluetooth)
                            GlassButton("Open app settings", { context.open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())) }, Modifier.fillMaxWidth(), ButtonKind.Glass)
                        }
                        else -> {
                            last?.let { GlassButton("Connect ${it.name}", { search(true) }, Modifier.fillMaxWidth(), icon = FitIcons.Bluetooth) }
                            GlassButton(if (last == null) "Find my device" else "Find another device", { search(false) }, Modifier.fillMaxWidth(), if (last == null) ButtonKind.Primary else ButtonKind.Glass, if (last == null) FitIcons.Bluetooth else null)
                        }
                    }
                }
            }
        }
        item(key = "today-title") { SectionHeader("Today, from your watch's app") }
        if (access.allowed.isNotEmpty()) {
            item(key = "today") {
                GlassCard {
                    StatRow {
                        Stat(today.steps?.let(::grouped) ?: "--", "Steps", Modifier.weight(1f))
                        Stat(today.sleepMinutes?.let(::hoursMinutes) ?: "--", "Sleep", Modifier.weight(1.3f))
                    }
                    ProgressLine((today.steps ?: 0) / 10_000f)
                    StatRow {
                        val now = beats.lastOrNull()
                        Stat("${now ?: today.latestHeartRate ?: "--"}", if (now != null) "Heart rate now" else today.latestHeartRateAt?.let { "Heart rate, ${timeOf(it)}" } ?: "Heart rate", Modifier.weight(1f), unit = "bpm")
                        Stat("${today.restingHeartRate ?: "--"}", "Resting", Modifier.weight(1.3f), unit = "bpm")
                    }
                    if (today == DayHealth()) Text("Nothing has arrived yet. Open your watch's app, let it sync, and check that it may write to Health Connect.", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                }
            }
            if (today.workouts.isNotEmpty()) {
                item(key = "workouts") {
                    GlassCard {
                        Text("Workouts this week", style = Fit.type.titleLarge, color = Fit.colors.text)
                        today.workouts.forEach { w ->
                            ListRow(w.name, detail = "${dayOf(w.startedAt.toLocalDate())}, ${w.minutes} min, ${w.source}", leading = { IconBadge(FitIcons.Activity, Fit.accent) })
                        }
                    }
                }
            }
        }
        item(key = "hc") {
            GlassCard {
                Text(
                    when (access.link) {
                        HealthLink.Checking -> "Checking Health Connect."
                        HealthLink.NotSupported -> "This phone does not support Health Connect. It needs Android 9 or newer. Live heart rate over Bluetooth still works."
                        HealthLink.NeedsInstall -> "Health Connect is a free app by Google that lets your watch's app share data with FitStore. Install or update it to go on."
                        HealthLink.Ready ->
                            if (access.allowed.isEmpty()) "Many watch apps can share steps, sleep, heart rate and workouts through Health Connect. You choose what FitStore may read, and it stays on this phone."
                            else "FitStore may read this from Health Connect."
                    },
                    style = Fit.type.bodyMedium, color = Fit.colors.textMuted,
                )
                if (access.link == HealthLink.Ready) {
                    HealthData.entries.forEach { d ->
                        ListRow(d.label, detail = d.detail, trailing = { Tag(if (d in access.allowed) "On" else "Off", color = if (d in access.allowed) Fit.colors.positive else Fit.colors.textMuted) })
                    }
                    when {
                        access.allowed.size == HealthData.entries.size -> GlassButton("Change what is shared", ::healthSettings, Modifier.fillMaxWidth(), ButtonKind.Glass)
                        refused -> GlassButton("Open Health Connect", ::healthSettings, Modifier.fillMaxWidth())
                        else -> GlassButton(if (access.allowed.isEmpty()) "Turn on Health Connect" else "Allow the rest", { askHealth.launch(vm.health.permissions) }, Modifier.fillMaxWidth())
                    }
                }
                if (access.link == HealthLink.NeedsInstall) {
                    GlassButton("Get Health Connect", {
                        val store = "market://details?id=$HEALTH_CONNECT&url=healthconnect%3A%2F%2Fonboarding".toUri()
                        if (!context.open(Intent(Intent.ACTION_VIEW, store).setPackage("com.android.vending"))) {
                            context.open(Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=$HEALTH_CONNECT".toUri()))
                        }
                    }, Modifier.fillMaxWidth(), icon = FitIcons.Download)
                }
            }
        }
        item(key = "help") { GlassButton("Which watches work?", { guide = true }, Modifier.fillMaxWidth(), ButtonKind.Glass, FitIcons.Info) }
    }
}

/** Watches and bands first, then the ones that share heart rate, then the closest. */
private fun ordered(found: List<Wearable>) = found.sortedWith(
    compareByDescending<Wearable> { it.kind != DeviceKind.Other || it.live }.thenByDescending { it.live }.thenByDescending { it.paired }.thenByDescending { it.signal ?: -200 },
)

private fun detailOf(d: Wearable): String = listOfNotNull(
    d.kind.label.takeIf { d.kind != DeviceKind.Other || d.live },
    when {
        d.live -> "Shares heart rate"
        d.paired -> "Paired with this phone"
        else -> null
    },
    d.signal?.let { if (it > -65) "Close by" else if (it > -85) "Nearby" else "Far away" },
).joinToString(", ").ifEmpty { "Bluetooth device" }

private fun LazyListScope.devices(found: List<Wearable>, connect: (Wearable) -> Unit) {
    val list = ordered(found)
    items(list.size, key = { list[it].id }) { i ->
        val d = list[i]
        GlassCard { ListRow(d.name, detail = detailOf(d), leading = { IconBadge(iconFor(d.kind), if (d.kind != DeviceKind.Other || d.live) Fit.accent else Fit.colors.textMuted) }, trailing = { GlassButton("Connect", { connect(d) }) }) }
    }
}

private fun explain(problem: WearableProblem): String = when (problem) {
    WearableProblem.NoBluetooth -> "This phone has no Bluetooth that watches can use."
    WearableProblem.BluetoothOff -> "Bluetooth is off. Turn it on to find your device."
    WearableProblem.NotAllowed -> if (Build.VERSION.SDK_INT >= 31) "FitStore needs the Nearby devices permission to find your watch." else "Android needs the location permission to find Bluetooth devices. FitStore does not use your location for this."
    WearableProblem.LocationOff -> "On this Android version, location must be on to find Bluetooth devices."
    WearableProblem.CouldNotSearch -> "Android could not start the search. Wait half a minute and try again."
    WearableProblem.CouldNotConnect -> "Could not connect. Keep the device close, and close other apps that are using its heart rate."
    WearableProblem.NoHeartRate -> "This device connected, but it does not share live heart rate with other apps. Turn on heart rate broadcast on it if it has one, or let its own app share your data through Health Connect below."
}
