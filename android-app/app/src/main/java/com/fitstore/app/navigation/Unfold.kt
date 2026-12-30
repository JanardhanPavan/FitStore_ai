package com.fitstore.app.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.fitstore.app.core.designsystem.TapOrigin
import com.fitstore.app.core.designsystem.cornerOf
import com.fitstore.app.core.designsystem.ease
import com.fitstore.app.core.designsystem.mix

/** Which screens opened from where, and which one is on its way back. Keyed by back stack entry. */
class Unfolding {
    private val origins = mutableMapOf<String, TapOrigin?>()
    private val closing = mutableSetOf<String>()
    private val underneath = mutableSetOf<String>()

    fun opens(id: String, from: TapOrigin?) {
        // Asked again when the same change is drawn twice, and the tap is no longer fresh by then.
        if (id !in origins) origins[id] = from
        closing -= id
        underneath -= id
    }

    /** Another screen covers this one. */
    fun stays(id: String) {
        closing -= id
        underneath += id
    }

    /** Switching tabs is a plain fade, nothing lies on top of anything. */
    fun swaps(id: String) { underneath -= id }

    fun closes(id: String) { closing += id }

    fun moves(id: String): Boolean = id in origins
    fun isUnderneath(id: String): Boolean = id in underneath
    fun isClosing(id: String): Boolean = id in closing
    fun origin(id: String): TapOrigin? = origins[id]
}

val LocalUnfolding = staticCompositionLocalOf { Unfolding() }

/**
 * A screen grows out of the card or button that opened it and folds back into it. The one underneath
 * sinks back a little and darkens. Follows the back gesture, because it runs on the same transition.
 */
@Composable
fun AnimatedVisibilityScope.Unfold(id: String, content: @Composable () -> Unit) {
    val all = LocalUnfolding.current
    val open by transition.animateFloat({ spring(0.86f, 260f, 0.002f) }, label = "unfold") { state ->
        when (state) {
            EnterExitState.PreEnter -> if (all.moves(id) && !all.isUnderneath(id)) 0f else 1f
            EnterExitState.Visible -> 1f
            EnterExitState.PostExit -> if (all.isClosing(id)) 0f else 1f
        }
    }
    // Long enough to stay until the screen on top covers everything.
    val covered by transition.animateFloat({ tween(480) }, label = "covered") { state ->
        if (state != EnterExitState.Visible && all.isUnderneath(id) && !all.isClosing(id)) 1f else 0f
    }
    val frame = remember { FrameShape() }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = open
                if (p < 0.999f) {
                    val o = all.origin(id)?.bounds
                    val full = Rect(Offset.Zero, size)
                    val from = o ?: full.deflate(size.width * 0.08f)
                    val b = mix(from, full, p)
                    val scale = b.width / size.width
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = scale
                    scaleY = scale
                    translationX = b.left
                    translationY = b.top
                    alpha = ease(p, 0f, 0.22f)
                    frame.height = b.height / scale
                    frame.radius = mix(cornerOf(from, 26.dp.toPx()), 40.dp.toPx() * ease(1f - p, 0f, 0.3f), p) / scale
                    shape = frame.copy()
                    clip = true
                } else if (covered > 0f) {
                    scaleX = 1f - 0.04f * covered
                    scaleY = scaleX
                }
            }
            .drawWithContent {
                drawContent()
                val p = open
                if (p < 0.999f) {
                    val edge = Color.White.copy(alpha = 0.45f * (1f - p))
                    drawRoundRect(
                        Brush.linearGradient(listOf(edge, edge.copy(alpha = edge.alpha * 0.2f), edge)), Offset.Zero, Size(size.width, frame.height),
                        CornerRadius(frame.radius), style = Stroke(2.dp.toPx()),
                    )
                }
                if (covered > 0f) drawRect(Color.Black, alpha = 0.45f * covered)
            },
    ) { content() }
}

private class FrameShape(var height: Float = 0f, var radius: Float = 0f) : Shape {
    fun copy() = FrameShape(height, radius)
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(RoundRect(0f, 0f, size.width, height.coerceAtLeast(1f), CornerRadius(radius)))
}
