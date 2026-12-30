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
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.fitstore.app.core.model.Fix
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

private val Position = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

/** Reads the position through Google's location service, or straight from Android on phones without it. */
@Singleton
class PhoneLocationRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @AppScope scope: CoroutineScope,
) : LocationRepository {
    private val manager: LocationManager = context.getSystemService(LocationManager::class.java)
    override val access = MutableStateFlow(read())
    /** Switching from approximate to precise starts the readings again, more exactly. */
    private val precise = MutableStateFlow(isPrecise())

    init {
        // Someone can switch location on or off in the quick settings while the app is open.
        ContextCompat.registerReceiver(context, object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = refresh()
        }, IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION), ContextCompat.RECEIVER_EXPORTED)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override val here: StateFlow<Fix?> = combine(access, precise, ::Pair)
        .flatMapLatest { (now, _) -> if (now == LocationAccess.Ready) fixes() else emptyFlow() }
        .stateIn(scope, SharingStarted.WhileSubscribed(4_000), null)

    private fun isPrecise() = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    override fun refresh() {
        access.value = read()
        precise.value = isPrecise()
    }

    private fun read(): LocationAccess = when {
        // "Approximate" is enough to show the person on the map. A run asks for the precise one.
        Position.none { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED } -> LocationAccess.NotAllowed
        !LocationManagerCompat.isLocationEnabled(manager) -> LocationAccess.Off
        else -> LocationAccess.Ready
    }

    private fun hasPlayServices() = runCatching {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
    }.getOrDefault(false)

    /**
     * Google's location service mixes GPS, Wi-Fi and phone masts, so it finds people indoors in seconds and
     * keeps following them. Phones without it read the providers one by one.
     */
    @SuppressLint("MissingPermission")
    private fun fixes(): Flow<Fix> = callbackFlow {
        var gpsAt = Long.MIN_VALUE / 2
        var newest = Long.MIN_VALUE
        fun send(location: Location) {
            val at = location.elapsedRealtimeNanos / 1_000_000
            if (at < newest) return
            newest = at
            trySend(location.toFix())
        }
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                val now = location.elapsedRealtimeNanos / 1_000_000
                // The network position is quick but rough. It only fills in until GPS answers.
                if (location.provider == LocationManager.GPS_PROVIDER) gpsAt = now else if (location.provider == LocationManager.NETWORK_PROVIDER && now - gpsAt < 10_000) return
                send(location)
            }

            // Phones before Android 11 crash without these.
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
            @Deprecated("Old Android versions still call it")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        var usingManager = false
        fun useManager() {
            if (usingManager) return
            usingManager = true
            runCatching {
                val sources = buildList {
                    if (Build.VERSION.SDK_INT >= 31) add(LocationManager.FUSED_PROVIDER)
                    add(LocationManager.GPS_PROVIDER)
                    add(LocationManager.NETWORK_PROVIDER)
                }.filter { it in manager.allProviders }
                sources.mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
                    .filter { SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos < 10 * 60_000_000_000L }
                    .maxByOrNull { it.elapsedRealtimeNanos }?.let(::send)
                sources.forEach { manager.requestLocationUpdates(it, 1_000L, 0f, listener, Looper.getMainLooper()) }
            }.onFailure { refresh() }
        }

        val fused = if (hasPlayServices()) LocationServices.getFusedLocationProviderClient(context) else null
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) = result.locations.forEach(::send)
        }
        if (fused == null) {
            useManager()
        } else {
            val priority = if (isPrecise()) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY
            runCatching {
                fused.lastLocation.addOnSuccessListener { it?.let(::send) }
                fused.getCurrentLocation(CurrentLocationRequest.Builder().setPriority(priority).setMaxUpdateAgeMillis(30_000).build(), null)
                    .addOnSuccessListener { it?.let(::send) }
                val request = LocationRequest.Builder(priority, 1_000L).setMinUpdateIntervalMillis(500L).setWaitForAccurateLocation(false).build()
                fused.requestLocationUpdates(request, callback, Looper.getMainLooper()).addOnFailureListener { useManager() }
            }.onFailure { useManager() }
        }
        awaitClose {
            fused?.let { runCatching { it.removeLocationUpdates(callback) } }
            manager.removeUpdates(listener)
        }
    }

    private fun Location.toFix() = Fix(GeoPoint(latitude, longitude), if (hasAccuracy()) accuracy else 100f, elapsedRealtimeNanos / 1_000_000)
}
