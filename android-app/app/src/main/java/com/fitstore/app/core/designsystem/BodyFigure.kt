package com.fitstore.app.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.fitstore.app.core.model.Muscle
import com.fitstore.app.core.model.Physique
import kotlin.math.PI
import kotlin.math.atan2

/** The person's own shape. Every figure in the app is drawn with it. */
val LocalPhysique = staticCompositionLocalOf { Physique() }

/** A closed curve that runs smoothly through every point. */
internal fun smoothPath(points: List<Offset>): Path = Path().apply {
    val n = points.size
    moveTo(points[0].x, points[0].y)
    for (i in 0 until n) {
        val a = points[(i + n - 1) % n]
        val b = points[i]
        val c = points[(i + 1) % n]
        val d = points[(i + 2) % n]
        cubicTo(b.x + (c.x - a.x) / 6, b.y + (c.y - a.y) / 6, c.x - (d.x - b.x) / 6, c.y - (d.y - b.y) / 6, c.x, c.y)
    }
    close()
}

/**
 * The standing figure seen from the front or back. All positions are shares of body height: x is 0
 * on the middle line and y runs from 0 at the top of the head to 1 at the floor.
 */
class StandingBody(private val p: Physique) {
    private val armTop = Offset(p.shoulders / 2 - p.arm * 0.62f, 0.205f)
    private val elbow = armTop + Offset(0.052f, 0.165f)
    private val wrist = elbow + Offset(0.040f, 0.145f)
    private val hand = wrist + Offset(0.012f, 0.045f)
    private val hip = Offset((p.hips - p.thigh) / 2, 0.515f)
    private val knee = Offset(hip.x * 0.92f + 0.004f, 0.725f)
    private val ankle = Offset(hip.x * 0.86f + 0.006f, 0.945f)

    /** Mirrors the right half to the left. */
    private fun mirrored(half: List<Offset>) = half + half.asReversed().map { Offset(-it.x, it.y) }

    val torso: Path = smoothPath(
        mirrored(
            listOf(
                Offset(0.026f, 0.095f), Offset(0.030f, 0.145f), Offset(p.shoulders * 0.30f, 0.176f), Offset(p.shoulders * 0.43f, 0.200f),
                Offset(p.chest * 0.52f, 0.262f), Offset(p.chest * 0.50f, 0.302f), Offset((p.chest * 0.35f + p.waist * 0.65f) / 2, 0.345f),
                Offset(p.waist / 2, 0.390f), Offset((p.waist * 0.45f + p.hips * 0.55f) / 2, 0.440f), Offset(p.hips / 2, 0.500f),
                Offset(p.hips * 0.44f, 0.545f), Offset(0.012f, 0.545f),
            ),
        ),
    )

    /**
     * One smooth outline around a bent line. A station is a place along [line], where 1.5 is half way
     * down its second part, with the width on the outer and inner side.
     */
    private fun around(line: List<Offset>, stations: List<Triple<Float, Float, Float>>): Path {
        val whole = line.last() - line.first()
        val out = Offset(whole.y, -whole.x) / whole.getDistance()
        fun on(t: Float): Offset {
            val i = t.toInt().coerceIn(0, line.size - 2)
            return line[i] + (line[i + 1] - line[i]) * (t - i)
        }
        return smoothPath(stations.map { (t, outer, _) -> on(t) + out * outer } + stations.asReversed().map { (t, _, inner) -> on(t) - out * inner })
    }

    private val rightLeg: Path = run {
        val w = p.thigh
        val c = p.calf
        val knees = (w * 0.68f + c) / 2
        around(
            listOf(hip, knee, ankle, ankle + Offset(0.006f, 0.054f)),
            listOf(
                Triple(-0.10f, w * 0.42f, w * 0.30f), Triple(0.12f, w * 0.51f, w * 0.50f), Triple(0.45f, w * 0.50f, w * 0.50f), Triple(0.80f, w * 0.39f, w * 0.41f),
                Triple(1f, knees * 0.50f, knees * 0.50f), Triple(1.27f, c * 0.53f, c * 0.47f), Triple(1.60f, c * 0.38f, c * 0.37f), Triple(1.92f, c * 0.27f, c * 0.27f),
                Triple(2.20f, 0.021f, 0.019f), Triple(2.75f, 0.029f, 0.018f), Triple(3f, 0.020f, 0.014f),
            ),
        )
    }

