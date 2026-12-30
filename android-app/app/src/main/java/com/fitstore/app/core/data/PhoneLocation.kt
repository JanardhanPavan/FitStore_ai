package com.fitstore.app.core.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.fitstore.app.core.model.Fix
import com.fitstore.app.core.model.GeoPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

/** Reads GPS straight from Android, so it works on phones without Google services too. */
@Singleton
class PhoneLocationRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @AppScope scope: CoroutineScope,
) : LocationRepository {
    private val manager: LocationManager = context.getSystemService(LocationManager::class.java)
    override val access = MutableStateFlow(read())

    init {
        // Someone can switch location on or off in the quick settings while the app is open.
        ContextCompat.registerReceiver(context, object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = refresh()
        }, IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION), ContextCompat.RECEIVER_EXPORTED)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override val here: StateFlow<Fix?> = access
        .flatMapLatest { if (it == LocationAccess.Ready) fixes() else emptyFlow() }
        .stateIn(scope, SharingStarted.WhileSubscribed(4_000), null)

    override fun refresh() { access.value = read() }

    private fun read(): LocationAccess = when {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED -> LocationAccess.NotAllowed
        !LocationManagerCompat.isLocationEnabled(manager) -> LocationAccess.Off
        else -> LocationAccess.Ready
    }

    @SuppressLint("MissingPermission")
    private fun fixes(): Flow<Fix> = callbackFlow {
        var gpsAt = Long.MIN_VALUE / 2
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                val now = location.elapsedRealtimeNanos / 1_000_000
                // The network position is quick but rough. It only fills in until GPS answers.
                if (location.provider == LocationManager.GPS_PROVIDER) gpsAt = now else if (now - gpsAt < 10_000) return
                trySend(location.toFix())
            }

            // Phones before Android 11 crash without these.
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
            @Deprecated("Old Android versions still call it")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        runCatching {
            val sources = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter { it in manager.allProviders }
            sources.mapNotNull { manager.getLastKnownLocation(it) }
                .filter { SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos < 10 * 60_000_000_000L }
                .maxByOrNull { it.elapsedRealtimeNanos }?.let { trySend(it.toFix()) }
            sources.forEach { manager.requestLocationUpdates(it, 1_000L, 0f, listener, Looper.getMainLooper()) }
        }.onFailure { refresh() }
        awaitClose { manager.removeUpdates(listener) }
    }

    private fun Location.toFix() = Fix(GeoPoint(latitude, longitude), if (hasAccuracy()) accuracy else 100f, elapsedRealtimeNanos / 1_000_000)
}
