package com.fitstore.app.core.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import com.fitstore.app.core.domain.Bones
import com.fitstore.app.core.domain.Joint
import com.fitstore.app.core.domain.JointPoint
import com.fitstore.app.core.domain.Motions
import com.fitstore.app.core.domain.PoseFrame
import com.fitstore.app.core.domain.angle
import com.fitstore.app.core.model.Equipment
import com.fitstore.app.core.model.Exercise
import com.fitstore.app.core.model.Motion
import com.fitstore.app.core.model.Muscle
import com.fitstore.app.core.model.Physique
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.roundToInt

/** Marks the muscles an exercise works. The ones it works hardest get this color in full, helpers a paler one. */
val MuscleRed = Color(0xFFFF6B6B)
private val HelperRed = Color(0xFFF7B4B8)

/** The moving figure that shows how an [exercise] goes, with the muscles it works in light red. */
@Composable
fun PoseFigure(exercise: Exercise, modifier: Modifier = Modifier, moving: Boolean = true, name: String = exercise.name) {
    val motion = exercise.motion
    val works = (listOf(exercise.muscle) + exercise.also).joinToString { it.label.lowercase() }
    val kit = Fit.accent
    val physique = LocalPhysique.current
    val dark = Fit.colors.isDark
    val phase = if (moving) {
        rememberInfiniteTransition(label = "pose").animateFloat(0f, 1f, infiniteRepeatable(tween(3000, easing = LinearEasing)), label = "phase")
    } else {
        null
    }
    Canvas(modifier.aspectRatio(1f).semantics { contentDescription = "Figure showing $name, works $works" }) {
        // Read here, not in composition, so each frame only redraws.
        val t = phase?.let { Motions.wave(it.value) } ?: 0.72f
        drawMannequin(Motions.frame(motion, t), exercise, physique, kit, dark, Offset.Zero, size.minDimension)
    }
}

/** Names the red parts of the figure: the main muscle first, then the helpers. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MuscleKey(exercise: Exercise, modifier: Modifier = Modifier) {
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        (listOf(exercise.muscle) + exercise.also).forEach { muscle ->
            val main = muscle == exercise.muscle
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(11.dp).background(if (main) MuscleRed else HelperRed, CircleShape))
                Text(if (main) "${muscle.label}, main" else muscle.label, style = Fit.type.labelLarge, color = if (main) Fit.colors.text else Fit.colors.textMuted)
            }
        }
    }
}

/** A limb that narrows from [ra] to [rb], with round ends. */
private fun limbPath(a: Offset, b: Offset, ra: Float, rb: Float): Path {
    val turn = atan2(b.y - a.y, b.x - a.x) * 180f / PI.toFloat()
    return Path().apply {
        arcTo(Rect(a, ra), turn + 90f, 180f, true)
        arcTo(Rect(b, rb), turn - 90f, 180f, false)
        close()
    }
}

private fun DrawScope.limb(a: Offset, b: Offset, ra: Float, rb: Float, fill: Brush) = drawPath(limbPath(a, b, ra, rb), fill)

/**
 * A solid figure with the shape of [physique] and grey shorts, lit from the top left, standing on a soft shadow. The muscles the
 * [exercise] works are light red. Weights and the bar take the [kit] color.
 */