    private val rightArm: Path = run {
        val w = p.arm
        around(
            listOf(armTop, elbow, wrist, hand),
            listOf(
                Triple(-0.14f, w * 0.26f, w * 0.30f), Triple(0.04f, w * 0.59f, w * 0.52f), Triple(0.28f, w * 0.60f, w * 0.50f), Triple(0.62f, w * 0.50f, w * 0.50f),
                Triple(0.98f, w * 0.39f, w * 0.38f), Triple(1.22f, w * 0.43f, w * 0.40f), Triple(1.60f, w * 0.33f, w * 0.33f), Triple(1.98f, w * 0.23f, w * 0.23f),
                Triple(2.45f, 0.016f, 0.019f), Triple(2.95f, 0.013f, 0.014f), Triple(3.20f, 0.006f, 0.006f),
            ),
        )
    }

    private val head: Path = smoothPath(mirrored(listOf(Offset(0.020f, 0.001f), Offset(0.042f, 0.028f), Offset(0.045f, 0.062f), Offset(0.036f, 0.098f), Offset(0.016f, 0.126f))))

    private fun flip(path: Path) = Path().apply { addPath(path); transform(androidx.compose.ui.graphics.Matrix().apply { scale(-1f, 1f) }) }

    val legs: Path = Path.combine(PathOperation.Union, rightLeg, flip(rightLeg))
    val arms: List<Path> = listOf(rightArm, flip(rightArm))
    val trunk: Path = Path.combine(PathOperation.Union, torso, legs)
    val outline: Path = (arms + head).fold(trunk) { all, part -> Path.combine(PathOperation.Union, all, part) }
    val headPath: Path get() = head

    internal class Spot(val muscle: Muscle, val shape: Path)

    private fun oval(center: Offset, w: Float, h: Float, turn: Float = 0f): Path = Path().apply {
        addOval(Rect(-w / 2, -h / 2, w / 2, h / 2))
        transform(androidx.compose.ui.graphics.Matrix().apply { translate(center.x, center.y); rotateZ(turn) })
    }

    private fun along(a: Offset, b: Offset) = atan2(b.y - a.y, b.x - a.x) * 180f / PI.toFloat() - 90f

    private fun pairOf(muscle: Muscle, shape: Path) = listOf(Spot(muscle, shape), Spot(muscle, flip(shape)))

