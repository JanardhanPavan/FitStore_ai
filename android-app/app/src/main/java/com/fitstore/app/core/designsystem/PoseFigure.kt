package com.fitstore.app.core.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.fitstore.app.core.model.Motion
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.roundToInt

/** The moving figure that shows how an exercise goes. */
@Composable
fun PoseFigure(motion: Motion, name: String, modifier: Modifier = Modifier, moving: Boolean = true) {
    val kit = Fit.accent
    val dark = Fit.colors.isDark
    val phase = if (moving) {
        rememberInfiniteTransition(label = "pose").animateFloat(0f, 1f, infiniteRepeatable(tween(3000, easing = LinearEasing)), label = "phase")
    } else {
        null
    }
    Canvas(modifier.aspectRatio(1f).semantics { contentDescription = "Figure showing $name" }) {
        // Read here, not in composition, so each frame only redraws.
        val t = phase?.let { Motions.wave(it.value) } ?: 0.72f
        drawMannequin(Motions.frame(motion, t), motion, kit, dark, Offset.Zero, size.minDimension)
    }
}

/** A limb that narrows from [ra] to [rb], with round ends. */
private fun DrawScope.limb(a: Offset, b: Offset, ra: Float, rb: Float, fill: Brush) {
    val turn = atan2(b.y - a.y, b.x - a.x) * 180f / PI.toFloat()
    val path = Path().apply {
        arcTo(Rect(a, ra), turn + 90f, 180f, true)
        arcTo(Rect(b, rb), turn - 90f, 180f, false)
        close()
    }
    drawPath(path, fill)
}

/** A solid figure in shorts of the [kit] color, lit from the top left, standing on a soft shadow. */
fun DrawScope.drawMannequin(frame: PoseFrame, motion: Motion, kit: Color, dark: Boolean, origin: Offset, side: Float) {
    val u = side / 100f
    fun at(joint: Joint): Offset = frame.joints.getValue(joint).let { origin + Offset(it.x * side, it.y * side) }
    val lying = motion == Motion.PushUp || motion == Motion.Plank
    val tones = if (dark) listOf(Color.White, Color(0xFF8D94AB)) else listOf(Color(0xFF59607A), Color(0xFF232838))
    val body = Brush.linearGradient(tones, origin + Offset(side * 0.3f, 0f), origin + Offset(side * 0.75f, side))
    val far = SolidColor(if (dark) Color(0xFF5B6178) else Color(0xFF9AA0B4))
    val shorts = SolidColor(kit)

    val floor = if (lying) 0.835f else if (motion == Motion.Bridge) 0.915f else 0.955f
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

    limb(at(Joint.ShoulderR), at(Joint.ElbowR), 3f * u, 2.4f * u, far)
    limb(at(Joint.ElbowR), at(Joint.WristR), 2.4f * u, 1.8f * u, far)
    limb(at(Joint.HipR), at(Joint.KneeR), 4.6f * u, 3.2f * u, far)
    limb(at(Joint.KneeR), at(Joint.AnkleR), 3.2f * u, 1.9f * u, far)
    limb(at(Joint.AnkleR), at(Joint.AnkleR) + toe * 0.9f, 1.9f * u, 1.4f * u, far)

    limb(hip, knee, 5.2f * u, 3.5f * u, body)
    limb(knee, ankle, 3.4f * u, 2f * u, body)
    limb(ankle, ankle + toe, 2f * u, 1.5f * u, body)
    limb(hip, lerp(hip, knee, 0.42f), 5.7f * u, 5f * u, shorts)
    val waist = lerp(hip, shoulder, 0.35f)
    limb(hip, waist, 5.6f * u, 5f * u, shorts)
    limb(waist, shoulder, 5f * u, 6.2f * u, body)
    limb(shoulder, head, 2.6f * u, 2.4f * u, body)
    rotate(atan2(head.y - shoulder.y, head.x - shoulder.x) * 180f / PI.toFloat() + 90f, head) {
        drawOval(body, head - Offset(5.2f * u, 6f * u), Size(10.4f * u, 12f * u))
    }

    // A thin dark rim lifts the near arm off the chest.
    val rim = SolidColor(Color.Black.copy(alpha = 0.16f))
    limb(shoulder, elbow, 4f * u, 3.2f * u, rim)
    limb(shoulder, elbow, 3.4f * u, 2.6f * u, body)
    limb(elbow, wrist, 2.6f * u, 1.8f * u, body)

    val plate = when (motion) {
        Motion.Curl, Motion.Press, Motion.Row, Motion.Raise -> 4.6f
        Motion.Deadlift -> 7f
        else -> 0f
    }
    if (plate > 0f) {
        drawCircle(kit, plate * u, wrist)
        drawCircle(if (dark || motion == Motion.Deadlift) Color(0xFF20253A) else Color.White, plate * 0.32f * u, wrist)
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
