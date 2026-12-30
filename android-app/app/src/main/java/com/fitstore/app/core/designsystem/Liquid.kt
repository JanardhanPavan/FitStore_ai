package com.fitstore.app.core.designsystem

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.runtimeShaderEffect
import com.kyant.backdrop.effects.vibrancy

/** Where something on screen was tapped, so what it opens can grow out of it and go back into it. */
class TapOrigin(private val coordinates: LayoutCoordinates, val color: Color, private val at: Long) {
    private var last = coordinates.takeIf { it.isAttached }?.boundsInRoot() ?: Rect.Zero

    /** Follows the control while it is on screen, and remembers its last place after that. */
    val bounds: Rect
        get() {
            if (coordinates.isAttached) coordinates.boundsInRoot().takeIf { it.width > 1f && it.height > 1f }?.let { last = it }
            return last
        }

    val isFresh: Boolean get() = SystemClock.uptimeMillis() - at < 700 && bounds.width > 1f
}

/** Remembers the last tap. Not state on purpose: nothing redraws because of a tap alone. */
class Taps {
    private var last: TapOrigin? = null

    fun record(coordinates: LayoutCoordinates?, color: Color) {
        last = coordinates?.let { TapOrigin(it, color, SystemClock.uptimeMillis()) }
    }

    fun fresh(): TapOrigin? = last?.takeIf { it.isFresh }
}

val LocalTaps = staticCompositionLocalOf { Taps() }

/** One rounded drop of glass, in pixels. */
@Stable
data class Drop(val rect: Rect, val radius: Float, val color: Color)

fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/** Smooth 0 to 1 while [x] goes from [from] to [to]. */
fun ease(x: Float, from: Float = 0f, to: Float = 1f): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3 - 2 * t)
}

fun mix(a: Color, b: Color, t: Float): Color {
    val p = t.coerceIn(0f, 1f)
    return Color(mix(a.red, b.red, p), mix(a.green, b.green, p), mix(a.blue, b.blue, p), mix(a.alpha, b.alpha, p))
}

/** Between two rectangles. [t] may pass 1 for a moment, which is the bounce. */
fun mix(a: Rect, b: Rect, t: Float): Rect {
    val w = mix(a.width, b.width, t).coerceAtLeast(2f)
    val h = mix(a.height, b.height, t).coerceAtLeast(2f)
    val c = Offset(mix(a.center.x, b.center.x, t), mix(a.center.y, b.center.y, t))
    return Rect(Offset(c.x - w / 2, c.y - h / 2), Size(w, h))
}

/** The corner of a tapped control: round for buttons and chips, softer for cards. */
fun cornerOf(rect: Rect, card: Float): Float = minOf(rect.height / 2, rect.width / 2, card)

private const val MAX_DROPS = 3

/**
 * Up to three drops drawn as one body of glass. Drops that come close grow a neck and melt together.
 * Phones that can't bend the picture get the same shapes as plain or frosted panels, without the neck.
 *
 * @param outset how far the drawing may reach past the layout, for the shadow and the bounce
 * @param join how early two drops start to melt together
 * @param bend how strongly the edge bends what is behind it, 1 is a thick panel
 */
@Composable
fun LiquidGlass(
    drops: Density.() -> List<Drop>,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = LocalBackdrop.current,
    outset: Dp = 0.dp,
    blur: Dp = 10.dp,
    join: () -> Dp = { 26.dp },
    bend: () -> Float = { 1f },
    shadow: Float = 1f,
    alpha: () -> Float = { 1f },
) {
    val tier = LocalGlassTier.current
    val c = Fit.colors
    val area = modifier.outset(outset)
    fun Drop.moved(by: Float) = copy(rect = rect.translate(by, by))
    if (tier == GlassTier.Refract && backdrop != null) {
        Box(
            area.drawPlainBackdrop(
                backdrop = backdrop,
                shape = { RectangleShape },
                effects = {
                    if (blur > 0.dp) {
                        vibrancy()
                        blur(blur.toPx())
                    }
                    val edge = padding
                    val all = drops(this).take(MAX_DROPS).map { it.moved(outset.toPx()) }
                    val rects = FloatArray(MAX_DROPS * 4)
                    val corners = FloatArray(MAX_DROPS)
                    val colors = FloatArray(MAX_DROPS * 4)
                    all.forEachIndexed { i, d ->
                        rects[i * 4] = d.rect.center.x
                        rects[i * 4 + 1] = d.rect.center.y
                        rects[i * 4 + 2] = d.rect.width / 2
                        rects[i * 4 + 3] = d.rect.height / 2
                        corners[i] = d.radius.coerceIn(0f, minOf(d.rect.width, d.rect.height) / 2)
                        colors[i * 4] = d.color.red
                        colors[i * 4 + 1] = d.color.green
                        colors[i * 4 + 2] = d.color.blue
                        colors[i * 4 + 3] = d.color.alpha
                    }
                    val wide = size.width
                    val high = size.height
                    val px = 1.dp.toPx()
                    val neck = join().toPx().coerceAtLeast(0.5f)
                    val strength = bend()
                    val seen = alpha().coerceIn(0f, 1f)
                    runtimeShaderEffect("LiquidGlass", LIQUID_SHADER, "content") {
                        setFloatUniform("size", wide, high)
                        setFloatUniform("pad", edge)
                        setFloatUniform("px", px)
                        setFloatUniform("box", rects)
                        setFloatUniform("corner", corners)
                        setFloatUniform("tint", colors)
                        setFloatUniform("neck", neck)
                        setFloatUniform("bend", strength)
                        setFloatUniform("shade", shadow)
                        setFloatUniform("seen", seen)
                    }
                },
            ),
        )
        return
    }
    val frosted = tier == GlassTier.Frost && backdrop != null && blur > 0.dp
    fun Density.body(by: Float): Path = Path().apply {
        drops(this@body).forEach { d -> d.moved(by).let { addRoundRect(RoundRect(it.rect, CornerRadius(it.radius))) } }
    }
    val base = c.inkRaised
    val edge = Brush.verticalGradient(listOf(c.edgeLight, c.edgeShade))
    val glass = if (!frosted) Modifier else Modifier
        .drawWithContent { if (alpha() > 0.5f) clipPath(body(outset.toPx())) { this@drawWithContent.drawContent() } }
        .drawPlainBackdrop(backdrop, { RectangleShape }, { vibrancy(); blur(18.dp.toPx()) })
    Box(area) {
        if (frosted) Box(Modifier.fill().then(glass))
        Box(
            Modifier.fill().clipToBounds().drawBehind {
                val a = alpha().coerceIn(0f, 1f)
                drops(this).forEach { d ->
                    val m = d.moved(outset.toPx())
                    val round = CornerRadius(m.radius)
                    // Without blur the panel has to be nearly solid to stay readable.
                    if (!frosted) drawRoundRect(base, m.rect.topLeft, m.rect.size, round, alpha = 0.95f * a)
                    drawRoundRect(d.color, m.rect.topLeft, m.rect.size, round, alpha = d.color.alpha * a)
                    drawRoundRect(edge, m.rect.topLeft, m.rect.size, round, alpha = a, style = Stroke(0.8.dp.toPx()))
                }
            },
        )
    }
}

