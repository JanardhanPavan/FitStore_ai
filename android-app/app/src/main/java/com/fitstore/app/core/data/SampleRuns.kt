package com.fitstore.app.core.data

import com.fitstore.app.core.model.Friend
import com.fitstore.app.core.model.LiveRun
import com.fitstore.app.core.model.MapPoint
import com.fitstore.app.core.model.RunPhase
import com.fitstore.app.core.model.RunRecord
import com.fitstore.app.core.model.RunRoute
import com.fitstore.app.core.model.SharedRun
import java.time.LocalDateTime
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private fun points(vararg xy: Float) = xy.toList().chunked(2).map { MapPoint(it[0], it[1]) }

val SampleRoutes: List<RunRoute> = listOf(
    RunRoute("lake", "Lake loop", "Hussain Sagar", 5.2f, 18, points(.22f, .78f, .15f, .55f, .24f, .32f, .46f, .20f, .70f, .27f, .84f, .48f, .74f, .70f, .52f, .80f, .30f, .82f), 7),
    RunRoute("park", "Park sprint", "KBR Park", 3.1f, 34, points(.30f, .70f, .28f, .44f, .44f, .30f, .62f, .38f, .56f, .54f, .70f, .68f, .52f, .76f), 21),
    RunRoute("hill", "Hill climb", "Jubilee Hills", 7.8f, 96, points(.12f, .84f, .30f, .74f, .26f, .56f, .46f, .50f, .44f, .32f, .66f, .34f, .68f, .18f, .88f, .14f), 34),
    RunRoute("easy", "Easy evening", "Necklace Road", 2.4f, 8, points(.16f, .62f, .34f, .50f, .52f, .56f, .70f, .42f, .86f, .46f), 48),
)

val SampleFriends: List<Friend> = listOf(
    Friend("f1", "Ananya R", "AR", 0xFFFFA36B, 338, true),
    Friend("f2", "Kiran S", "KS", 0xFFA9D65C, 356, true),
    Friend("f3", "Meera V", "MV", 0xFFB39BFF, 372, false),
    Friend("f4", "Rohit P", "RP", 0xFFFF8AA5, 325, true),
)

/**
 * Plays back a believable run once a second. A GPS version replaces [tick] with location updates
 * and keeps everything else.
 */
@Singleton
class SampleRunRepository @Inject constructor(
    @param:AppScope private val scope: CoroutineScope,
    private val account: AccountRepository,
    private val wearables: WearableRepository,
) : RunRepository {
    private val ids = AtomicLong(100)
    private var ticker: Job? = null
    override val routes = SampleRoutes
    override val friends = SampleFriends

    private fun past(id: Long, route: RunRoute, daysAgo: Long, hour: Int, pace: Int, heart: Int, with: List<Friend> = emptyList()): RunRecord {
        val meters = (route.km * 1000).toInt()
        val seconds = (route.km * pace).toInt()
        val splits = List(route.km.toInt()) { i -> pace + ((sin(i * 1.7) * 9).toInt()) }
        return RunRecord(id, route, LocalDateTime.now().minusDays(daysAgo).withHour(hour).withMinute(5), meters, seconds, heart, splits, (route.km * 70 * 1.0f).toInt(), with)
    }

    override val history = MutableStateFlow(
        listOf(
            past(3, SampleRoutes[0], 2, 6, 351, 152, listOf(SampleFriends[0])),
            past(2, SampleRoutes[1], 4, 18, 342, 158),
            past(1, SampleRoutes[3], 6, 19, 378, 139),
        ),
    )

    override val sharedRuns = MutableStateFlow(
        listOf(
            SharedRun("s1", "Sunrise at the lake", SampleFriends[0], SampleRoutes[0], LocalDateTime.now().plusDays(1).withHour(6).withMinute(0), listOf(SampleFriends[0], SampleFriends[1]), false),
            SharedRun("s2", "Weekend hill club", SampleFriends[3], SampleRoutes[2], LocalDateTime.now().plusDays(3).withHour(6).withMinute(30), listOf(SampleFriends[3], SampleFriends[2], SampleFriends[1]), false),
        ),
    )

    override val live = MutableStateFlow(LiveRun())

    override fun setJoined(id: String, joined: Boolean) = sharedRuns.update { all -> all.map { if (it.id == id) it.copy(joined = joined) else it } }

    override fun plan(title: String, route: RunRoute, startsAt: LocalDateTime, invited: List<Friend>) = sharedRuns.update {
        listOf(SharedRun("me-${ids.getAndIncrement()}", title, null, route, startsAt, invited, true)) + it
    }

    override fun start(route: RunRoute, friends: List<Friend>, share: Boolean) {
        live.value = LiveRun(RunPhase.Running, route, friends = friends, sharing = share && friends.isNotEmpty(), friendMeters = friends.associate { it.id to 0f })
        run()
    }

    private fun run() {
        ticker?.cancel()
        ticker = scope.launch {
            while (true) {
                delay(1000)
                live.update { if (it.phase == RunPhase.Running) tick(it) else it }
            }
        }
    }

    private fun tick(r: LiveRun): LiveRun {
        val t = r.seconds + 1
        val pace = (346 + sin(t / 17.0) * 14 + sin(t / 5.0) * 5).toInt()
        val meters = r.meters + 1000f / pace
        val finishedKm = (meters / 1000).toInt()
        val splits = if (finishedKm > r.splits.size) r.splits + (t - r.splits.sum()) else r.splits
        val bpm = wearables.heartRate.value?.bpm
        return r.copy(
            seconds = t, meters = meters, currentPace = pace, splits = splits,
            heartRate = bpm, beatSum = r.beatSum + (bpm ?: 0), beatCount = r.beatCount + if (bpm == null) 0 else 1,
            friendMeters = r.friends.associate { f -> f.id to (r.friendMeters[f.id] ?: 0f) + 1000f / (f.paceSecPerKm + (sin(t / 13.0 + f.paceSecPerKm) * 12).toFloat()) },
        )
    }

    override fun pause() {
        ticker?.cancel()
        live.update { if (it.phase == RunPhase.Running) it.copy(phase = RunPhase.Paused, currentPace = 0) else it }
    }

    override fun resume() {
        live.update { if (it.phase == RunPhase.Paused) it.copy(phase = RunPhase.Running) else it }
        run()
    }

    override fun setSharing(on: Boolean) = live.update { it.copy(sharing = on) }

    override fun finish(): RunRecord? {
        ticker?.cancel()
        val r = live.value
        live.value = LiveRun()
        val route = r.route ?: return null
        if (r.meters < 20f) return null
        val record = RunRecord(
            ids.getAndIncrement(), route, LocalDateTime.now().minusSeconds(r.seconds.toLong()), r.meters.toInt(), r.seconds, r.avgHeartRate, r.splits,
            (r.meters / 1000 * account.profile.value.weightKg).toInt().coerceAtLeast(1), r.friends,
        )
        history.update { listOf(record) + it }
        return record
    }
}
