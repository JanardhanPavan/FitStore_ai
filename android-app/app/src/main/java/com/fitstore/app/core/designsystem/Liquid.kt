package com.fitstore.app.core.designsystem

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Where something on screen was tapped, so what it opens can grow out of it and go back into it. */
class TapOrigin(private val coordinates: LayoutCoordinates, val color: Color, private val at: Long) {
    private var last = coordinates.takeIf { it.isAttached }?.boundsInRoot() ?: Rect.Zero

    /** Follows the control while it is on screen, and remembers its last place after that. */
    val bounds: Rect
        get() {
            if (coordinates.isAttached) coordinates.boundsInRoot().takeIf { it.width > 1f && it.height > 1f }?.let { last = it }
            return last
        }

    val isFresh: Boolean get() = SystemClock.uptimeMillis() - at < 700 && bounds.width > 1f
}

/** Remembers the last tap. Not state on purpose: nothing redraws because of a tap alone. */
class Taps {
    private var last: TapOrigin? = null

    fun record(coordinates: LayoutCoordinates?, color: Color) {
        last = coordinates?.let { TapOrigin(it, color, SystemClock.uptimeMillis()) }
    }

    fun fresh(): TapOrigin? = last?.takeIf { it.isFresh }
}

val LocalTaps = staticCompositionLocalOf { Taps() }

/** One rounded panel, in pixels. */
@Stable
data class Drop(val rect: Rect, val radius: Float, val color: Color)

fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/** Smooth 0 to 1 while [x] goes from [from] to [to]. */
fun ease(x: Float, from: Float = 0f, to: Float = 1f): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3 - 2 * t)
}

fun mix(a: Color, b: Color, t: Float): Color {
    val p = t.coerceIn(0f, 1f)
    return Color(mix(a.red, b.red, p), mix(a.green, b.green, p), mix(a.blue, b.blue, p), mix(a.alpha, b.alpha, p))
}

/** Between two rectangles. [t] may pass 1 for a moment, which is the bounce. */
fun mix(a: Rect, b: Rect, t: Float): Rect {
    val w = mix(a.width, b.width, t).coerceAtLeast(2f)
    val h = mix(a.height, b.height, t).coerceAtLeast(2f)
    val c = Offset(mix(a.center.x, b.center.x, t), mix(a.center.y, b.center.y, t))
    return Rect(Offset(c.x - w / 2, c.y - h / 2), Size(w, h))
}

/** The corner of a tapped control: round for buttons and chips, softer for cards. */
fun cornerOf(rect: Rect, card: Float): Float = minOf(rect.height / 2, rect.width / 2, card)

/**
 * Rounded panels that move together, such as a sheet with its close button. Later ones lie on top.
 *
 * @param outset how far the drawing may reach past the layout, for the bounce
 */
@Composable
fun Drops(drops: Density.() -> List<Drop>, modifier: Modifier = Modifier, outset: Dp = 0.dp, alpha: () -> Float = { 1f }) {
    val c = Fit.colors
    val base = c.inkRaised
    val edge = Brush.verticalGradient(listOf(c.edgeLight, c.edgeShade))
    Box(
        modifier.outset(outset).clipToBounds().drawBehind {
            val a = alpha().coerceIn(0f, 1f)
            val by = outset.toPx()
            drops(this).forEach { d ->
                val at = d.rect.topLeft + Offset(by, by)
                val round = CornerRadius(d.radius)
                // The panel has to be nearly solid to stay readable.
                drawRoundRect(base, at, d.rect.size, round, alpha = 0.95f * a)
                drawRoundRect(d.color, at, d.rect.size, round, alpha = d.color.alpha * a)
                drawRoundRect(edge, at, d.rect.size, round, alpha = a, style = Stroke(0.8.dp.toPx()))
            }
        },
    )
}

/** Takes the size it is given, and draws [by] further on every side. */
private fun Modifier.outset(by: Dp) = layout { m, k ->
    val o = by.roundToPx()
    val p = m.measure(Constraints.fixed(k.maxWidth + 2 * o, k.maxHeight + 2 * o))
    layout(k.maxWidth, k.maxHeight) { p.place(-o, -o) }
}
