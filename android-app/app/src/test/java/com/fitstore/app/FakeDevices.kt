package com.fitstore.app

import android.os.SystemClock
import com.fitstore.app.core.data.AppScope
import com.fitstore.app.core.data.DeviceModule
import com.fitstore.app.core.data.HealthRepository
import com.fitstore.app.core.data.LocationAccess
import com.fitstore.app.core.data.LocationRepository
import com.fitstore.app.core.data.PlacesRepository
import com.fitstore.app.core.data.WearableRepository
import com.fitstore.app.core.domain.lengthOf
import com.fitstore.app.core.model.Beat
import com.fitstore.app.core.model.DayHealth
import com.fitstore.app.core.model.DeviceKind
import com.fitstore.app.core.model.Fix
import com.fitstore.app.core.model.GeoPoint
import com.fitstore.app.core.model.Sport
import com.fitstore.app.core.model.HealthAccess
import com.fitstore.app.core.model.HealthData
import com.fitstore.app.core.model.HealthLink
import com.fitstore.app.core.model.Place
import com.fitstore.app.core.model.WalkRoute
import com.fitstore.app.core.model.WatchWorkout
import com.fitstore.app.core.model.Wearable
import com.fitstore.app.core.model.WearableState
import dagger.Binds
import dagger.Module
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import java.io.IOException
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A watch and a strap that are always close by. */
@Singleton
class FakeWearables @Inject constructor(@param:AppScope private val scope: CoroutineScope) : WearableRepository {
    private var job: Job? = null
    override val state = MutableStateFlow<WearableState>(WearableState.None())
    override val heartRate = MutableStateFlow<Beat?>(null)
    override val last = MutableStateFlow<Wearable?>(null)

    override fun scan() {
        job?.cancel()
        state.value = WearableState.Scanning()
        job = scope.launch {
            delay(1_000)
            state.value = WearableState.Found(listOf(Wearable("w1", "Forerunner 265", DeviceKind.Watch), Wearable("w2", "Polar H10", DeviceKind.Strap)))
        }
    }

    override fun connect(device: Wearable) {
        job?.cancel()
        state.value = WearableState.Connecting(device)
        job = scope.launch {
            delay(500)
            last.value = device
            state.value = WearableState.Connected(device.copy(battery = 82))
            repeat(100_000) {
                heartRate.value = Beat((112 + sin(it / 6.0) * 9).toInt(), it.toLong())
                delay(1_000)
            }
        }
    }

    override fun resume() = Unit

    override fun disconnect() {
        job?.cancel()
        heartRate.value = null
        state.value = WearableState.None()
    }

    override fun forget() { disconnect(); last.value = null }
}

@Singleton
class FakeHealth @Inject constructor() : HealthRepository {
    override val access = MutableStateFlow(HealthAccess(HealthLink.Ready))
    override val today = MutableStateFlow(DayHealth())
    override val permissions = setOf("steps")
    override fun refresh() = Unit

    fun share() {
        access.value = HealthAccess(HealthLink.Ready, HealthData.entries.toSet())
        val day = LocalDate.now()
        today.value = DayHealth(7_412, 58, 431, 74, day.atTime(9, 30), listOf(WatchWorkout("1", "Run", day.minusDays(1).atTime(6, 10), 34, "Garmin Connect")))
    }
}

/** Walks north from Charminar at three metres a second, once location is allowed. */
@Singleton
class FakeLocation @Inject constructor(@AppScope scope: CoroutineScope) : LocationRepository {
    override val access = MutableStateFlow(LocationAccess.NotAllowed)
    private var steps = 0
    override val here: StateFlow<Fix?> = flow<Fix?> {
        while (true) {
            if (access.value == LocationAccess.Ready) emit(Fix(GeoPoint(CHARMINAR.lat + steps++ * 3 / 111_195.0, CHARMINAR.lon), 6f, SystemClock.elapsedRealtime()))
            delay(1_000)
        }
    }.stateIn(scope, SharingStarted.WhileSubscribed(), null)
    override fun refresh() = Unit

    companion object { val CHARMINAR = GeoPoint(17.3616, 78.4747) }
}

/** A tiny city, so tests need no internet. */
@Singleton
class FakePlaces @Inject constructor() : PlacesRepository {
    var offline = false
    private val all = listOf(
        Place("Hussain Sagar", "Necklace Road, Hyderabad", GeoPoint(17.4239, 78.4738)),
        Place("KBR National Park", "Jubilee Hills, Hyderabad", GeoPoint(17.4201, 78.4192)),
    )

    override suspend fun search(query: String, near: GeoPoint?): List<Place> { check(); return all.filter { it.name.contains(query, ignoreCase = true) } }
    override suspend fun nameOf(at: GeoPoint): Place? { check(); return Place("Laad Bazaar", "Hyderabad", at) }
    override suspend fun route(points: List<GeoPoint>, sport: Sport): WalkRoute {
        check()
        val path = points.take(1) + points.zipWithNext { from, to -> listOf(GeoPoint(from.lat, to.lon + 0.004), to) }.flatten()
        return WalkRoute(path, lengthOf(path).toInt())
    }

    private fun check() { if (offline) throw IOException("offline") }
}

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DeviceModule::class])
interface FakeDeviceModule {
    @Binds fun wearables(impl: FakeWearables): WearableRepository
    @Binds fun health(impl: FakeHealth): HealthRepository
    @Binds fun location(impl: FakeLocation): LocationRepository
    @Binds fun places(impl: FakePlaces): PlacesRepository
}
