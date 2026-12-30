package com.fitstore.app.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize

class SplitPart(val label: String, val icon: ImageVector, val color: Color, val onClick: () -> Unit)

private val Gap = 14.dp
private val High = 56.dp

/** One button that splits into two drops, and melts back into one. */
@Composable
fun SplitButton(split: Boolean, whole: SplitPart, left: SplitPart, right: SplitPart, modifier: Modifier = Modifier) {
    val open by animateFloatAsState(if (split) 1f else 0f, spring(if (split) 0.7f else 0.85f, 120f), label = "split")
    var size by remember { mutableStateOf(Size.Zero) }
    Box(modifier.fillMaxWidth().height(High).onSizeChanged { size = it.toSize() }) {
        LiquidGlass(
            drops = {
                val gap = Gap.toPx()
                val w = size.width
                val h = size.height
                val half = (w - gap) / 2
                // The second drop waits inside the first one until they part.
                val hidden = Rect(w * 0.55f, h * 0.15f, w * 0.90f, h * 0.85f)
                val second = mix(hidden, Rect(w - half, 0f, w, h), open)
                listOf(
                    Drop(mix(Rect(0f, 0f, w, h), Rect(0f, 0f, half, h), open), h / 2, mix(whole.color, left.color, open).copy(alpha = 0.92f)),
                    Drop(second, second.height / 2, mix(whole.color, right.color, open * 1.3f).copy(alpha = 0.92f)),
                )
            },
            modifier = Modifier.matchParentSize(),
            outset = 14.dp,
            join = { 0.5.dp + 25.dp * (open * 3).coerceIn(0f, 1f) },
            shadow = 0.5f,
        )
        if (split) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                Half(left) { ease(open, 0.5f, 0.9f) }
                Half(right) { ease(open, 0.5f, 0.9f) }
            }
        } else {
            Row(Modifier.fillMaxSize()) { Half(whole) { 1f - ease(open, 0f, 0.35f) } }
        }
    }
}

@Composable
private fun RowScope.Half(part: SplitPart, seen: () -> Float) {
    val ink = Fit.colors.onAccent
    Row(
        Modifier.weight(1f).fillMaxHeight().springyClick(color = part.color, onClick = part.onClick).graphicsLayer { alpha = seen() },
        horizontalArrangement = Arrangement.spacedBy(Space.s, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(part.icon, null, Modifier.size(20.dp), tint = ink)
        Text(part.label, style = Fit.type.labelLarge, color = ink, maxLines = 1)
    }
}
