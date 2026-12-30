package com.fitstore.app.core.data

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.fitstore.app.core.domain.RunTracker
import com.fitstore.app.core.domain.atStop
import com.fitstore.app.core.model.Friend
import com.fitstore.app.core.model.GeoPoint
import com.fitstore.app.core.model.LiveRun
import com.fitstore.app.core.model.Place
import com.fitstore.app.core.model.RunPhase
import com.fitstore.app.core.model.RunPlan
import com.fitstore.app.core.model.RunRecord
import com.fitstore.app.core.model.Sport
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Examples until accounts are connected. Nothing is sent to them. */
val SampleFriends: List<Friend> = listOf(
    Friend("f1", "Ananya R", "AR", 0xFFFFA36B, 338, true),
    Friend("f2", "Kiran S", "KS", 0xFFA9D65C, 356, true),
    Friend("f3", "Meera V", "MV", 0xFFB39BFF, 372, false),
    Friend("f4", "Rohit P", "RP", 0xFFFF8AA5, 325, true),
)

/** Records runs with GPS, and keeps plans and finished runs in a file on this phone. */
@Singleton
class LocalRunRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:AppScope private val scope: CoroutineScope,
    private val account: AccountRepository,
    private val wearables: WearableRepository,
    private val location: LocationRepository,
) : RunRepository {
    private val file = File(context.filesDir, "runs.json")
    private val writing = Mutex()
    private var recording: Job? = null
    private var tracker = RunTracker()
    /** Time run before the last pause, and when the current stretch began. */
    private var ranMs = 0L
    private var since = 0L

    override val friends = SampleFriends
    override val history = MutableStateFlow<List<RunRecord>>(emptyList())
    override val plans = MutableStateFlow<List<RunPlan>>(emptyList())
    override val live = MutableStateFlow(LiveRun())

    init {
        if (file.exists()) runCatching { RunFile.read(file.readText()) }
            .onSuccess { (p, h) -> plans.value = p; history.value = h }
            .onFailure { Log.w("Runs", "Saved runs could not be read", it) }
        // The next person to sign in on this phone should not see where the last one ran.
        scope.launch {
            account.step.collect { step ->
                if (step == AuthStep.SignedOut && (plans.value.isNotEmpty() || history.value.isNotEmpty() || live.value.phase != RunPhase.Idle)) {
                    finish()
                    change { plans.value = emptyList(); history.value = emptyList() }
                }
            }
        }
    }

    override fun save(plan: RunPlan) = change { plans.update { all -> (all.filterNot { it.id == plan.id } + plan).sortedBy { it.startsAt ?: LocalDateTime.MAX } } }

    override fun delete(id: Long) = change { plans.update { all -> all.filterNot { it.id == id } } }

    private fun change(edit: () -> Unit) {
        edit()
        scope.launch {
            writing.withLock {
                withContext(Dispatchers.IO) {
                    // Written next to the old file first, so a full disk or a crash can't lose what was there.
                    runCatching {
                        val fresh = File(file.path + ".new")
                        fresh.writeText(RunFile.write(plans.value, history.value))
                        if (!fresh.renameTo(file)) error("rename failed")
                    }.onFailure { Log.w("Runs", "Runs could not be saved", it) }
                }
            }
        }
    }

    override fun start(plan: RunPlan?, friends: List<Friend>, share: Boolean, sport: Sport) {
        tracker = RunTracker()
        ranMs = 0
        live.value = LiveRun(
            RunPhase.Running, sport = sport, title = plan?.title ?: "Open ${sport.verb}", path = plan?.path.orEmpty(), stops = plan?.stops.orEmpty(), goalMeters = plan?.goalMeters,
            friends = friends, sharing = share && friends.isNotEmpty(), friendMeters = friends.associate { it.id to 0f },
        )
        record()
        // Keeps GPS on while the screen is off.
        runCatching { ContextCompat.startForegroundService(context, Intent(context, RunService::class.java)) }
            .onFailure { Log.w("Runs", "The run only records while the app is open", it) }
    }

    private fun record() {
        since = SystemClock.elapsedRealtime()
        recording?.cancel()
        recording = scope.launch {
            launch {
                location.here.collect { fix ->
                    if (fix == null) return@collect
                    // The phone may first repeat an old position from somewhere else.
                    val moved = SystemClock.elapsedRealtime() - fix.timeMs < 8_000 && tracker.add(fix)
                    live.update { it.copy(here = fix, meters = tracker.meters.toFloat(), track = if (moved) tracker.track.toList() else it.track) }
                    split()
                    if (fix.accuracyM <= RunTracker.WORST_ACCURACY_M) live.update { r ->
                        val next = r.stops.getOrNull(r.stopsReached)
                        if (next != null && atStop(fix.at, next.at, r.path)) r.copy(stopsReached = r.stopsReached + 1) else r
                    }
                }
            }
            while (true) {
                delay(1_000)
                tick()
            }
        }
    }

    private fun seconds() = ((ranMs + SystemClock.elapsedRealtime() - since) / 1_000).toInt()

    private fun split() = live.update { r ->
        val done = (r.meters / 1_000).toInt()
        if (done > r.splits.size) r.copy(splits = r.splits + (seconds() - r.splits.sum())) else r
    }

    private fun tick() = live.update { r ->
        val t = seconds()
        val bpm = wearables.heartRate.value?.bpm
        r.copy(
            seconds = t, currentPace = tracker.paceAt(SystemClock.elapsedRealtime()),
            heartRate = bpm, beatSum = r.beatSum + (bpm ?: 0), beatCount = r.beatCount + if (bpm == null) 0 else 1,
            friendMeters = r.friends.associate { f -> f.id to (r.friendMeters[f.id] ?: 0f) + (t - r.seconds) * 1000f / (f.paceSecPerKm + (sin(t / 13.0 + f.paceSecPerKm) * 12).toFloat()) },
        )
    }

    override fun pause() {
        if (live.value.phase != RunPhase.Running) return
        recording?.cancel()
        ranMs += SystemClock.elapsedRealtime() - since
        tracker.breakHere()
        live.update { it.copy(phase = RunPhase.Paused, currentPace = 0) }
    }

    override fun resume() {
        if (live.value.phase != RunPhase.Paused) return
        live.update { it.copy(phase = RunPhase.Running) }
        record()
    }

    override fun setSharing(on: Boolean) = live.update { it.copy(sharing = on) }

    override fun finish(): RunRecord? {
        pause()
        val r = live.value
        live.value = LiveRun()
        if (r.phase == RunPhase.Idle || r.meters < 20f) return null
        val record = RunRecord(
            System.currentTimeMillis(), r.title, LocalDateTime.now().minusSeconds(r.seconds.toLong()), r.meters.roundToInt(), r.seconds, r.avgHeartRate, r.splits,
            (r.meters / 1000 * account.profile.value.weightKg * r.sport.kcalPerKgKm).toInt().coerceAtLeast(1), r.track, r.friends, r.sport,
        )
        change { history.update { listOf(record) + it } }
        return record
    }
}

