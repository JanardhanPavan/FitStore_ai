package com.fitstore.app.core.domain

import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sqrt

/** Where a person was seen, in the same units as [JointPoint]. [score] is how sure the finder is, 0 to 1. */
data class PersonBox(val score: Float, val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun holds(p: JointPoint): Boolean = p.x in (left - MARGIN)..(right + MARGIN) && p.y in (top - MARGIN)..(bottom + MARGIN)

    private companion object {
        const val MARGIN = 0.05f
    }
}

/**
 * Lets joints through only when they belong to a real person.
 *
 * The joint finder always tries to fit a body to what it sees, so a hand or a chair can come back
 * with a full set of joints. A second, separate look for people settles it: the joints must include
 * a shoulder, hip and knee, sit on a person, and span most of that person. A hand is often seen as
 * "a person" too, which is why the span matters.
 */
class BodyGate {
    private var candidateSince = -1L
    private var lastGood = -1L
    private var locked = false

    /**
     * [people] is the latest look for people, or null when that check is not available on this phone.
     * Returns the pose when a body is really in view, and null otherwise.
     */
    fun check(pose: PoseFrame?, people: List<PersonBox>?, timeMs: Long): PoseFrame? {
        val good = pose != null && if (locked) stillThere(pose, people) else looksLikeBody(pose, people)
        if (good) {
            lastGood = timeMs
            if (candidateSince < 0) candidateSince = timeMs
            if (timeMs - candidateSince >= CONFIRM_MS) locked = true
        } else {
            if (!locked) candidateSince = -1
            if (locked && timeMs - lastGood > LOSE_MS) {
                locked = false
                candidateSince = -1
            }
        }
        return pose.takeIf { locked }
    }

    private fun looksLikeBody(pose: PoseFrame, people: List<PersonBox>?): Boolean {
        if (people == null) return pose.sure(ALONE)
        if (!pose.sure(SEEN)) return false
        val joints = pose.seen()
        val person = people.filter { it.score >= FOUND && share(it, joints) >= 0.8f }.maxByOrNull { it.score } ?: return false
        val span = hypot(joints.maxOf { it.x } - joints.minOf { it.x }, joints.maxOf { it.y } - joints.minOf { it.y })
        return span > 0.3f && span > 0.5f * hypot(person.right - person.left, person.bottom - person.top)
    }

    /** Easier to pass than the first look, because fast reps blur and the last look can be a moment old. */
    private fun stillThere(pose: PoseFrame, people: List<PersonBox>?): Boolean {
        if (people == null) return pose.sure(SEEN)
        val joints = pose.seen()
        return pose.sure(SEEN) && people.any { it.score >= KEPT && share(it, joints) >= 0.5f }
    }

    private fun PoseFrame.seen() = joints.values.filter { it.confidence >= SEEN }
    private fun share(box: PersonBox, joints: List<JointPoint>) = joints.count(box::holds) / joints.size.toFloat()

    /** A shoulder, hip and knee on one side are all at least this certain. */
    private fun PoseFrame.sure(least: Float): Boolean =
        listOf(listOf(Joint.ShoulderL, Joint.HipL, Joint.KneeL), listOf(Joint.ShoulderR, Joint.HipR, Joint.KneeR))
            .any { side -> side.all { (this[it]?.confidence ?: 0f) >= least } }

    companion object {
        const val FOUND = 0.45f
        const val KEPT = 0.25f
        private const val SEEN = 0.5f
        private const val ALONE = 0.9f
        private const val CONFIRM_MS = 300L
        private const val LOSE_MS = 700L
    }
}

/**
 * Turns the raw numbers of the EfficientDet-Lite0 person finder into boxes. The network answers for
 * a fixed set of overlapping squares and rectangles, laid over a 320 by 320 picture.
 */
object PersonDecoder {
    const val INPUT = 320
    const val LABELS = 90

    /** Centre y, centre x, height and width of each fixed shape, one after the other. */
    private val shapes: FloatArray = buildList {
        for (level in 3..7) {
            val stride = 1 shl level
            val cells = (INPUT + stride - 1) / stride
            for (y in 0 until cells) for (x in 0 until cells) for (step in 0..2) for (ratio in floatArrayOf(1f, 2f, 0.5f)) {
                val side = stride * 3f * 2f.pow(step / 3f)
                add((y + 0.5f) * stride)
                add((x + 0.5f) * stride)
                add(side / sqrt(ratio))
                add(side * sqrt(ratio))
            }
        }
    }.toFloatArray()

    val count: Int = shapes.size / 4

    /** [score] reads the person score of a shape and [box] its four corrections. [aspect] is the picture's width over height. */
    fun decode(score: (Int) -> Float, box: (Int, Int) -> Float, aspect: Float, least: Float = BodyGate.KEPT): List<PersonBox> = buildList {
        for (i in 0 until count) {
            val s = score(i)
            if (s < least) continue
            val h = shapes[i * 4 + 2]
            val w = shapes[i * 4 + 3]
            val cy = box(i, 0) * h + shapes[i * 4]
            val cx = box(i, 1) * w + shapes[i * 4 + 1]
            val halfH = exp(box(i, 2)) * h / 2
            val halfW = exp(box(i, 3)) * w / 2
            fun unit(v: Float) = (v / INPUT).coerceIn(0f, 1f)
            add(PersonBox(s, unit(cx - halfW) * aspect, unit(cy - halfH), unit(cx + halfW) * aspect, unit(cy + halfH)))
        }
    }
}
