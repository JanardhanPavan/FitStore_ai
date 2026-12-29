package com.fitstore.app.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.fitstore.app.core.model.MapPoint
import kotlin.random.Random

@Immutable
data class MapMarker(val progress: Float, val color: Color, val initials: String? = null, val big: Boolean = false)

private class CityPlan(val blocks: List<Rect>, val parks: List<Rect>)

private fun planCity(seed: Int): CityPlan {
    val random = Random(seed)
    fun cuts(): List<Float> = buildList {
        var at = -0.05f
        while (at < 1.05f) {
            add(at)
            at += 0.09f + random.nextFloat() * 0.10f
        }
        add(1.1f)
    }
    val xs = cuts()
    val ys = cuts()
    val blocks = mutableListOf<Rect>()
    val parks = mutableListOf<Rect>()
    for (i in 0 until xs.lastIndex) for (j in 0 until ys.lastIndex) {
        val cell = Rect(xs[i], ys[j], xs[i + 1], ys[j + 1]).deflate(0.007f)
        if (random.nextFloat() < 0.13f) parks += cell else blocks += cell
    }
    return CityPlan(blocks, parks)
}

/**
 * A drawn city map. It stands in for real map tiles until a map provider is chosen, and takes the
 * same inputs a real one needs: a route, how much of it is done, and who is where on it.
 */
@Composable
fun MapCanvas(
    route: List<MapPoint>,
    description: String,
    modifier: Modifier = Modifier,
    seed: Int = 7,
    done: Float = 0f,
    markers: List<MapMarker> = emptyList(),
    showEnds: Boolean = true,
    focusTop: Float = 0f,
    focusBottom: Float = 1f,
) {
    val c = Fit.colors
    val accent = Fit.accent
    val labelStyle = Fit.type.labelSmall
    val measurer = rememberTextMeasurer()
    val plan = remember(seed) { planCity(seed) }
    val land = if (c.isDark) Color(0xFF0F121C) else Color(0xFFE1E5EE)
    val block = if (c.isDark) Color(0xFF1D2233) else Color(0xFFF8F9FC)
    val park = if (c.isDark) Color(0xFF1A3628) else Color(0xFFC9E5C8)
    val water = if (c.isDark) Color(0xFF16344F) else Color(0xFFB5DAF2)

    Canvas(modifier.fillMaxSize().clearAndSetSemantics { contentDescription = description }) {
        clipRect {
            val side = maxOf(size.width, size.height)
            fun scale(r: Rect) = Rect(r.left * side, r.top * side, r.right * side, r.bottom * side)
            drawRect(land)
            val corner = CornerRadius(5.dp.toPx())
            withTransform({
                rotate(-7f, center)
                scale(1.14f, 1.14f, center)
            }) {
                plan.blocks.forEach { val r = scale(it); drawRoundRect(block, r.topLeft, r.size, corner) }
                plan.parks.forEach { val r = scale(it); drawRoundRect(park, r.topLeft, r.size, corner) }
                val river = Path().apply {
                    moveTo(-20f, side * 0.80f)
                    cubicTo(side * 0.25f, side * 0.62f, side * 0.35f, side * 0.98f, side * 0.62f, side * 0.76f)
                    cubicTo(side * 0.8f, side * 0.6f, side * 0.86f, side * 0.72f, side * 1.05f, side * 0.6f)
                }
                drawPath(river, water, style = Stroke(26.dp.toPx(), cap = StrokeCap.Round))
            }

            if (route.size < 2) return@clipRect
            val top = size.height * focusTop
            val area = Size(size.width, size.height * (focusBottom - focusTop))
            val path = routePath(route, area, Offset(0f, top))
            val measure = PathMeasure().apply { setPath(path, false) }
            val round = { w: Float -> Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round) }
            drawPath(path, c.ink.copy(alpha = 0.55f), style = round(11.dp.toPx()))
            drawPath(path, accent.copy(alpha = if (done > 0f) 0.42f else 1f), style = round(5.dp.toPx()))
            if (done > 0f) {
                val part = Path()
                measure.getSegment(0f, measure.length * done.coerceIn(0f, 1f), part, true)
                drawPath(part, accent, style = round(6.dp.toPx()))
            }
            if (showEnds) {
                listOf(0f, measure.length).forEachIndexed { i, d ->
                    val p = measure.getPosition(d)
                    drawCircle(c.ink, 8.dp.toPx(), p)
                    drawCircle(if (i == 0) c.text else accent, 5.dp.toPx(), p)
                }
            }
            markers.forEach { m ->
                val p = measure.getPosition(measure.length * m.progress.coerceIn(0f, 1f))
                val r = (if (m.big) 15.dp else 13.dp).toPx()
                drawCircle(m.color.copy(alpha = 0.25f), r * 1.8f, p)
                drawCircle(Color.White, r + 2.dp.toPx(), p)
                drawCircle(m.color, r, p)
                if (m.initials != null) {
                    val t = measurer.measure(m.initials, labelStyle.copy(color = c.onAccent))
                    drawText(t, topLeft = p - Offset(t.size.width / 2f, t.size.height / 2f))
                }
            }
        }
    }
}

private fun routePath(points: List<MapPoint>, area: Size, origin: Offset): Path {
    fun at(p: MapPoint) = origin + Offset(p.x * area.width, p.y * area.height)
    return Path().apply {
        val first = at(points.first())
        moveTo(first.x, first.y)
        for (i in 1 until points.size) {
            val current = at(points[i])
            if (i == points.lastIndex) {
                lineTo(current.x, current.y)
            } else {
                val next = at(points[i + 1])
                val mid = (current + next) / 2f
                quadraticTo(current.x, current.y, mid.x, mid.y)
            }
        }
    }
}
