package com.fitstore.app.core.data

import android.content.Context
import android.location.Address
import android.location.Geocoder
import com.fitstore.app.core.domain.OpenMaps
import com.fitstore.app.core.domain.metersBetween
import com.fitstore.app.core.model.GeoPoint
import com.fitstore.app.core.model.Sport
import com.fitstore.app.core.model.Place
import com.fitstore.app.core.model.WalkRoute
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONException

/**
 * Photon for search and OSRM for walking routes, both on OpenStreetMap data. They are shared public servers that
 * allow light use, so requests to each are spaced a second apart. A busy app needs its own server or a paid one here.
 * The address search built into Android stands in when Photon finds nothing or does not answer.
 */
@Singleton
class OpenPlacesRepository @Inject constructor(@param:ApplicationContext private val context: Context) : PlacesRepository {
    private class Turn { val lock = Mutex(); var last = 0L }
    private val photon = Turn()
    private val router = Turn()

    override suspend fun search(query: String, near: GeoPoint?): List<Place> = firstOf(
        { OpenMaps.places(get(OpenMaps.searchUrl(query, near), photon)) },
        { builtIn { getFromLocationName(query, 6) } },
    )

    override suspend fun nameOf(at: GeoPoint): Place? = firstOf(
        { OpenMaps.places(get(OpenMaps.nameUrl(at), photon)) },
        { builtIn { getFromLocation(at.lat, at.lon, 1) } },
    ).firstOrNull()

    override suspend fun route(from: GeoPoint, to: GeoPoint, sport: Sport): WalkRoute =
        OpenMaps.route(get(OpenMaps.routeUrl(from, to, sport), router)) ?: WalkRoute(listOf(from, to), metersBetween(from, to).roundToInt(), direct = true)

    /** Asks both at the same time, so a slow first answer does not add to the second. Throws only when both fail. */
    private suspend fun firstOf(first: suspend () -> List<Place>, second: suspend () -> List<Place>): List<Place> = supervisorScope {
        val other = async { second() }
        val best = try {
            first()
        } catch (e: IOException) {
            return@supervisorScope other.await().ifEmpty { throw e }
        } catch (e: JSONException) {
            return@supervisorScope other.await().ifEmpty { throw IOException(e) }
        }
        if (best.isNotEmpty()) {
            other.cancel()
            best
        } else try {
            other.await()
        } catch (_: IOException) {
            emptyList()
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun builtIn(ask: Geocoder.() -> List<Address>?): List<Place> {
        if (!Geocoder.isPresent()) return emptyList()
        return runInterruptible(Dispatchers.IO) { Geocoder(context, Locale.ENGLISH).ask() }.orEmpty().map { a ->
            val line = a.getAddressLine(0).orEmpty()
            // The feature name is often only a house number or a plus code.
            val name = a.featureName?.takeIf { n -> n.count { it.isLetter() } > 3 && '+' !in n } ?: a.thoroughfare ?: a.subLocality ?: line.substringBefore(",").ifEmpty { "Pinned spot" }
            Place(name, listOfNotNull(a.subLocality, a.locality, a.adminArea, a.countryName).distinct().filter { it != name }.take(3).joinToString(", "), GeoPoint(a.latitude, a.longitude))
        }.distinctBy { it.name to it.detail }
    }

    private suspend fun get(url: String, turn: Turn): String {
        turn.lock.withLock {
            val wait = turn.last + 1_000 - System.nanoTime() / 1_000_000
            if (turn.last != 0L && wait > 0) delay(wait)
            turn.last = System.nanoTime() / 1_000_000
        }
        return runInterruptible(Dispatchers.IO) {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 6_000
                connection.readTimeout = 8_000
                connection.setRequestProperty("User-Agent", "FitStore-Android")
                when (val code = connection.responseCode) {
                    HttpURLConnection.HTTP_OK -> connection.inputStream.use { it.readBytes().decodeToString() }
                    // The router answers 400 with a reason, such as no road nearby.
                    HttpURLConnection.HTTP_BAD_REQUEST -> connection.errorStream?.use { it.readBytes().decodeToString() } ?: throw IOException("Map service answered $code")
                    else -> throw IOException("Map service answered $code")
                }
            } finally {
                connection.disconnect()
            }
        }
    }
}
