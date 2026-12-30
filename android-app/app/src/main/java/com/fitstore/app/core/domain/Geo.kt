package com.fitstore.app.core.domain

import com.fitstore.app.core.model.Fix
import com.fitstore.app.core.model.GeoPoint
import com.fitstore.app.core.model.Place
import com.fitstore.app.core.model.Sport
import com.fitstore.app.core.model.WalkRoute
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import org.json.JSONObject

private const val EARTH_M = 6_371_000.0

fun metersBetween(a: GeoPoint, b: GeoPoint): Double {
    val dLat = Math.toRadians(b.lat - a.lat)
    val dLon = Math.toRadians(b.lon - a.lon)
    val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).pow(2)
    return 2 * EARTH_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
}

fun lengthOf(path: List<GeoPoint>): Double = path.zipWithNext { a, b -> metersBetween(a, b) }.sum()

/** Flat map position with both axes from 0 to 1, the same way web maps are drawn. */
fun mercator(p: GeoPoint): Pair<Double, Double> {
    val lat = Math.toRadians(p.lat.coerceIn(-85.0, 85.0))
    return (p.lon + 180) / 360 to (1 - ln(tan(lat) + 1 / cos(lat)) / PI) / 2
}

fun fromMercator(x: Double, y: Double): GeoPoint = GeoPoint(Math.toDegrees(kotlin.math.atan(kotlin.math.sinh(PI * (1 - 2 * y)))), x * 360 - 180)

/** The spot [meters] along a path. Stays on the last point past the end. */
fun along(path: List<GeoPoint>, meters: Double): GeoPoint? {
    if (path.isEmpty()) return null
    var left = meters.coerceAtLeast(0.0)
    for ((a, b) in path.zipWithNext()) {
        val step = metersBetween(a, b)
        if (step > 0 && left <= step) return GeoPoint(a.lat + (b.lat - a.lat) * left / step, a.lon + (b.lon - a.lon) * left / step)
        left -= step
    }
    return path.last()
}

/** How close counts as having been at a stop. */
private const val STOP_REACHED_M = 40.0

/**
 * Whether someone standing at [here] is at [stop]. A stop inside a park or a building can't be reached exactly, so the
 * spot where [path] passes closest to it counts too.
 */
fun atStop(here: GeoPoint, stop: GeoPoint, path: List<GeoPoint>): Boolean =
    metersBetween(here, stop) <= STOP_REACHED_M || path.minByOrNull { metersBetween(it, stop) }?.let { metersBetween(here, it) <= STOP_REACHED_M } == true

fun coordinates(p: GeoPoint): String = String.format(Locale.US, "%.5f, %.5f", p.lat, p.lon)

/** Short distance for people: 340 m, 2.4 km. */
fun distance(meters: Int): String = if (meters < 1000) "$meters m" else String.format(Locale.US, "%.1f km", meters / 1000f)

/**
 * Turns GPS readings into a distance. Readings that are too vague, or that jump faster than anyone runs, are
 * left out, so standing still does not add metres.
 */
class RunTracker {
    var meters = 0.0
        private set
    val track = mutableListOf<GeoPoint>()
    private var last: Fix? = null
    private val recent = ArrayDeque<Pair<Long, Double>>()

    /** Returns true when the reading moved the run forward or gave it its first point. */
    fun add(fix: Fix): Boolean {
        if (fix.accuracyM > WORST_ACCURACY_M) return false
        val from = last
        if (from == null) {
            last = fix
            track += fix.at
            recent += fix.timeMs to meters
            return true
        }
        val step = metersBetween(from.at, fix.at)
        val seconds = (fix.timeMs - from.timeMs) / 1000.0
        if (seconds <= 0) return false
        // A small step can be GPS noise. It is kept once it adds up to more than the reading can be off.
        if (step < maxOf(MIN_STEP_M, fix.accuracyM * 0.4)) return false
        if (step / seconds > FASTEST_M_PER_S) {
            // After a long gap the old point may be the wrong one, so carry on from here without counting the jump.
            if (seconds > 20) { last = fix; track += fix.at }
            return false
        }
        last = fix
        track += fix.at
        meters += step
        recent += fix.timeMs to meters
        while (recent.size > 2 && fix.timeMs - recent.first().first > PACE_WINDOW_MS) recent.removeFirst()
        return true
    }

    /** Seconds per kilometre over the last half minute, or 0 when standing still. */
    fun paceAt(nowMs: Long): Int {
        val first = recent.firstOrNull() ?: return 0
        val newest = recent.last()
        if (nowMs - newest.first > 12_000) return 0
        val moved = newest.second - first.second
        val seconds = (newest.first - first.first) / 1000.0
        return if (moved < 8 || seconds < 4) 0 else (seconds / moved * 1000).roundToInt().coerceAtMost(3_599)
    }

    /** Forgets the last position, so the way covered during a break is not counted. */
    fun breakHere() {
        last = null
        recent.clear()
    }

    companion object {
        const val WORST_ACCURACY_M = 30f
        const val MIN_STEP_M = 4.0
        const val FASTEST_M_PER_S = 11.0
        const val PACE_WINDOW_MS = 30_000L
    }
}

