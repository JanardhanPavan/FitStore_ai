package com.fitstore.app.core.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val DOTS = 5
private const val ROUND_MS = 1_500

private fun smooth(from: Float, to: Float, t: Float): Float = ((t - from) / (to - from)).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

/** How far out the dots are at [t] of one round: 1 on the circle, 0 when all five are one in the middle, where they rest until the next round. */
internal fun spread(t: Float): Float = smooth(0f, 0.24f, t) - smooth(0.55f, 0.78f, t)

/** Turns made at [t]: one full turn while the dots are out, so a round ends where the next one starts. */
internal fun turns(t: Float): Float = smooth(0.22f, 0.57f, t)

/**
 * One dot that bursts into five, which spin round once, fast, and rush back together.
 * They wear the colors of the five tabs, or all take [color] when it is set.
 */
@Composable
fun LoadingDots(modifier: Modifier = Modifier, size: Dp = 56.dp, color: Color = Color.Unspecified) {
    val c = Fit.colors
    val colors = if (color == Color.Unspecified) listOf(c.sun, c.ember, c.tide, c.leaf, c.iris) else List(DOTS) { color }
    val middle = if (color == Color.Unspecified) Fit.accent else color
    val phase = rememberInfiniteTransition(label = "loading").animateFloat(0f, 1f, infiniteRepeatable(tween(ROUND_MS, easing = LinearEasing)), label = "round")
    Canvas(modifier.size(size)) {
        // Read here, not in composition, so each frame only redraws.
        val t = phase.value
        val out = spread(t)
        val side = this.size.minDimension
        val dot = side * 0.128f
        val reach = (side / 2 - dot) * out
        for (i in 0 until DOTS) {
            val angle = (turns(t) + i / DOTS.toFloat()) * 2 * PI.toFloat() - PI.toFloat() / 2
            // In a single color one dot is fainter, or the turn could not be seen.
            val alpha = if (color != Color.Unspecified && i == 0) 0.5f else 1f
            drawCircle(lerp(middle, colors[i], out), dot, center + Offset(cos(angle), sin(angle)) * reach, alpha)
        }
    }
}

/** Fills the space of something that is still on its way. */
@Composable
fun Loading(label: String, modifier: Modifier = Modifier, size: Dp = 64.dp) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 56.dp).clearAndSetSemantics {
            contentDescription = label
            progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            liveRegion = LiveRegionMode.Polite
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.l),
    ) {
        LoadingDots(size = size)
        Text(label, style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
    }
}