    internal fun muscles(back: Boolean): List<Spot> {
        val armTurn = along(armTop, elbow)
        val shoulderCap = pairOf(Muscle.Shoulders, oval(lerp(armTop, elbow, 0.10f) + Offset(p.arm * 0.06f, 0f), p.arm * 1.02f, 0.066f, armTurn))
        // The biceps faces forward and the triceps backward, so the same spot means one or the other.
        val upperArm = pairOf(if (back) Muscle.Triceps else Muscle.Biceps, oval(lerp(armTop, elbow, 0.62f), p.arm * 0.74f, 0.092f, armTurn))
        val thighTurn = along(hip, knee)
        val c = p.chest
        return if (!back) {
            val pec = smoothPath(listOf(Offset(0.004f, 0.212f), Offset(c * 0.24f, 0.203f), Offset(c * 0.47f, 0.222f), Offset(c * 0.48f, 0.252f), Offset(c * 0.28f, 0.278f), Offset(0.005f, 0.270f)))
            val abs = (0..2).flatMap { row ->
                val top = 0.290f + row * 0.042f
                val w = p.waist * 0.20f
                pairOf(Muscle.Core, Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0.003f, top, 0.003f + w, top + 0.037f, 0.010f, 0.010f)) })
            } + pairOf(Muscle.Core, oval(Offset(p.waist * 0.34f, 0.372f), p.waist * 0.17f, 0.105f, 6f))
            val quads = pairOf(Muscle.Legs, oval(lerp(hip, knee, 0.52f) + Offset(p.thigh * 0.16f, 0f), p.thigh * 0.46f, 0.150f, thighTurn - 2f)) +
                pairOf(Muscle.Legs, oval(lerp(hip, knee, 0.66f) - Offset(p.thigh * 0.20f, 0f), p.thigh * 0.34f, 0.105f, thighTurn + 5f))
            pairOf(Muscle.Chest, pec) + abs + quads + shoulderCap + upperArm
        } else {
            val traps = smoothPath(listOf(Offset(0.003f, 0.152f), Offset(0.022f, 0.158f), Offset(p.shoulders * 0.27f, 0.186f), Offset(c * 0.22f, 0.214f), Offset(0.003f, 0.292f)))
            val lat = smoothPath(listOf(Offset(c * 0.25f, 0.226f), Offset(c * 0.47f, 0.238f), Offset(c * 0.48f, 0.285f), Offset((c * 0.4f + p.waist * 0.6f) * 0.42f, 0.345f), Offset(0.007f, 0.405f), Offset(0.006f, 0.315f)))
            val glute = oval(Offset(p.hips * 0.235f, 0.502f), p.hips * 0.44f, 0.078f, -8f)
            val hams = pairOf(Muscle.Legs, oval(lerp(hip, knee, 0.56f) + Offset(p.thigh * 0.17f, 0f), p.thigh * 0.36f, 0.120f, thighTurn)) +
                pairOf(Muscle.Legs, oval(lerp(hip, knee, 0.56f) - Offset(p.thigh * 0.19f, 0f), p.thigh * 0.34f, 0.115f, thighTurn))
            val calves = pairOf(Muscle.Legs, oval(lerp(knee, ankle, 0.27f) + Offset(p.calf * 0.20f, 0f), p.calf * 0.40f, 0.088f)) +
                pairOf(Muscle.Legs, oval(lerp(knee, ankle, 0.29f) - Offset(p.calf * 0.20f, 0f), p.calf * 0.38f, 0.092f))
            pairOf(Muscle.Back, traps) + pairOf(Muscle.Back, lat) + pairOf(Muscle.Glutes, glute) + hams + calves + shoulderCap + upperArm
        }
    }
}

/**
 * The person's figure from the front or the back, with no face. Muscles turn light red as [worked]
 * goes from 0 to 1.
 */
@Composable
fun BodyFigure(physique: Physique, name: String, modifier: Modifier = Modifier, back: Boolean = false, worked: Map<Muscle, Float> = emptyMap()) {
    val dark = Fit.colors.isDark
    val body = remember(physique) { StandingBody(physique) }
    val muscles = remember(body, back) { body.muscles(back) }
    Canvas(modifier.aspectRatio(0.52f).semantics { contentDescription = name }) {
        val tall = size.height * 0.95f
        drawOval((if (dark) Color.Black else Color(0xFF6B7288)).copy(alpha = 0.35f), Offset(size.width * 0.16f, size.height * 0.945f), Size(size.width * 0.68f, size.height * 0.04f))
        translate(size.width / 2, size.height * 0.015f) {
            scale(tall, tall, Offset.Zero) { drawStanding(body, muscles, worked, dark) }
        }
    }
}

private fun DrawScope.drawStanding(body: StandingBody, muscles: List<StandingBody.Spot>, worked: Map<Muscle, Float>, dark: Boolean) {
    val tones = if (dark) listOf(Color(0xFFF4F5FA), Color(0xFF8D94AB)) else listOf(Color(0xFF59607A), Color(0xFF232838))
    val fill = Brush.linearGradient(tones, Offset(-0.15f, 0f), Offset(0.18f, 1f))
    val shade = Color.Black.copy(alpha = if (dark) 0.10f else 0.22f)
    val crease = Stroke(0.0022f)
    body.arms.forEach { drawPath(it, fill) }
    drawPath(body.trunk, fill)
    // Shorts end at mid thigh and follow the hips.
    clipPath(body.trunk) { drawRect(if (dark) Color(0xFF454C68) else Color(0xFF7F879F), Offset(-0.5f, 0.455f), Size(1f, 0.135f)) }
    clipPath(body.outline) {
        muscles.forEach { spot ->
            val level = (worked[spot.muscle] ?: 0f).coerceIn(0f, 1f)
            if (level > 0f) drawPath(spot.shape, MuscleRed.copy(alpha = 0.25f + 0.7f * level)) else drawPath(spot.shape, shade.copy(alpha = shade.alpha * 0.45f))
            drawPath(spot.shape, shade, style = crease)
        }
    }
    drawPath(body.headPath, fill)
}
