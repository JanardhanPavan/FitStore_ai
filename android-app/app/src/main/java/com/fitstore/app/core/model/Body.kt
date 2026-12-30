package com.fitstore.app.core.model

import androidx.compose.runtime.Immutable
import java.time.LocalDate
import kotlin.math.pow

/**
 * The shape of a body, with every part measured as a share of the person's height. Widths are seen from the front and depths from the side.
 */
@Immutable
data class Physique(
    val shoulders: Float = 0.262f,
    val chest: Float = 0.182f,
    val waist: Float = 0.165f,
    val hips: Float = 0.196f,
    val arm: Float = 0.056f,
    val thigh: Float = 0.098f,
    val calf: Float = 0.066f,
    val chestDepth: Float = 0.142f,
    val waistDepth: Float = 0.124f,
    val seatDepth: Float = 0.142f,
) {
    /** The same frame carrying [ratio] times the weight. Weight shows first at the waist and last at the shoulders. */
    fun carrying(ratio: Float): Physique {
        fun Float.by(power: Float) = this * ratio.coerceIn(0.5f, 2.2f).pow(power)
        return Physique(
            shoulders.by(0.30f), chest.by(0.45f), waist.by(0.70f), hips.by(0.50f), arm.by(0.55f),
            thigh.by(0.55f), calf.by(0.40f), chestDepth.by(0.55f), waistDepth.by(0.85f), seatDepth.by(0.55f),
        )
    }

    /** The same person in everyday good shape. Their own frame shows through, inside a healthy range. */
    val fit: Physique
        get() = Physique(
            shoulders.coerceIn(0.258f, 0.275f), chest.coerceIn(0.178f, 0.192f), waist.coerceIn(0.150f, 0.166f), hips.coerceIn(0.182f, 0.198f), arm.coerceIn(0.053f, 0.060f),
            thigh.coerceIn(0.094f, 0.102f), calf.coerceIn(0.064f, 0.069f), chestDepth.coerceIn(0.138f, 0.150f), waistDepth.coerceIn(0.115f, 0.125f), seatDepth.coerceIn(0.138f, 0.148f),
        )

    /** The trained, muscular build of this person at the weight they aim for. The waist stays lean at any weight. */
    fun muscularAt(targetKg: Int, heightCm: Int): Physique {
        val m = muscular
        return m.carrying((bmi(targetKg, heightCm) / 24f).coerceIn(0.88f, 1.15f)).copy(waist = m.waist, waistDepth = m.waistDepth)
    }

    /** The same person with a trained, muscular build. */
    private val muscular: Physique
        get() = Physique(
            shoulders.coerceIn(0.292f, 0.308f), chest.coerceIn(0.208f, 0.220f), waist.coerceIn(0.150f, 0.160f), hips.coerceIn(0.184f, 0.196f), arm.coerceIn(0.069f, 0.076f),
            thigh.coerceIn(0.108f, 0.116f), calf.coerceIn(0.071f, 0.077f), chestDepth.coerceIn(0.162f, 0.172f), waistDepth.coerceIn(0.114f, 0.121f), seatDepth.coerceIn(0.148f, 0.156f),
        )

    /** Part way from this shape to [other]. [t] says how far for each group of muscles. */
    fun towards(other: Physique, t: (Muscle) -> Float): Physique {
        fun mix(a: Float, b: Float, m: Muscle) = a + (b - a) * t(m).coerceIn(0f, 1f)
        return Physique(
            mix(shoulders, other.shoulders, Muscle.Shoulders), mix(chest, other.chest, Muscle.Back), mix(waist, other.waist, Muscle.Core), mix(hips, other.hips, Muscle.Glutes),
            arm + (other.arm - arm) * maxOf(t(Muscle.Biceps), t(Muscle.Triceps)).coerceIn(0f, 1f), mix(thigh, other.thigh, Muscle.Legs), mix(calf, other.calf, Muscle.Legs),
            mix(chestDepth, other.chestDepth, Muscle.Chest), mix(waistDepth, other.waistDepth, Muscle.Core), mix(seatDepth, other.seatDepth, Muscle.Glutes),
        )
    }

    companion object {
        private const val USUAL_BMI = 22.5f

        private fun bmi(weightKg: Int, heightCm: Int): Float = (heightCm.coerceIn(100, 250) / 100f).let { weightKg / (it * it) }

        /** The shape height and weight point to. */
        fun fromStats(weightKg: Int, heightCm: Int): Physique = Physique().carrying(bmi(weightKg, heightCm) / USUAL_BMI)
    }
}

/** Sets finished on one day for each muscle. A helping muscle counts for half a set. */
@Immutable
data class TrainedDay(val date: LocalDate, val sets: Map<Muscle, Float>)

@Immutable
data class BodyRecord(val trained: List<TrainedDay> = emptyList())
