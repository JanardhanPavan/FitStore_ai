package com.fitstore.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.test.core.app.ApplicationProvider
import com.fitstore.app.core.data.RunFile
import com.fitstore.app.core.model.GeoPoint
import com.fitstore.app.core.model.RunRecord
import com.fitstore.app.core.model.Sport
import com.fitstore.app.feature.run.CardBackground
import com.fitstore.app.feature.run.CardLayout
import com.fitstore.app.feature.run.RunCard
import com.fitstore.app.feature.run.RunStat
import java.io.File
import java.time.LocalDateTime
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class RunCardTest {
    private val loop = List(60) { i -> val a = i / 59.0 * 2 * Math.PI; GeoPoint(17.42 + 0.01 * sin(a) + 0.002 * sin(3 * a), 78.47 + 0.014 * cos(a)) }
    private val run = RunRecord(5, "Run to KBR Park", LocalDateTime.of(2027, 1, 2, 6, 30), 10_050, 3_960, 152, listOf(390, 395), 640, loop)

    @Test
    fun `rides show speed and walks and runs show pace`() {
        assertEquals("6:34 /km", RunCard.value(run, RunStat.Pace))
        assertEquals("1h 6m", RunCard.value(run, RunStat.Time))
        val ride = run.copy(sport = Sport.Ride)
        assertEquals("Speed", RunCard.label(ride, RunStat.Pace))
        assertEquals("9.1 km/h", RunCard.value(ride, RunStat.Pace))
    }

    @Test
    fun `the sport is saved with runs and plans`() {
        val ride = run.copy(sport = Sport.Ride)
        assertEquals(listOf(ride), RunFile.read(RunFile.write(emptyList(), listOf(ride))).second)
    }

    @Test
    fun `run pictures are story sized`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val sky = Bitmap.createBitmap(900, 1600, Bitmap.Config.ARGB_8888).also {
            Canvas(it).drawRect(0f, 0f, 900f, 1600f, Paint().apply { shader = LinearGradient(0f, 0f, 0f, 1600f, 0xFF4A7FC1.toInt(), 0xFFB9D3EE.toInt(), Shader.TileMode.CLAMP) })
        }
        val out = System.getenv("RUN_CARDS")
        for ((name, args) in mapOf(
            "stacked-photo" to Triple(CardLayout.Stacked, CardBackground.Photo, listOf(RunStat.Distance, RunStat.Pace, RunStat.Time)),
            "beside-dark" to Triple(CardLayout.Beside, CardBackground.Dark, RunStat.entries.toList()),
            "stacked-clear" to Triple(CardLayout.Stacked, CardBackground.Clear, listOf(RunStat.Distance, RunStat.Pace)),
        )) {
            val card = RunCard.draw(context, run, args.third, args.first, args.second, sky)
            assertEquals(RunCard.WIDTH, card.width)
            assertEquals(RunCard.HEIGHT, card.height)
            out?.let { dir -> File(dir, "$name.png").outputStream().use { card.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        }
    }
}