/** How plans and runs look in the file. */
object RunFile {
    fun write(plans: List<RunPlan>, runs: List<RunRecord>): String = JSONObject()
        .put("plans", JSONArray(plans.map { p ->
            JSONObject().put("id", p.id).put("title", p.title).put("start", place(p.start)).put("end", p.end?.let(::place)).put("path", line(p.path))
                .put("goal", p.goalMeters).put("stops", JSONArray(p.stops.map(::place))).put("at", p.startsAt?.toString()).put("with", with(p.invited)).put("sport", p.sport.name)
        }))
        .put("runs", JSONArray(runs.map { r ->
            JSONObject().put("id", r.id).put("title", r.title).put("at", r.date.toString()).put("meters", r.meters).put("seconds", r.seconds).put("heart", r.avgHeartRate)
                .put("splits", JSONArray(r.splits)).put("calories", r.calories).put("track", line(r.track)).put("with", with(r.withFriends)).put("sport", r.sport.name)
        })).toString()

    fun read(text: String): Pair<List<RunPlan>, List<RunRecord>> {
        val json = JSONObject(text)
        val plans = json.getJSONArray("plans").objects().map { p ->
            RunPlan(
                p.getLong("id"), p.getString("title"), place(p.getJSONObject("start")), p.optJSONObject("end")?.let(::place), points(p.getJSONArray("path")),
                p.getInt("goal"), if (p.has("at")) LocalDateTime.parse(p.getString("at")) else null, friends(p.getJSONArray("with")), sport(p),
                // Plans saved before stops existed have none.
                p.optJSONArray("stops")?.objects()?.map(::place).orEmpty(),
            )
        }
        val runs = json.getJSONArray("runs").objects().map { r ->
            val splits = r.getJSONArray("splits")
            RunRecord(
                r.getLong("id"), r.getString("title"), LocalDateTime.parse(r.getString("at")), r.getInt("meters"), r.getInt("seconds"), if (r.has("heart")) r.getInt("heart") else null,
                List(splits.length()) { splits.getInt(it) }, r.getInt("calories"), points(r.getJSONArray("track")), friends(r.getJSONArray("with")), sport(r),
            )
        }
        return plans to runs
    }

    private fun JSONArray.objects() = List(length()) { getJSONObject(it) }
    /** Files from before 0.1.8 have only runs. */
    private fun sport(o: JSONObject) = Sport.entries.find { it.name == o.optString("sport") } ?: Sport.Run
    private fun with(friends: List<Friend>) = JSONArray(friends.map { it.id })
    private fun friends(ids: JSONArray) = List(ids.length()) { ids.getString(it) }.mapNotNull { id -> SampleFriends.find { it.id == id } }
    private fun line(path: List<GeoPoint>) = JSONArray(path.flatMap { listOf(it.lat, it.lon) })
    private fun points(line: JSONArray) = List(line.length() / 2) { GeoPoint(line.getDouble(it * 2), line.getDouble(it * 2 + 1)) }
    private fun place(p: Place) = JSONObject().put("name", p.name).put("detail", p.detail).put("lat", p.at.lat).put("lon", p.at.lon)
    private fun place(p: JSONObject) = Place(p.getString("name"), p.getString("detail"), GeoPoint(p.getDouble("lat"), p.getDouble("lon")))
}
