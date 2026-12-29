package com.fitstore.app.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import com.fitstore.app.core.model.ProductShape

/** Drawn product pictures, used until the catalog has photos. Coordinates are on a 100 x 100 board. */
@Composable
fun ProductArt(shape: ProductShape, color: Color, modifier: Modifier = Modifier) {
    val dark = lerp(color, Color.Black, 0.45f)
    val darker = lerp(color, Color.Black, 0.68f)
    val light = lerp(color, Color.White, 0.45f)
    Canvas(modifier.aspectRatio(1f)) {
        val u = size.minDimension / 100f
        scale(1f, 1f / 6f, Offset(50 * u, 87 * u)) {
            drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent), Offset(50 * u, 87 * u), 36 * u), 36 * u, Offset(50 * u, 87 * u))
        }
        fun box(x: Float, y: Float, w: Float, h: Float, r: Float, brush: Brush) =
            drawRoundRect(brush, Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(r * u))
        fun side(x: Float, w: Float) = Brush.horizontalGradient(listOf(light, color, dark), x * u, (x + w) * u)
        fun shine(x: Float, y: Float, w: Float, h: Float) = box(x, y, w, h, w / 2, SolidColor(Color.White.copy(alpha = 0.38f)))
        val metal = Brush.verticalGradient(listOf(Color(0xFFE9ECF3), Color(0xFF8B92A5)))
        val paper = Brush.horizontalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFD9DCE6)))
        when (shape) {
            ProductShape.Tub -> {
                box(27f, 26f, 46f, 60f, 9f, side(27f, 46f))
                box(24f, 14f, 52f, 15f, 5f, SolidColor(darker))
                repeat(12) { box(26.5f + it * 4.1f, 16.5f, 1.3f, 10f, 0.6f, SolidColor(Color.White.copy(alpha = 0.13f))) }
                box(27f, 42f, 46f, 26f, 0f, paper)
                box(32f, 47f, 27f, 5.5f, 2f, SolidColor(darker))
                box(32f, 56f, 18f, 3.4f, 1.7f, SolidColor(color))
                box(32f, 61.5f, 12f, 2.6f, 1.3f, SolidColor(Color(0xFFAAB0C0)))
                shine(31f, 31f, 3f, 9f)
                shine(31f, 72f, 3f, 10f)
            }
            ProductShape.Dumbbell -> rotate(-18f) {
                box(20f, 46f, 60f, 8f, 3f, metal)
                listOf(12f to 38f, 21f to 50f, 30f to 42f, 80f to 38f, 71f to 50f, 62f to 42f).forEach { (x, h) ->
                    box(x, 50 - h / 2, 8f, h, 3f, side(x, 8f))
                    shine(x + 1.6f, 54 - h / 2, 1.5f, h - 14)
                }
            }
            ProductShape.Bands -> listOf(light, color, dark).forEachIndexed { i, tone ->
                drawOval(tone, Offset((23 + i * 9) * u, (18 + i * 5) * u), Size(36 * u, 58 * u), style = Stroke(7f * u))
                drawOval(Color.White.copy(alpha = 0.3f), Offset((22 + i * 9) * u, (17 + i * 5) * u), Size(36 * u, 58 * u), style = Stroke(1.2f * u))
            }
            ProductShape.Mat -> {
                box(26f, 40f, 56f, 40f, 4f, side(26f, 56f))
                drawCircle(dark, 20 * u, Offset(28 * u, 60 * u))
                listOf(15f, 10f, 5f).forEach { drawCircle(light, it * u, Offset(28 * u, 60 * u), style = Stroke(1.8f * u)) }
                box(56f, 40f, 5f, 40f, 0f, SolidColor(dark))
            }
            ProductShape.Bottle -> {
                box(43f, 10f, 14f, 10f, 3f, SolidColor(dark))
                box(34f, 19f, 32f, 10f, 4f, metal)
                box(31f, 28f, 38f, 58f, 11f, side(31f, 38f))
                shine(35f, 34f, 3f, 42f)
                listOf(42f, 52f, 62f, 72f).forEach { box(58f, it, 7f, 1.6f, 0.8f, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.8f), Color.White.copy(alpha = 0.8f)))) }
            }
            ProductShape.Shoe -> {
                val body = Path().apply {
                    moveTo(14 * u, 70 * u); lineTo(16 * u, 40 * u)
                    quadraticTo(26 * u, 46 * u, 36 * u, 34 * u)
                    quadraticTo(52 * u, 54 * u, 72 * u, 57 * u)
                    quadraticTo(88 * u, 60 * u, 87 * u, 72 * u); close()
                }
                drawPath(body, side(14f, 73f))
                box(12f, 69f, 77f, 11f, 5.5f, paper)
                box(12f, 75f, 77f, 5f, 2.5f, SolidColor(light))
                listOf(40f to 44f, 47f to 49f, 54f to 53f).forEach { (x, y) ->
                    drawLine(Color.White, Offset(x * u, y * u), Offset((x - 6) * u, (y + 8) * u), 2.2f * u, StrokeCap.Round)
                }
            }
            ProductShape.Bar -> rotate(-16f) {
                box(12f, 36f, 76f, 28f, 3f, side(12f, 76f))
                box(26f, 42f, 36f, 7f, 2f, paper)
                box(26f, 53f, 22f, 4f, 2f, SolidColor(light))
                listOf(12f, 82f).forEach { box(it, 36f, 6f, 28f, 1f, metal) }
            }
            ProductShape.Strap -> {
                drawOval(color, Offset(20 * u, 24 * u), Size(60 * u, 54 * u), style = Stroke(9 * u))
                box(35f, 63f, 30f, 20f, 9f, Brush.verticalGradient(listOf(Color(0xFF3A4052), Color(0xFF171A24))))
                val beat = Path().apply {
                    moveTo(41 * u, 73 * u); lineTo(45 * u, 73 * u); lineTo(47 * u, 69 * u)
                    lineTo(51 * u, 77 * u); lineTo(53 * u, 73 * u); lineTo(59 * u, 73 * u)
                }
                drawPath(beat, light, style = Stroke(1.8f * u, cap = StrokeCap.Round))
            }
        }
    }
}

