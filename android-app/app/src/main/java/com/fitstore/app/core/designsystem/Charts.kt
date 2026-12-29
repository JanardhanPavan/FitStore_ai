package com.fitstore.app.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class RingValue(val progress: Float, val color: Color)

@Composable
private fun rememberEntry(key: Any?): Float {
    val entry = remember(key) { Animatable(0f) }
    LaunchedEffect(entry) { entry.animateTo(1f, tween(750, easing = FastOutSlowInEasing)) }
    return entry.value
}

/** Concentric progress rings, outermost first. */
@Composable
fun Rings(
    rings: List<RingValue>,
    description: String,
    modifier: Modifier = Modifier,
    stroke: Dp = 13.dp,
    gap: Dp = 5.dp,
    center: @Composable BoxScope.() -> Unit = {},
) {
    val entry = rememberEntry(Unit)
    Box(modifier.clearAndSetSemantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            rings.forEachIndexed { i, ring ->
                val inset = stroke.toPx() / 2 + i * (stroke + gap).toPx()
                val side = size.minDimension - inset * 2
                val topLeft = Offset((size.width - side) / 2, (size.height - side) / 2)
                val line = Stroke(stroke.toPx(), cap = StrokeCap.Round)
                drawArc(ring.color.copy(alpha = 0.18f), 0f, 360f, false, topLeft, Size(side, side), style = line)
                val sweep = 360f * ring.progress.coerceIn(0f, 1f) * entry
                if (sweep > 0.5f) drawArc(ring.color, -90f, sweep, false, topLeft, Size(side, side), style = line)
            }
        }
        center()
    }
}

@Composable
fun ProgressLine(progress: Float, modifier: Modifier = Modifier, color: Color = Fit.accent, height: Dp = 8.dp) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(500), label = "progress")
    Box(modifier.fillMaxWidth().height(height).clip(PillShape).background(color.copy(alpha = 0.18f))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(p).clip(PillShape).background(color))
    }
}

@Immutable
data class Bar(val label: String, val value: Float, val caption: String = "", val highlight: Boolean = false)

/** Bars for a week. The dashed line is the daily goal. */
@Composable
fun BarChart(
    bars: List<Bar>,
    description: String,
    modifier: Modifier = Modifier,
    color: Color = Fit.accent,
    goal: Float? = null,
    height: Dp = 132.dp,
) {
    val c = Fit.colors
    val entry = rememberEntry(bars.size)
    val top = maxOf(bars.maxOfOrNull { it.value } ?: 0f, goal ?: 0f, 1f) * 1.08f
    Column(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().height(height)) {
            if (goal != null) {
                Canvas(Modifier.fillMaxSize()) {
                    val y = size.height * (1 - goal / top)
                    drawLine(c.textMuted, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx())))
                }
            }
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                bars.forEach { bar ->
                    val solid = bar.highlight || bars.none { it.highlight }
                    val fraction = (bar.value / top * entry).coerceIn(0.02f, 1f)
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            Modifier
                                .widthIn(max = 32.dp)
                                .fillMaxWidth()
                                .fillMaxHeight(fraction)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (solid) color else color.copy(alpha = 0.42f)),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            if (bar.caption.isNotEmpty() && fraction > 0.2f) {
                                Text(bar.caption, Modifier.padding(top = 5.dp), style = Fit.type.labelSmall, color = if (solid) c.onAccent else c.text, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            bars.forEach { bar ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(bar.label, style = Fit.type.labelSmall, color = if (bar.highlight) c.text else c.textMuted, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun LineChart(
    values: List<Float>,
    description: String,
    modifier: Modifier = Modifier,
    color: Color = Fit.accent,
    height: Dp = 110.dp,
    range: ClosedFloatingPointRange<Float>? = null,
) {
    Canvas(modifier.fillMaxWidth().height(height).clearAndSetSemantics { contentDescription = description }) {
        if (values.size < 2) return@Canvas
        val lo = range?.start ?: (values.min() - 2f)
        val hi = range?.endInclusive ?: (values.max() + 2f)
        val pad = 6.dp.toPx()
        fun at(i: Int) = Offset(
            pad + (size.width - pad * 2) * i / (values.size - 1),
            pad + (size.height - pad * 2) * (1 - ((values[i] - lo) / (hi - lo).coerceAtLeast(0.01f)).coerceIn(0f, 1f)),
        )
        val line = Path().apply {
            moveTo(at(0).x, at(0).y)
            for (i in 1 until values.size) {
                val a = at(i - 1)
                val b = at(i)
                val mid = (a.x + b.x) / 2
                cubicTo(mid, a.y, mid, b.y, b.x, b.y)
            }
        }
        val area = Path().apply {
            addPath(line)
            lineTo(at(values.lastIndex).x, size.height)
            lineTo(at(0).x, size.height)
            close()
        }
        drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.30f), Color.Transparent)))
        drawPath(line, color, style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(color, 4.5.dp.toPx(), at(values.lastIndex))
    }
}

@Composable
fun MacroMeter(label: String, eaten: Int, goal: Int, color: Color, modifier: Modifier = Modifier) {
    Column(modifier.clearAndSetSemantics { contentDescription = "$label, $eaten of $goal grams" }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = Fit.type.labelMedium, color = Fit.colors.textMuted)
        Row(verticalAlignment = Alignment.Bottom) {
            Text("$eaten", Modifier.alignByBaseline(), style = Fit.type.titleLarge, color = Fit.colors.text)
            Text(" / $goal g", Modifier.alignByBaseline(), style = Fit.type.labelSmall, color = Fit.colors.textMuted)
        }
        ProgressLine(eaten / goal.toFloat(), color = color, height = 6.dp)
    }
}

@Composable
fun Dot(color: Color, size: Dp = 9.dp) = Box(Modifier.size(size).clip(PillShape).background(color))
