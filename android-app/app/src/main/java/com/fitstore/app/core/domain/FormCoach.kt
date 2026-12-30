package com.fitstore.app.core.domain

import com.fitstore.app.core.model.Motion

enum class CoachPhase { FindingYou, Ready, Working }

data class CoachReading(
    val phase: CoachPhase = CoachPhase.FindingYou,
    val reps: Int = 0,
    val holdSeconds: Int = 0,
    /** 0 at the start position, 1 at full depth. */
    val depth: Float = 0f,
    val cue: String = "Step into view so I can see your whole body",
    val good: Boolean = false,
    val lastScore: Int? = null,
    val scores: List<Int> = emptyList(),
    /** Joints to draw in the warning color. */
    val flagged: Set<Joint> = emptySet(),
) {
    val averageScore: Int get() = if (scores.isEmpty()) 0 else scores.average().toInt()
}

/**
 * Counts reps and checks form from joint positions alone. No pictures reach this class.
 * A rep is: bend past the turning point, then straighten again.
 */
class FormCoach(private val motion: Motion) {

    private class Spec(
        val bend: Triple<Joint, Joint, Joint>,
        val straight: Float,
        val bent: Float,
        val start: String,
        val goDeeper: String,
        val comeBack: String,
    )

    private val spec: Spec? = when (motion) {
        Motion.Squat -> Spec(Triple(Joint.HipL, Joint.KneeL, Joint.AnkleL), 160f, 105f, "Sit back and down", "Go a little lower", "Drive up through your heels")
        Motion.Lunge -> Spec(Triple(Joint.HipL, Joint.KneeL, Joint.AnkleL), 158f, 110f, "Drop your back knee", "Lower your back knee more", "Push up through your front foot")
        Motion.PushUp -> Spec(Triple(Joint.ShoulderL, Joint.ElbowL, Joint.WristL), 155f, 100f, "Lower your chest", "Bring your chest closer to the floor", "Press the floor away")
        Motion.Curl -> Spec(Triple(Joint.ShoulderL, Joint.ElbowL, Joint.WristL), 150f, 65f, "Curl up", "Squeeze to the top", "Lower it slowly")
        Motion.Row -> Spec(Triple(Joint.ShoulderL, Joint.ElbowL, Joint.WristL), 150f, 95f, "Pull to your hip", "Pull your elbow further back", "Lower with control")
        Motion.PullUp -> Spec(Triple(Joint.ShoulderL, Joint.ElbowL, Joint.WristL), 150f, 75f, "Pull up", "Get your chin over the bar", "Lower all the way down")
        Motion.Extension -> Spec(Triple(Joint.ShoulderL, Joint.ElbowL, Joint.WristL), 150f, 75f, "Lower behind your head", "Bend your elbow a little more", "Press up until your arm is straight")
        else -> null
    }

    /** The three joints whose middle angle decides a rep. Null for holds. */
    val watched: Triple<Joint, Joint, Joint>? get() = spec?.bend

    private var reading = CoachReading()
    private var bentEnough = false
    private var deepest = 180f
    private var worstFault = 0f
    private var repStart = 0L
    private var smoothed = Float.NaN
    private var holdMs = 0L
    private var lastTime = -1L

    fun onFrame(raw: PoseFrame, timeMs: Long): CoachReading {
        val pose = nearSide(raw)
        val delta = if (lastTime < 0) 0L else (timeMs - lastTime).coerceIn(0, 500)
        lastTime = timeMs
        reading = when {
            pose == null -> reading.copy(phase = CoachPhase.FindingYou, cue = if (raw.joints.isEmpty()) "Step into view so I can see your whole body" else "Step back until your whole body fits", good = false, flagged = emptySet())
            spec == null -> hold(pose, delta)
            else -> rep(pose, spec, timeMs)
        }
        return reading
    }

    private fun hold(p: PoseFrame, delta: Long): CoachReading {
        val body = angle(p.at(Joint.ShoulderL), p.at(Joint.HipL), p.at(Joint.AnkleL))
        val flat = lean(p.at(Joint.ShoulderL), p.at(Joint.AnkleL)) > 55f
        if (!flat) return reading.copy(phase = CoachPhase.Ready, cue = "Get into a plank, side on to the phone", good = false, flagged = emptySet())
        val aligned = body > 160f
        if (aligned) holdMs += delta
        val seconds = (holdMs / 1000).toInt()
        val score = (100 - (180 - body - 8).coerceAtLeast(0f) * 2).toInt().coerceIn(0, 100)
        val scores = if (seconds > reading.holdSeconds) reading.scores + score else reading.scores
        return reading.copy(
            phase = CoachPhase.Working,
            holdSeconds = seconds,
            depth = 1f,
            good = aligned,
            cue = if (aligned) "Strong line, keep breathing" else "Bring your hips in line with your shoulders",
            lastScore = score,
            scores = scores,
            flagged = if (aligned) emptySet() else setOf(Joint.HipL, Joint.HipR),
        )
    }

