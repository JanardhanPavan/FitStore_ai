package com.fitstore.app.feature.run

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.fitstore.app.R
import com.fitstore.app.core.domain.clock
import com.fitstore.app.core.domain.km
import com.fitstore.app.core.domain.paceOrSpeed
import com.fitstore.app.core.model.GeoPoint
import com.fitstore.app.core.model.RunRecord
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

/** A number the person can put on their run picture. */
enum class RunStat(val label: String) { Distance("Distance"), Pace("Pace"), Time("Time"), Calories("Calories"), HeartRate("Heart rate") }

/** Stacked puts the numbers in a column above the route. Beside puts them in two columns with the route next to them. */
enum class CardLayout(val label: String) { Stacked("Stacked"), Beside("Beside the route") }

/** What sits behind the numbers. Clear leaves it see-through, to lay on a story photo as a sticker. */
enum class CardBackground(val label: String) { Photo("My photo"), Dark("Dark"), Clear("See-through") }

/** The run as a picture for an Instagram or WhatsApp story: 1080 by 1920, with the route and the chosen numbers. */
object RunCard {
    const val WIDTH = 1080
    const val HEIGHT = 1920
    private const val ROUTE = 0xFFFC5200.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()

    fun value(run: RunRecord, stat: RunStat): String? = when (stat) {
        RunStat.Distance -> "${km(run.meters)} km"
        RunStat.Pace -> paceOrSpeed(run.sport, run.paceSecPerKm).let { (v, u) -> "$v $u" }
        RunStat.Time -> longTime(run.seconds)
        RunStat.Calories -> "${run.calories} Cal"
        RunStat.HeartRate -> run.avgHeartRate?.let { "$it bpm" }
    }

    /** Rides show speed where runs and walks show pace. */
    fun label(run: RunRecord, stat: RunStat): String = if (stat == RunStat.Pace && run.sport.showsSpeed) "Speed" else stat.label

    /** "1h 6m" for an hour or more, otherwise "32:10". */
    private fun longTime(seconds: Int): String = if (seconds >= 3600) "${seconds / 3600}h ${seconds % 3600 / 60}m" else clock(seconds)

    fun draw(context: Context, run: RunRecord, stats: List<RunStat>, layout: CardLayout, background: CardBackground, photo: Bitmap?): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        val display = runCatching { ResourcesCompat.getFont(context, R.font.bricolage_grotesque) }.getOrNull() ?: Typeface.DEFAULT
        val body = runCatching { ResourcesCompat.getFont(context, R.font.figtree) }.getOrNull() ?: Typeface.DEFAULT
        val onPhoto = background != CardBackground.Dark
        fun paint(size: Float, face: Typeface, bold: Boolean, alpha: Int = 255) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = WHITE
            this.alpha = alpha
            textSize = size
            typeface = Typeface.create(face, if (bold) Typeface.BOLD else Typeface.NORMAL)
            // A soft shadow keeps white text readable on a bright sky.
            if (onPhoto) setShadowLayer(10f, 0f, 2f, 0x99000000.toInt())
        }

        when (background) {
            CardBackground.Photo -> if (photo != null) cover(c, photo) else dark(c)
            CardBackground.Dark -> dark(c)
            CardBackground.Clear -> Unit
        }

        val shown = stats.mapNotNull { s -> value(run, s)?.let { label(run, s) to it } }
        when (layout) {
            CardLayout.Stacked -> {
                var y = 560f
                shown.forEach { (label, value) ->
                    centered(c, label, y, paint(38f, body, false, 230))
                    centered(c, value, y + 104f, paint(104f, display, true))
                    y += 220f
                }
                drawRoute(c, run.track, RectF(240f, y + 20f, WIDTH - 240f, min(y + 420f, HEIGHT - 300f)))
            }
            CardLayout.Beside -> {
                val top = HEIGHT * 0.36f
                shown.forEachIndexed { i, (label, value) ->
                    val x = 72f + (i % 2) * 330f
                    val y = top + (i / 2) * 210f
                    c.drawText(label, x, y, paint(34f, body, false, 230))
                    c.drawText(value, x, y + 86f, paint(68f, display, true))
                }
                drawRoute(c, run.track, RectF(WIDTH * 0.66f, top - 120f, WIDTH - 60f, top + 560f))
            }
        }
        centered(c, "F I T S T O R E", HEIGHT - 170f, paint(44f, display, true))
        return bitmap
    }

    private fun centered(c: Canvas, text: String, y: Float, p: Paint) = c.drawText(text, (WIDTH - p.measureText(text)) / 2, y, p)

    private fun dark(c: Canvas) {
        c.drawColor(0xFF0A0C13.toInt())
        val glow = Paint(Paint.ANTI_ALIAS_FLAG)
        glow.shader = RadialGradient(WIDTH * 0.8f, 260f, 900f, 0x66FF7A4D, 0x00FF7A4D, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), glow)
        glow.shader = RadialGradient(WIDTH * 0.1f, HEIGHT - 200f, 1000f, 0x555CC8F5, 0x005CC8F5, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), glow)
    }

    /** Fills the picture with [photo], cropped and not squeezed, a little darker at the top and bottom. */
    private fun cover(c: Canvas, photo: Bitmap) {
        val scale = max(WIDTH / photo.width.toFloat(), HEIGHT / photo.height.toFloat())
        val w = WIDTH / scale
        val h = HEIGHT / scale
        val src = Rect(((photo.width - w) / 2).toInt(), ((photo.height - h) / 2).toInt(), ((photo.width + w) / 2).toInt(), ((photo.height + h) / 2).toInt())
        c.drawBitmap(photo, src, Rect(0, 0, WIDTH, HEIGHT), Paint(Paint.FILTER_BITMAP_FLAG))
        val shade = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, HEIGHT.toFloat(), intArrayOf(0x55000000, 0x11000000, 0x11000000, 0x66000000), floatArrayOf(0f, 0.3f, 0.7f, 1f), Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), shade)
    }

    /** The route as one line, fitted into [box] with north up. */
    private fun drawRoute(c: Canvas, track: List<GeoPoint>, box: RectF) {
        if (track.size < 2 || box.height() < 80f) return
        val midLat = track.map { it.lat }.average()
        val squeeze = cos(midLat * PI / 180)
        val xs = track.map { it.lon * squeeze }
        val ys = track.map { -it.lat }
        val spanX = (xs.max() - xs.min()).coerceAtLeast(1e-9)
        val spanY = (ys.max() - ys.min()).coerceAtLeast(1e-9)
        val scale = min(box.width() / spanX, box.height() / spanY)
        val offX = box.left + (box.width() - spanX * scale) / 2
        val offY = box.top + (box.height() - spanY * scale) / 2
        val path = Path()
        track.indices.forEach { i ->
            val x = (offX + (xs[i] - xs.min()) * scale).toFloat()
            val y = (offY + (ys[i] - ys.min()) * scale).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 12f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = ROUTE
            setShadowLayer(8f, 0f, 2f, 0x66000000)
        }
        c.drawPath(path, line)
    }

    /** Reads a photo the person picked, small enough to draw quickly. */
    fun loadPhoto(context: Context, uri: Uri): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 2000) sample *= 2
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
    }.getOrNull()

    /** Puts the picture in the app's private cache and returns a link other apps may read. Nothing goes to the gallery. */
    fun forSharing(context: Context, bitmap: Bitmap): Uri {
        val folder = File(context.cacheDir, "shared").apply { mkdirs() }
        folder.listFiles()?.forEach { it.delete() }
        val file = File(folder, "FitStore-run-${System.currentTimeMillis()}.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
    }
}
