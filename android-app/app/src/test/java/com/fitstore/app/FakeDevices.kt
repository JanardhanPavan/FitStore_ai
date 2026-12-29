package com.fitstore.app

import com.fitstore.app.core.data.AppScope
import com.fitstore.app.core.data.DeviceModule
import com.fitstore.app.core.data.HealthRepository
import com.fitstore.app.core.data.WearableRepository
import com.fitstore.app.core.model.Beat
import com.fitstore.app.core.model.DayHealth
import com.fitstore.app.core.model.DeviceKind
import com.fitstore.app.core.model.HealthAccess
import com.fitstore.app.core.model.HealthData
import com.fitstore.app.core.model.HealthLink
import com.fitstore.app.core.model.WatchWorkout
import com.fitstore.app.core.model.Wearable
import com.fitstore.app.core.model.WearableState
import dagger.Binds
import dagger.Module
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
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

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DeviceModule::class])
interface FakeDeviceModule {
    @Binds fun wearables(impl: FakeWearables): WearableRepository
    @Binds fun health(impl: FakeHealth): HealthRepository
}