fun DrawScope.drawMannequin(frame: PoseFrame, exercise: Exercise, physique: Physique, kit: Color, dark: Boolean, origin: Offset, side: Float) {
    val motion = exercise.motion
    val u = side / 100f
    fun red(muscle: Muscle): Color? = when (muscle) {
        exercise.muscle -> MuscleRed
        in exercise.also -> HelperRed
        else -> null
    }
    fun at(joint: Joint): Offset = frame.joints.getValue(joint).let { origin + Offset(it.x * side, it.y * side) }
    val lying = motion == Motion.PushUp || motion == Motion.Plank
    val tones = if (dark) listOf(Color.White, Color(0xFF8D94AB)) else listOf(Color(0xFF59607A), Color(0xFF232838))
    val body = Brush.linearGradient(tones, origin + Offset(side * 0.3f, 0f), origin + Offset(side * 0.75f, side))
    val far = SolidColor(if (dark) Color(0xFF5B6178) else Color(0xFF9AA0B4))
    val shorts = SolidColor(if (dark) Color(0xFF454C68) else Color(0xFF7F879F))

    val floor = if (motion == Motion.Plank) 0.785f else if (lying) 0.835f else if (motion == Motion.Bridge || motion == Motion.FloorPress || motion == Motion.Crunch) 0.915f else 0.955f
    drawOval(
        (if (dark) Color.Black else Color(0xFF6B7288)).copy(alpha = 0.35f),
        origin + Offset(side * 0.12f, side * (floor - 0.022f)), Size(side * 0.76f, side * 0.044f),
    )
    if (motion == Motion.PullUp) drawRoundRect(kit, origin + Offset(side * 0.28f, side * 0.085f), Size(side * 0.48f, side * 0.026f), CornerRadius(2f * u))

    val head = at(Joint.Head)
    val shoulder = at(Joint.ShoulderL)
    val elbow = at(Joint.ElbowL)
    val wrist = at(Joint.WristL)
    val hip = at(Joint.HipL)
    val knee = at(Joint.KneeL)
    val ankle = at(Joint.AnkleL)
    val toe = if (lying) Offset(0f, 4f * u) else Offset(5f * u, 1.4f * u)

    // How this body compares with the usual one, part by part.
    val usual = Physique()
    val arm = physique.arm / usual.arm * u
    val thigh = physique.thigh / usual.thigh * u
    val calf = physique.calf / usual.calf * u
    val deep = physique.chestDepth / usual.chestDepth
    val seat = physique.seatDepth / usual.seatDepth
    val belly = (physique.waistDepth / usual.waistDepth - 1f) * 10.6f

    limb(at(Joint.ShoulderR), at(Joint.ElbowR), 3f * arm, 2.4f * arm, far)
    limb(at(Joint.ElbowR), at(Joint.WristR), 2.4f * arm, 1.8f * u, far)
    limb(at(Joint.HipR), at(Joint.KneeR), 4.6f * thigh, 3.2f * thigh, far)
    limb(at(Joint.KneeR), at(Joint.AnkleR), 3.2f * calf, 1.9f * u, far)
    limb(at(Joint.AnkleR), at(Joint.AnkleR) + toe * 0.9f, 1.9f * u, 1.4f * u, far)

    limb(hip, knee, 5.2f * thigh, 3.5f * thigh, body)
    limb(knee, ankle, 3.4f * calf, 2f * u, body)
    limb(ankle, ankle + toe, 2f * u, 1.5f * u, body)
    val spine = shoulder - hip
    val torsoTurn = atan2(spine.y, spine.x) * 180f / PI.toFloat()
    // Points out of the chest. Figures face right, except the ones lying face down.
    val front = Offset(-spine.y, spine.x) / spine.getDistance() * (if (lying) -u else u)
    // The outline of the trunk: chest and belly up the front, shoulder blades and lower back down the other side.
    fun rim(t: Float, out: Float) = lerp(hip, shoulder, t) + front * out
    val trunk = smoothPath(
        listOf(
            rim(-0.14f, 4.2f), rim(0.10f, 5.0f + belly * 0.5f), rim(0.38f, 4.8f + belly * 0.75f), rim(0.60f, 5.3f * deep + belly * 0.35f), rim(0.80f, 7.1f * deep), rim(0.94f, 6.0f * deep), rim(1.12f, 2.6f),
            rim(1.14f, -2.6f), rim(0.98f, -5.6f * deep), rim(0.80f, -6.9f * deep), rim(0.60f, -5.4f * deep), rim(0.36f, -4.0f - belly * 0.25f), rim(0.10f, -6.3f * seat), rim(-0.10f, -5.6f * seat),
        ),
    )
    drawPath(trunk, body)
    val leg = limbPath(hip, lerp(hip, knee, 0.42f), 5.6f * thigh, 5f * thigh)
    drawPath(leg, shorts)
    clipPath(trunk) {
        drawPath(Path().apply { listOf(rim(0.27f, 20f), rim(0.27f, -20f), rim(-0.5f, -20f), rim(-0.5f, 20f)).forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }; close() }, shorts)
    }
    // Soft creases under the chest and along the shoulder blade.
    val crease = Color.Black.copy(alpha = if (dark) 0.16f else 0.30f)
    fun curve(from: Offset, bend: Offset, to: Offset) = drawPath(Path().apply { moveTo(from.x, from.y); quadraticTo(bend.x, bend.y, to.x, to.y) }, crease, style = Stroke(0.7f * u, cap = StrokeCap.Round))
    curve(rim(0.70f, 6.0f * deep), rim(0.64f, 3.6f * deep), rim(0.72f, 1.0f))
    curve(rim(0.90f, -4.2f * deep), rim(0.76f, -2.2f * deep), rim(0.60f, -4.2f * deep))

    // Muscles are painted as ovals cut off at the body's outline, so they never spill over it.
    fun patch(outline: Path, center: Offset, length: Float, width: Float, turn: Float, color: Color) = clipPath(outline) {
        rotate(turn, center) { drawOval(color, center - Offset(length, width) * u, Size(length * 2 * u, width * 2 * u)) }
    }
    red(Muscle.Back)?.let { patch(trunk, lerp(hip, shoulder, 0.74f) - front * (4.8f * deep), 10f, 4.4f, torsoTurn, it) }
    red(Muscle.Core)?.let { patch(trunk, lerp(hip, shoulder, 0.40f) + front * (3.4f + belly * 0.75f), 6.4f, 3.4f, torsoTurn, it) }
    fun chest(color: Color) = patch(trunk, lerp(hip, shoulder, 0.86f) + front * (4.6f * deep), 6.2f, 4.2f, torsoTurn, color)
    red(Muscle.Chest)?.let { chest(it) }
    red(Muscle.Legs)?.let {
        val down = knee - hip
        patch(limbPath(hip, knee, 5.6f * thigh, 3.5f * thigh), lerp(hip, knee, 0.56f), 8f, 3.9f, atan2(down.y, down.x) * 180f / PI.toFloat(), it)
    }
    red(Muscle.Glutes)?.let {
        patch(Path.combine(PathOperation.Union, trunk, leg), hip - front * (3.2f * seat), 5.4f, 3.9f, torsoTurn, it)
    }

    limb(shoulder, head, 2.6f * u, 2.4f * u, body)
    rotate(atan2(head.y - shoulder.y, head.x - shoulder.x) * 180f / PI.toFloat() + 90f, head) {
        drawOval(body, head - Offset(5.2f * u, 6f * u), Size(10.4f * u, 12f * u))
    }

    // A thin dark rim lifts the near arm off the chest.
    val edge = SolidColor(Color.Black.copy(alpha = 0.16f))
    limb(shoulder, elbow, 4f * arm, 3.2f * arm, edge)
    limb(shoulder, elbow, 3.4f * arm, 2.6f * arm, body)
    // A folded arm covers the chest from this side, so the chest shows faintly through it.
    red(Muscle.Chest)?.let { chest(it.copy(alpha = 0.5f)) }
    val upperArm = limbPath(shoulder, elbow, 3.4f * arm, 2.6f * arm)
    val armTurn = (elbow - shoulder).let { atan2(it.y, it.x) * 180f / PI.toFloat() }
    // From the side, biceps and triceps share the upper arm. The main muscle wins.
    val arms = listOfNotNull(red(Muscle.Biceps), red(Muscle.Triceps))
    (arms.firstOrNull { it == MuscleRed } ?: arms.firstOrNull())?.let { patch(upperArm, lerp(shoulder, elbow, 0.58f), 5.4f, 2.7f, armTurn, it) }
    red(Muscle.Shoulders)?.let { patch(upperArm, lerp(shoulder, elbow, 0.08f), 4.6f, 3.6f, armTurn, it) }
    limb(elbow, wrist, 2.6f * arm, 1.8f * u, body)

    val plate = when (exercise.equipment) {
        Equipment.Dumbbells -> 4.6f
        Equipment.Barbell -> 7f
        else -> 0f
    }
    if (plate > 0f) {
        drawCircle(kit, plate * u, wrist)
        drawCircle(if (dark || exercise.equipment == Equipment.Barbell) Color(0xFF20253A) else Color.White, plate * 0.32f * u, wrist)
    }
}