private fun Modifier.fill() = layout { m, k ->
    val p = m.measure(Constraints.fixed(k.maxWidth, k.maxHeight))
    layout(p.width, p.height) { p.place(0, 0) }
}

/** Takes the size it is given, and draws [by] further on every side. */
private fun Modifier.outset(by: Dp) = layout { m, k ->
    val o = by.roundToPx()
    val p = m.measure(Constraints.fixed(k.maxWidth + 2 * o, k.maxHeight + 2 * o))
    layout(k.maxWidth, k.maxHeight) { p.place(-o, -o) }
}

/**
 * Distance to rounded boxes joined with a smooth minimum gives the outline. Near the edge the picture
 * behind is sampled from further out, with a little more shift for red than for blue, like thick glass.
 */
private const val LIQUID_SHADER = """
uniform shader content;
uniform float2 size;
uniform float pad;
uniform float px;
uniform float4 box[3];
uniform float corner[3];
uniform float4 tint[3];
uniform float neck;
uniform float bend;
uniform float shade;
uniform float seen;

float one(float2 p, float4 b, float r) {
    float2 d = abs(p - b.xy) - b.zw + r;
    return length(max(d, float2(0.0))) + min(max(d.x, d.y), 0.0) - r;
}

float field(float2 p) {
    float d = 100000.0;
    for (int i = 0; i < 3; i++) {
        if (box[i].z > 0.0) {
            float e = one(p, box[i], corner[i]);
            float h = max(neck - abs(d - e), 0.0) / neck;
            d = min(d, e) - h * h * neck * 0.25;
        }
    }
    return d;
}

float3 behind(float2 p) {
    return float3(content.eval(clamp(p, float2(1.0), size - 1.0) + pad).rgb);
}

half4 main(float2 at) {
    float2 p = at - pad;
    float d = field(p);
    if (d > px) {
        if (shade <= 0.0) { return half4(0.0); }
        float s = field(p - float2(0.0, 10.0 * px));
        return half4(0.0, 0.0, 0.0, half(0.36 * shade * seen * exp(-max(s, 0.0) / (13.0 * px))));
    }
    float4 t = float4(0.0);
    float sum = 0.0;
    for (int i = 0; i < 3; i++) {
        if (box[i].z > 0.0) {
            float e = one(p, box[i], corner[i]) / px;
            float w = exp(-clamp(e + 4.0, -6.0, 60.0) / 5.0);
            if (i > 0 && e < -1.0) { w *= 6.0; }
            t += tint[i] * w;
            sum += w;
        }
    }
    t /= max(sum, 0.00001);
    float rim = 1.0 - clamp(-d / (24.0 * px), 0.0, 1.0);
    float3 g;
    if (rim <= 0.0) {
        g = mix(behind(p), t.rgb, t.a);
    } else {
        float2 e = float2(0.7 * px, 0.0);
        float2 n = float2(field(p + e.xy) - field(p - e.xy), field(p + e.yx) - field(p - e.yx));
        n /= max(length(n), 0.0001);
        float b3 = rim * rim * rim;
        float2 off = -n * b3 * 46.0 * px * bend;
        g = float3(behind(p + off * 1.1).r, behind(p + off).g, behind(p + off * 0.9).b);
        g = mix(g, t.rgb, t.a * (1.0 - 0.35 * b3 * min(bend, 1.0)));
        float l = dot(n, normalize(float2(-0.45, -1.0)));
        g += b3 * (0.06 + 0.12 * max(l, 0.0) + 0.07 * max(-l, 0.0));
        g += smoothstep(1.8, 0.3, -d / px) * (0.10 + 0.55 * pow(abs(l), 2.5));
    }
    float a = smoothstep(0.5 * px, -0.5 * px, d) * seen;
    return half4(half3(clamp(g, 0.0, 1.0) * a), half(a));
}
"""
