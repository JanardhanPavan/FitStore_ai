package com.fitstore.app

import com.fitstore.app.core.data.RunFile
import com.fitstore.app.core.data.SampleFriends
import com.fitstore.app.core.domain.OpenMaps
import com.fitstore.app.core.domain.RunTracker
import com.fitstore.app.core.domain.along
import com.fitstore.app.core.domain.atStop
import com.fitstore.app.core.domain.cameraFor
import com.fitstore.app.core.domain.lengthOf
import com.fitstore.app.core.domain.metersBetween
import com.fitstore.app.core.domain.project
import com.fitstore.app.core.domain.unproject
import com.fitstore.app.core.model.Fix
import com.fitstore.app.core.model.GeoPoint
import com.fitstore.app.core.model.Place
import com.fitstore.app.core.model.RunPlan
import com.fitstore.app.core.model.RunRecord
import java.time.LocalDateTime
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class GeoTest {
    private val home = GeoPoint(17.3616, 78.4747)
    private fun north(m: Double) = GeoPoint(home.lat + m / 111_195, home.lon)
    private fun fix(m: Double, second: Int, accuracy: Float = 5f) = Fix(north(m), accuracy, second * 1_000L)

    @Test
    fun distances() {
        assertEquals(1_000.0, metersBetween(home, north(1_000.0)), 1.0)
        val path = listOf(home, north(100.0), north(400.0))
        assertEquals(400.0, lengthOf(path), 1.0)
        assertEquals(250.0, metersBetween(home, along(path, 250.0)!!), 1.0)
        assertEquals(north(400.0), along(path, 9_000.0))
    }

    @Test
    fun aSteadyRunIsMeasured() {
        val t = RunTracker()
        for (s in 0..600) t.add(fix(s * 3.0, s))
        assertEquals(1_800.0, t.meters, 10.0)
        assertEquals(333, t.paceAt(600_000))
        assertEquals(0, t.paceAt(640_000))
    }

    @Test
    fun standingStillAddsAlmostNothing() {
        val t = RunTracker()
        val random = Random(4)
        // GPS wanders a couple of metres around the real spot.
        for (s in 0..600) t.add(fix(random.nextDouble(-1.8, 1.8), s))
        assertTrue("${t.meters}", t.meters < 5)
    }

    @Test
    fun jumpsAndVagueReadingsAreIgnored() {
        val t = RunTracker()
        t.add(fix(0.0, 0))
        t.add(fix(900.0, 1))
        t.add(fix(500.0, 2, accuracy = 80f))
        t.add(fix(9.0, 3))
        assertEquals(9.0, t.meters, 0.5)
        // The way walked during a break is not part of the run.
        t.breakHere()
        t.add(fix(300.0, 200))
        t.add(fix(309.0, 203))
        assertEquals(18.0, t.meters, 0.5)
    }

    @Test
    fun theCameraShowsEveryPointBetweenThePanels() {
        val points = listOf(home, north(4_000.0), GeoPoint(17.38, 78.52))
        val camera = cameraFor(points, 390f, 800f, top = 190f, bottom = 300f)!!
        for (p in points) {
            val (x, y) = camera.project(p, 390f, 800f)
            assertTrue("$x $y", x in 30f..360f && y in 190f..500f)
            val back = camera.unproject(x, y, 390f, 800f)
            assertEquals(0.0, metersBetween(p, back), 1.0)
        }
        // A single spot sits in the middle of what is left free.
        val (_, y) = cameraFor(listOf(home), 390f, 800f, 190f, 300f)!!.project(home, 390f, 800f)
        assertEquals(345f, y, 1f)
        assertNull(cameraFor(emptyList(), 390f, 800f))
    }

    @Test
    fun answersOfTheMapServices() {
        val found = OpenMaps.places("""{"type":"FeatureCollection","features":[
            {"type":"Feature","geometry":{"type":"Point","coordinates":[78.4738,17.4239]},"properties":{"name":"Hussain Sagar","city":"Hyderabad","state":"Telangana","country":"India"}},
            {"type":"Feature","geometry":{"type":"Point","coordinates":[78.4,17.4]},"properties":{"housenumber":"12","street":"MG Road","city":"Hyderabad"}},
            {"type":"Feature","geometry":{"type":"Point","coordinates":[1,2]},"properties":{}}]}""")
        assertEquals(listOf("Hussain Sagar", "12 MG Road"), found.map { it.name })
        assertEquals("Hyderabad, Telangana, India", found[0].detail)
        assertEquals(GeoPoint(17.4239, 78.4738), found[0].at)
        val route = OpenMaps.route("""{"code":"Ok","routes":[{"distance":1234.6,"geometry":{"type":"LineString","coordinates":[[78.47,17.42],[78.48,17.41]]}}]}""")!!
        assertEquals(1_235, route.meters)
        assertEquals(GeoPoint(17.42, 78.47), route.path[0])
        assertNull(OpenMaps.route("""{"code":"NoRoute","message":"Impossible route"}"""))
        assertTrue(OpenMaps.searchUrl("lb nagar & co", home).endsWith("q=lb+nagar+%26+co&lat=17.36&lon=78.47"))
    }

    @Test
    fun savedRunsComeBackTheSame() {
        val plans = listOf(
            RunPlan(1, "Run to \"the\" lake", Place("Home", "Street 1", home), Place("Lake", "", north(900.0)), listOf(home, north(900.0)), 900, LocalDateTime.of(2027, 1, 2, 6, 30), SampleFriends.take(2), stops = listOf(Place("Cafe", "MG Road", north(300.0)), Place("Park", "", north(600.0)))),
            RunPlan(2, "5 km", Place("Home", "", home), null, emptyList(), 5_000, null),
        )
        val runs = listOf(RunRecord(3, "Open run", LocalDateTime.of(2026, 12, 30, 7, 0), 1_800, 600, null, listOf(333), 126, listOf(home, north(1_800.0))))
        assertEquals(plans to runs, RunFile.read(RunFile.write(plans, runs)))
        // Plans saved by an older version have no stops.
        val old = org.json.JSONObject(RunFile.write(plans, runs)).apply { getJSONArray("plans").let { p -> for (i in 0 until p.length()) p.getJSONObject(i).remove("stops") } }
        assertEquals(plans.map { it.copy(stops = emptyList()) } to runs, RunFile.read(old.toString()))
    }

    @Test
    fun aRouteGoesThroughEveryStopInOrder() {
        val url = OpenMaps.routeUrl(listOf(home, GeoPoint(17.38, 78.48), GeoPoint(17.4239, 78.4738)))
        assertTrue(url, url.endsWith("/foot/78.47470,17.36160;78.48000,17.38000;78.47380,17.42390?overview=full&geometries=geojson"))
    }

    @Test
    fun aStopCountsOnceSomeoneIsThere() {
        assertTrue(atStop(north(270.0), north(300.0), emptyList()))
        assertTrue(!atStop(north(200.0), north(300.0), emptyList()))
        // The stop lies 150 m off the road. Passing it on the road counts.
        val inside = GeoPoint(north(300.0).lat, home.lon + 150 / 106_000.0)
        val road = listOf(home, north(300.0), north(900.0))
        assertTrue(atStop(north(290.0), inside, road))
        assertTrue(!atStop(north(200.0), inside, road))
    }
}
