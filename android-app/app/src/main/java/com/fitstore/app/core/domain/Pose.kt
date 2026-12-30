package com.fitstore.app.core.domain

import com.fitstore.app.core.model.Motion
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.PI
import kotlin.math.sqrt

enum class Joint { Head, ShoulderL, ShoulderR, ElbowL, ElbowR, WristL, WristR, HipL, HipR, KneeL, KneeR, AnkleL, AnkleR }

/**
 * Position in units of the picture's height, so angles stay true in any picture shape: y runs from
 * 0 to 1 and x from 0 to the picture's aspect ratio. [confidence] is how sure the detector is.
 */
data class JointPoint(val x: Float, val y: Float, val confidence: Float = 1f)

data class PoseFrame(val joints: Map<Joint, JointPoint>, val aspect: Float = 1f) {
    operator fun get(joint: Joint): JointPoint? = joints[joint]
}

val Bones: List<Pair<Joint, Joint>> = listOf(
    Joint.ShoulderL to Joint.ShoulderR, Joint.HipL to Joint.HipR,
    Joint.ShoulderL to Joint.HipL, Joint.ShoulderR to Joint.HipR,
    Joint.ShoulderL to Joint.ElbowL, Joint.ElbowL to Joint.WristL,
    Joint.ShoulderR to Joint.ElbowR, Joint.ElbowR to Joint.WristR,
    Joint.HipL to Joint.KneeL, Joint.KneeL to Joint.AnkleL,
    Joint.HipR to Joint.KneeR, Joint.KneeR to Joint.AnkleR,
)

/** Angle at [b], in degrees, from 0 (folded) to 180 (straight). */
fun angle(a: JointPoint, b: JointPoint, c: JointPoint): Float {
    val v1x = a.x - b.x
    val v1y = a.y - b.y
    val v2x = c.x - b.x
    val v2y = c.y - b.y
    val len = sqrt((v1x * v1x + v1y * v1y) * (v2x * v2x + v2y * v2y))
    if (len < 1e-6f) return 180f
    return (acos(((v1x * v2x + v1y * v2y) / len).coerceIn(-1f, 1f)) * 180 / PI).toFloat()
}

/** How far the line from [low] to [high] leans away from upright, in degrees. */
fun lean(high: JointPoint, low: JointPoint): Float =
    abs(atan2(high.x - low.x, low.y - high.y) * 180 / PI).toFloat()

/**
 * Stick-figure key poses seen from the side. The library animates them as a guide, and the demo
 * mode of the form coach plays them as if a person were on camera.
 */
object Motions {
    private fun side(
        head: Pair<Float, Float>, shoulder: Pair<Float, Float>, elbow: Pair<Float, Float>, wrist: Pair<Float, Float>,
        hip: Pair<Float, Float>, knee: Pair<Float, Float>, ankle: Pair<Float, Float>,
        farKnee: Pair<Float, Float>? = null, farAnkle: Pair<Float, Float>? = null,
    ): PoseFrame {
        fun near(p: Pair<Float, Float>) = JointPoint(p.first, p.second)
        fun far(p: Pair<Float, Float>) = JointPoint(p.first + 0.025f, p.second - 0.008f)
        return PoseFrame(
            mapOf(
                Joint.Head to near(head),
                Joint.ShoulderL to near(shoulder), Joint.ShoulderR to far(shoulder),
                Joint.ElbowL to near(elbow), Joint.ElbowR to far(elbow),
                Joint.WristL to near(wrist), Joint.WristR to far(wrist),
                Joint.HipL to near(hip), Joint.HipR to far(hip),
                Joint.KneeL to near(knee), Joint.KneeR to (farKnee?.let(::near) ?: far(knee)),
                Joint.AnkleL to near(ankle), Joint.AnkleR to (farAnkle?.let(::near) ?: far(ankle)),
            ),
        )
    }

    private val standing = side(.50f to .14f, .50f to .27f, .50f to .41f, .51f to .54f, .50f to .53f, .50f to .72f, .49f to .91f)
    private val plank = side(.17f to .55f, .27f to .59f, .27f to .74f, .155f to .755f, .54f to .64f, .70f to .69f, .86f to .74f)

