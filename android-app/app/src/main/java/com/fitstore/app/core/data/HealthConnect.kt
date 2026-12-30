package com.fitstore.app.core.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.fitstore.app.core.domain.HeartRateMath
import com.fitstore.app.core.model.DayHealth
import com.fitstore.app.core.model.HealthAccess
import com.fitstore.app.core.model.HealthData
import com.fitstore.app.core.model.HealthLink
import com.fitstore.app.core.model.WatchWorkout
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

private val Permissions: Map<HealthData, Set<String>> = mapOf(
    HealthData.Steps to setOf(HealthPermission.getReadPermission(StepsRecord::class)),
    HealthData.HeartRate to setOf(HealthPermission.getReadPermission(HeartRateRecord::class), HealthPermission.getReadPermission(RestingHeartRateRecord::class)),
    HealthData.Sleep to setOf(HealthPermission.getReadPermission(SleepSessionRecord::class)),
    HealthData.Exercise to setOf(HealthPermission.getReadPermission(ExerciseSessionRecord::class)),
)

private val Sources = mapOf(
    "com.sec.android.app.shealth" to "Samsung Health",
    "com.garmin.android.apps.connectmobile" to "Garmin Connect",
    "com.fitbit.FitbitMobile" to "Google Health",
    "com.google.android.apps.fitness" to "Google Fit",
    "com.xiaomi.wearable" to "Mi Fitness",
    "com.huami.watch.hmwatchmanager" to "Zepp",
    "com.strava" to "Strava",
)

private val Workouts = mapOf(
    ExerciseSessionRecord.EXERCISE_TYPE_WALKING to "Walk",
    ExerciseSessionRecord.EXERCISE_TYPE_RUNNING to "Run",
    ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL to "Treadmill run",
    ExerciseSessionRecord.EXERCISE_TYPE_BIKING to "Ride",
    ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY to "Indoor ride",
    ExerciseSessionRecord.EXERCISE_TYPE_HIKING to "Hike",
    ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING to "Strength training",
    ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING to "Weightlifting",
    ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING to "Interval training",
    ExerciseSessionRecord.EXERCISE_TYPE_YOGA to "Yoga",
    ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL to "Pool swim",
    ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER to "Open water swim",
    ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL to "Elliptical",
    ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE to "Rowing",
    ExerciseSessionRecord.EXERCISE_TYPE_BADMINTON to "Badminton",
    ExerciseSessionRecord.EXERCISE_TYPE_CRICKET to "Cricket",
)

/** Turns what [client] holds into one day. Each kind is read by itself, so one that fails leaves the others alone. */
class HealthReader(private val client: HealthConnectClient, private val zone: ZoneId = ZoneId.systemDefault()) {
    suspend fun allowed(): Set<HealthData> {
        val granted = client.permissionController.getGrantedPermissions()
        return Permissions.filterValues { needed -> needed.any { it in granted } }.keys
    }

    private suspend fun <T> quietly(block: suspend () -> T?): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null // Not allowed any more, or Health Connect is busy. The next look tries again.
    }

    private fun Instant.local(): LocalDateTime = LocalDateTime.ofInstant(this, zone)
    private fun nameOf(origin: DataOrigin) = Sources[origin.packageName] ?: "another app"

    suspend fun day(now: Instant, allowed: Set<HealthData>): DayHealth {
        val midnight = now.local().toLocalDate().atStartOfDay(zone).toInstant()
        fun back(days: Long) = TimeRangeFilter.between(now - Duration.ofDays(days), now)

        // Health Connect adds these up itself and leaves out steps counted by both the phone and the watch.
        val steps = if (HealthData.Steps in allowed) quietly { client.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(midnight, now)))[StepsRecord.COUNT_TOTAL]?.toInt() ?: 0 } else null
        val sleep = if (HealthData.Sleep in allowed) quietly {
            // From noon yesterday, so a night that began early still counts in full.
            val from = midnight - Duration.ofHours(12)
            val total = client.aggregate(AggregateRequest(setOf(SleepSessionRecord.SLEEP_DURATION_TOTAL), TimeRangeFilter.between(from, now)))[SleepSessionRecord.SLEEP_DURATION_TOTAL]
            total?.toMinutes()?.toInt()?.takeIf { it > 0 } ?: client.readRecords(ReadRecordsRequest(SleepSessionRecord::class, TimeRangeFilter.between(from, now))).records
                .sumOf { Duration.between(it.startTime, it.endTime).toMinutes() }.toInt().takeIf { it > 0 }
        } else null
        // Some apps write a reading only every few hours, or sync once a day, so this looks back a week.
        val samples = if (HealthData.HeartRate in allowed) quietly {
            client.readRecords(ReadRecordsRequest(HeartRateRecord::class, back(7), ascendingOrder = false, pageSize = 200)).records.flatMap { it.samples }
        } else null
        val latest = samples?.maxByOrNull { it.time }
        val resting = if (HealthData.HeartRate in allowed) quietly {
            client.readRecords(ReadRecordsRequest(RestingHeartRateRecord::class, back(7), ascendingOrder = false, pageSize = 1)).records.firstOrNull()?.beatsPerMinute?.toInt()
        } ?: samples?.let { list -> HeartRateMath.resting(list.filter { it.time > now - Duration.ofDays(1) }.map { it.beatsPerMinute.toInt() }) } else null
        val workouts = if (HealthData.Exercise in allowed) quietly {
            client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, back(7), ascendingOrder = false, pageSize = 5)).records.map {
                val name = it.title?.takeIf(String::isNotBlank) ?: Workouts[it.exerciseType] ?: "Workout"
                WatchWorkout(it.metadata.id, name, it.startTime.local(), Duration.between(it.startTime, it.endTime).toMinutes().toInt(), nameOf(it.metadata.dataOrigin))
            }
        } else null
        return DayHealth(steps, resting, sleep, latest?.beatsPerMinute?.toInt(), latest?.time?.local(), workouts.orEmpty(), now.local().toLocalDate())
    }
}

/** Watch apps such as Samsung Health, Garmin Connect, Mi Fitness and Zepp put their data in Health Connect, and this reads it. */
@Singleton
class HealthConnectRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:AppScope private val scope: CoroutineScope,
) : HealthRepository {
    private var job: Job? = null
    override val access = MutableStateFlow(HealthAccess())
    override val today = MutableStateFlow(DayHealth())
    override val permissions: Set<String> = Permissions.values.flatten().toSet()

    override fun refresh() {
        job?.cancel()
        job = scope.launch {
            val link = when (runCatching { HealthConnectClient.getSdkStatus(context) }.getOrDefault(HealthConnectClient.SDK_UNAVAILABLE)) {
                HealthConnectClient.SDK_AVAILABLE -> HealthLink.Ready
                HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthLink.NeedsInstall
                else -> HealthLink.NotSupported
            }
            if (link != HealthLink.Ready) {
                access.value = HealthAccess(link)
                today.value = DayHealth()
                return@launch
            }
            try {
                val reader = HealthReader(HealthConnectClient.getOrCreate(context))
                val allowed = reader.allowed()
                access.value = HealthAccess(link, allowed)
                today.value = reader.day(Instant.now(), allowed)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Health Connect did not answer. Keep what is on screen and try again next time.
                if (access.value.link == HealthLink.Checking) access.value = HealthAccess(link)
            }
        }
    }
}