/** Where a tracked picture lands when it fills the area, cropped and not squeezed. */
private class Placement(area: Size, private val aspect: Float, private val mirrored: Boolean) {
    val scale = maxOf(area.height, area.width / aspect)
    val origin = Offset((area.width - scale * aspect) / 2, (area.height - scale) / 2)
    fun place(p: JointPoint) = origin + Offset((if (mirrored) aspect - p.x else p.x) * scale, p.y * scale)
}

/**
 * Draws the tracked near side over the camera picture or the demo figure. Joints the coach is
 * unhappy with turn to [warn]. With an [angleAt] triple, the middle joint also shows its angle.
 */
fun DrawScope.drawSkeleton(
    frame: PoseFrame,
    line: Color,
    good: Color,
    warn: Color,
    flagged: Set<Joint>,
    mirrored: Boolean,
    angleAt: Triple<Joint, Joint, Joint>? = null,
    text: TextMeasurer? = null,
    textStyle: TextStyle = TextStyle.Default,
    area: Rect = Rect(Offset.Zero, size),
) {
    val on = Placement(area.size, frame.aspect, mirrored)
    fun place(p: JointPoint) = area.topLeft + on.place(p)
    fun seen(joint: Joint) = frame[joint]?.takeIf { it.confidence >= 0.5f }
    Bones.forEach { (a, b) ->
        val pa = seen(a) ?: return@forEach
        val pb = seen(b) ?: return@forEach
        drawLine(if (a in flagged || b in flagged) warn else line, place(pa), place(pb), 2.6.dp.toPx(), StrokeCap.Round)
    }
    if (angleAt != null) {
        val (a, b, c) = angleAt
        val pa = seen(a)
        val pb = seen(b)
        val pc = seen(c)
        if (pa != null && pb != null && pc != null) {
            val mid = place(pb)
            fun turn(p: JointPoint) = (place(p) - mid).let { atan2(it.y, it.x) * 180f / PI.toFloat() }
            val from = turn(pa)
            var sweep = (turn(pc) - from) % 360f
            if (sweep > 180f) sweep -= 360f
            if (sweep < -180f) sweep += 360f
            val r = 30.dp.toPx()
            drawArc(if (b in flagged) warn else good, from, sweep, false, mid - Offset(r, r), Size(r * 2, r * 2), style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
            text?.measure("${angle(pa, pb, pc).roundToInt()}\u00B0", textStyle)?.let {
                drawText(it, topLeft = mid + Offset(38.dp.toPx(), -it.size.height / 2f))
            }
        }
    }
    frame.joints.forEach { (joint, p) ->
        if (p.confidence < 0.5f || joint == Joint.Head) return@forEach
        drawCircle(Color.Black.copy(alpha = 0.5f), 7.dp.toPx(), place(p))
        drawCircle(if (joint in flagged) warn else Color.White, 4.6.dp.toPx(), place(p))
    }
}