    private val keyPoses: Map<Motion, Pair<PoseFrame, PoseFrame>> = mapOf(
        Motion.Squat to (
            side(.50f to .14f, .50f to .27f, .58f to .35f, .67f to .30f, .50f to .53f, .50f to .72f, .49f to .91f) to
                side(.57f to .35f, .51f to .46f, .62f to .50f, .74f to .47f, .36f to .67f, .57f to .72f, .49f to .91f)
            ),
        Motion.PushUp to (
            side(.16f to .47f, .27f to .53f, .27f to .665f, .27f to .80f, .53f to .635f, .70f to .705f, .87f to .775f) to
                side(.13f to .66f, .25f to .70f, .37f to .69f, .27f to .80f, .52f to .73f, .70f to .755f, .87f to .78f)
            ),
        Motion.Lunge to (
            side(.50f to .14f, .50f to .27f, .52f to .41f, .51f to .53f, .50f to .53f, .57f to .71f, .63f to .90f, .44f to .72f, .33f to .87f) to
                side(.48f to .33f, .48f to .45f, .50f to .58f, .50f to .69f, .47f to .70f, .66f to .71f, .65f to .90f, .44f to .88f, .27f to .90f)
            ),
        Motion.Curl to (
            side(.50f to .14f, .50f to .27f, .49f to .42f, .53f to .56f, .50f to .53f, .50f to .72f, .49f to .91f) to
                side(.50f to .14f, .50f to .27f, .49f to .42f, .59f to .31f, .50f to .53f, .50f to .72f, .49f to .91f)
            ),
        Motion.Plank to (plank to side(.17f to .545f, .27f to .585f, .27f to .74f, .155f to .755f, .54f to .635f, .70f to .687f, .86f to .74f)),
        Motion.Press to (
            side(.50f to .14f, .50f to .27f, .55f to .39f, .57f to .25f, .50f to .53f, .50f to .72f, .49f to .91f) to
                side(.50f to .17f, .50f to .29f, .53f to .16f, .52f to .03f, .50f to .54f, .50f to .72f, .49f to .91f)
            ),
        Motion.FloorPress to (
            side(.12f to .82f, .24f to .825f, .32f to .875f, .32f to .72f, .48f to .835f, .64f to .66f, .68f to .88f) to
                side(.12f to .82f, .24f to .825f, .245f to .685f, .25f to .545f, .48f to .835f, .64f to .66f, .68f to .88f)
            ),
        Motion.Row to (
            side(.70f to .33f, .62f to .40f, .63f to .54f, .63f to .67f, .40f to .54f, .51f to .71f, .46f to .91f) to
                side(.70f to .33f, .62f to .40f, .50f to .38f, .56f to .50f, .40f to .54f, .51f to .71f, .46f to .91f)
            ),
        Motion.Deadlift to (
            side(.69f to .40f, .61f to .46f, .60f to .61f, .58f to .75f, .38f to .57f, .51f to .73f, .48f to .91f) to standing
            ),
        Motion.PullUp to (
            side(.50f to .28f, .50f to .38f, .51f to .24f, .52f to .10f, .50f to .62f, .47f to .77f, .42f to .90f) to
                side(.50f to .06f, .50f to .19f, .57f to .28f, .52f to .10f, .50f to .43f, .47f to .59f, .40f to .70f)
            ),
        Motion.Bridge to (
            side(.12f to .82f, .23f to .83f, .33f to .87f, .43f to .88f, .47f to .83f, .64f to .66f, .68f to .88f) to
                side(.12f to .82f, .23f to .83f, .33f to .87f, .43f to .88f, .46f to .67f, .65f to .64f, .68f to .88f)
            ),
        Motion.Extension to (
            side(.50f to .14f, .50f to .27f, .53f to .14f, .53f to .02f, .50f to .53f, .50f to .72f, .49f to .91f) to
                side(.50f to .14f, .50f to .27f, .53f to .14f, .40f to .24f, .50f to .53f, .50f to .72f, .49f to .91f)
            ),
        Motion.Crunch to (
            side(.12f to .82f, .23f to .83f, .32f to .80f, .42f to .79f, .47f to .83f, .62f to .68f, .70f to .88f) to
                side(.22f to .70f, .30f to .76f, .40f to .73f, .52f to .70f, .47f to .83f, .62f to .68f, .70f to .88f)
            ),
        Motion.Raise to (
            standing to side(.50f to .14f, .50f to .27f, .63f to .27f, .76f to .25f, .50f to .53f, .50f to .72f, .49f to .91f)
            ),
    )

    /** Frame at [t]: 0 is the start pose and 1 is the far end of the movement. */
    fun frame(motion: Motion, t: Float): PoseFrame {
        val (from, to) = keyPoses.getValue(motion)
        return PoseFrame(
            from.joints.mapValues { (joint, a) ->
                val b = to.joints.getValue(joint)
                JointPoint(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
            },
        )
    }

    /** Smooth there-and-back movement, for looping by time. */
    fun wave(phase: Float): Float = (1f - cos(phase * 2f * PI.toFloat())) / 2f
}