/** Web addresses and answers of the free OpenStreetMap services for search and walking routes. */
object OpenMaps {
    /** The same map in night colors, kept in the app. Its streets come from the same server. */
    const val DARK_STYLE = "asset://map_night.json"
    const val LIGHT_STYLE = "https://tiles.openfreemap.org/styles/liberty"
    private const val PHOTON = "https://photon.komoot.io"
    private const val ROUTER = "https://routing.openstreetmap.de/routed-foot/route/v1/foot"
    /** The same free server's cycling router: it keeps to roads and paths bikes may use. */
    private const val BIKE_ROUTER = "https://routing.openstreetmap.de/routed-bike/route/v1/bike"

    fun searchUrl(query: String, near: GeoPoint?): String =
        "$PHOTON/api/?limit=8&lang=en&q=" + URLEncoder.encode(query, "UTF-8") + (near?.let { "&lat=${short(it.lat, 2)}&lon=${short(it.lon, 2)}" } ?: "")

    fun nameUrl(at: GeoPoint): String = "$PHOTON/reverse?limit=1&lang=en&lat=${short(at.lat, 5)}&lon=${short(at.lon, 5)}"

    /** One route through all [points], in their order. */
    fun routeUrl(points: List<GeoPoint>, sport: Sport = Sport.Run): String =
        (if (sport == Sport.Ride) BIKE_ROUTER else ROUTER) + points.joinToString(";", "/", "?overview=full&geometries=geojson") { "${short(it.lon, 5)},${short(it.lat, 5)}" }

    private fun short(value: Double, digits: Int) = String.format(Locale.US, "%.${digits}f", value)

    fun places(json: String): List<Place> {
        val features = JSONObject(json).getJSONArray("features")
        return (0 until features.length()).mapNotNull { i ->
            val feature = features.getJSONObject(i)
            val at = feature.getJSONObject("geometry").getJSONArray("coordinates")
            val p = feature.getJSONObject("properties")
            fun text(key: String) = p.optString(key).takeIf { it.isNotBlank() }
            val street = text("street")?.let { s -> listOfNotNull(text("housenumber"), s).joinToString(" ") }
            val name = text("name") ?: street ?: text("district") ?: text("city") ?: return@mapNotNull null
            val detail = listOfNotNull(street, text("district"), text("city"), text("state"), text("country")).distinct().filter { it != name }.take(3).joinToString(", ")
            Place(name, detail, GeoPoint(at.getDouble(1), at.getDouble(0)))
        }.distinctBy { it.name to it.detail }
    }

    /** Null when the two spots can't be joined on foot. */
    fun route(json: String): WalkRoute? {
        val answer = JSONObject(json)
        if (answer.optString("code") != "Ok") return null
        val best = answer.getJSONArray("routes").optJSONObject(0) ?: return null
        val line = best.getJSONObject("geometry").getJSONArray("coordinates")
        val path = List(line.length()) { i -> line.getJSONArray(i).let { GeoPoint(it.getDouble(1), it.getDouble(0)) } }
        return if (path.size < 2) null else WalkRoute(path, best.getDouble("distance").roundToInt())
    }
}

/** Where a map looks. Zoom 0 shows the whole world 512 dp wide, and each step doubles it. */
data class Camera(val center: GeoPoint, val zoom: Double)

private const val WORLD_DP = 512.0

/**
 * The closest view that shows all [points] in a map of [width] by [height] dp. [top] and [bottom] are covered by panels,
 * so the points land in between.
 */
fun cameraFor(points: List<GeoPoint>, width: Float, height: Float, top: Float = 0f, bottom: Float = 0f, side: Float = 36f, closest: Double = 16.0): Camera? {
    if (points.isEmpty()) return null
    val spots = points.map(::mercator)
    val x0 = spots.minOf { it.first }
    val x1 = spots.maxOf { it.first }
    val y0 = spots.minOf { it.second }
    val y1 = spots.maxOf { it.second }
    val room = maxOf(width - 2 * side, 40f)
    val tall = maxOf(height - top - bottom - 2 * side, 40f)
    fun fit(space: Float, span: Double) = if (span <= 0) closest else ln(space / (WORLD_DP * span)) / ln(2.0)
    val zoom = minOf(fit(room, x1 - x0), fit(tall, y1 - y0), closest).coerceAtLeast(1.0)
    val world = WORLD_DP * 2.0.pow(zoom)
    return Camera(fromMercator((x0 + x1) / 2, (y0 + y1) / 2 + (bottom - top) / 2 / world), zoom)
}

/** Where a spot lands in a map of [width] by [height] dp. */
fun Camera.project(p: GeoPoint, width: Float, height: Float): Pair<Float, Float> {
    val world = WORLD_DP * 2.0.pow(zoom)
    val (cx, cy) = mercator(center)
    val (x, y) = mercator(p)
    return ((x - cx) * world + width / 2).toFloat() to ((y - cy) * world + height / 2).toFloat()
}

/** The spot under a tap, the other way round from [project]. */
fun Camera.unproject(x: Float, y: Float, width: Float, height: Float): GeoPoint {
    val world = WORLD_DP * 2.0.pow(zoom)
    val (cx, cy) = mercator(center)
    return fromMercator(cx + (x - width / 2) / world, cy + (y - height / 2) / world)
}