    private fun rep(p: PoseFrame, spec: Spec, timeMs: Long): CoachReading {
        val now = angle(p.at(spec.bend.first), p.at(spec.bend.second), p.at(spec.bend.third))
        smoothed = if (smoothed.isNaN()) now else smoothed * 0.45f + now * 0.55f
        val bend = smoothed
        val depth = ((spec.straight - bend) / (spec.straight - spec.bent)).coerceIn(0f, 1f)
        val fault = fault(p, depth)

        if (depth > 0.15f && repStart == 0L) {
            repStart = timeMs
            deepest = 180f
            worstFault = 0f
        }
        if (repStart != 0L) {
            deepest = minOf(deepest, bend)
            worstFault = maxOf(worstFault, fault?.amount ?: 0f)
        }
        val goingDown = !bentEnough
        if (bend <= spec.bent) bentEnough = true

        if (bend >= spec.straight - 4f && repStart != 0L) {
            val counted = bentEnough
            val tooFast = timeMs - repStart < 900
            val score = (100 - worstFault * 40 - (if (tooFast) 15 else 0)).toInt().coerceIn(30, 100)
            bentEnough = false
            repStart = 0L
            return if (counted) {
                reading.copy(
                    phase = CoachPhase.Working, reps = reading.reps + 1, depth = 0f, lastScore = score, scores = reading.scores + score,
                    good = score >= 80, flagged = emptySet(),
                    cue = when { tooFast -> "Slow down a little"; score >= 90 -> "Great rep"; score >= 80 -> "Good rep"; else -> "Rep counted, watch your form" },
                )
            } else {
                reading.copy(phase = CoachPhase.Working, depth = 0f, cue = spec.goDeeper, good = false, flagged = emptySet())
            }
        }
        if (fault != null) return reading.copy(phase = CoachPhase.Working, depth = depth, cue = fault.cue, good = false, flagged = fault.joints)
        if (repStart == 0L) {
            // Keep the verdict on the last rep readable until the next one begins.
            return if (reading.reps > 0) reading.copy(depth = depth) else reading.copy(phase = CoachPhase.Ready, depth = depth, cue = spec.start, good = true, flagged = emptySet())
        }
        return reading.copy(phase = CoachPhase.Working, depth = depth, good = true, flagged = emptySet(), cue = if (goingDown) spec.start else spec.comeBack)
    }

    private class Fault(val cue: String, val amount: Float, val joints: Set<Joint>)

    private fun fault(p: PoseFrame, depth: Float): Fault? {
        fun over(value: Float, limit: Float, span: Float) = ((value - limit) / span).coerceIn(0f, 1f)
        return when (motion) {
            Motion.Squat -> over(lean(p.at(Joint.ShoulderL), p.at(Joint.HipL)), 48f, 25f).takeIf { it > 0 }
                ?.let { Fault("Lift your chest", 0.3f + it, setOf(Joint.ShoulderL, Joint.ShoulderR)) }
            Motion.Lunge -> over(lean(p.at(Joint.ShoulderL), p.at(Joint.HipL)), 25f, 25f).takeIf { it > 0 }
                ?.let { Fault("Keep your chest tall", 0.3f + it, setOf(Joint.ShoulderL, Joint.ShoulderR)) }
            Motion.PushUp -> over(180f - angle(p.at(Joint.ShoulderL), p.at(Joint.HipL), p.at(Joint.AnkleL)), 22f, 25f).takeIf { it > 0 }
                ?.let { Fault("Keep your hips in line", 0.3f + it, setOf(Joint.HipL, Joint.HipR)) }
            Motion.Curl -> if (depth < 0.2f) null else over(lean(p.at(Joint.ShoulderL), p.at(Joint.ElbowL)), 28f, 25f).takeIf { it > 0 }
                ?.let { Fault("Pin your elbow to your side", 0.3f + it, setOf(Joint.ElbowL, Joint.ElbowR)) }
            else -> null
        }
    }

    private fun PoseFrame.at(j: Joint): JointPoint = joints.getValue(j)

    /**
     * The checks read the "L" joints. This copies in whichever side the camera sees better, and
     * returns null when the joints this exercise needs are not visible.
     */
    private fun nearSide(p: PoseFrame): PoseFrame? {
        val pairs = listOf(
            Joint.ShoulderL to Joint.ShoulderR, Joint.ElbowL to Joint.ElbowR, Joint.WristL to Joint.WristR,
            Joint.HipL to Joint.HipR, Joint.KneeL to Joint.KneeR, Joint.AnkleL to Joint.AnkleR,
        )
        val needed = when (motion) {
            Motion.Curl, Motion.Row, Motion.PullUp, Motion.Extension -> pairs.take(4)
            else -> pairs
        }
        fun trust(pick: (Pair<Joint, Joint>) -> Joint) = needed.minOf { p[pick(it)]?.confidence ?: 0f }
        val left = trust { it.first }
        val right = trust { it.second }
        if (maxOf(left, right) < 0.5f) return null
        // In a lunge the front leg is the one that matters: it is the knee bent closest to a right angle under the hip.
        val useRight = if (motion == Motion.Lunge && minOf(left, right) >= 0.5f) frontIsRight(p) else right > left
        return if (!useRight) p else PoseFrame(p.joints + pairs.mapNotNull { (l, r) -> p[r]?.let { l to it } })
    }

    private fun frontIsRight(p: PoseFrame): Boolean {
        val kneeL = p.at(Joint.KneeL)
        val kneeR = p.at(Joint.KneeR)
        return kneeR.y < kneeL.y - 0.05f
    }
}
