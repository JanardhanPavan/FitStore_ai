package com.fitstore.app.core.designsystem

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow

/** What the person picked in Settings. */
enum class GlassQuality(val label: String, val detail: String) {
    Auto("Automatic", "Picks the best look this phone can run smoothly"),
    Full("Full glass", "Blur and edge refraction. Needs Android 13 or newer"),
    Blur("Blur only", "Frosted panels. Needs Android 12 or newer"),
    Plain("Simple", "No blur. Best for battery and older phones"),
}

/** What the phone actually draws. */
enum class GlassTier {
    Refract, Frost, Plain;

    companion object {
        fun forSdk(sdk: Int): GlassTier = when {
            sdk >= Build.VERSION_CODES.TIRAMISU -> Refract
            sdk >= Build.VERSION_CODES.S -> Frost
            else -> Plain
        }

        fun resolve(quality: GlassQuality, sdk: Int, lowRam: Boolean, powerSave: Boolean): GlassTier {
            val best = forSdk(sdk)
            return when (quality) {
                GlassQuality.Auto -> if (lowRam || powerSave) Plain else best
                GlassQuality.Full -> best
                GlassQuality.Blur -> if (best == Plain) Plain else Frost
                GlassQuality.Plain -> Plain
            }
        }
    }
}

val LocalGlassTier = staticCompositionLocalOf { GlassTier.Plain }

/** The picture that floating glass blurs. Null where nothing is captured, so glass falls back to plain. */
val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

val CardShape = RoundedCornerShape(26.dp)
val TileShape = RoundedCornerShape(18.dp)
val PillShape = RoundedCornerShape(50)

/** The soft glow behind every screen. It is what the glass picks up. */
@Composable
fun Ambient(modifier: Modifier = Modifier) {
    val c = Fit.colors
    val accent by animateColorAsState(Fit.accent, tween(500), label = "ambient")
    val second by animateColorAsState(c.companion(LocalPillar.current), tween(500), label = "ambientSecond")
    val strength = if (c.isDark) 0.62f else 0.34f
    Box(
        modifier
            .fillMaxSize()
            .background(c.ink)
            .drawBehind {
                val w = size.width
                val h = size.height
                fun glow(color: Color, alpha: Float, x: Float, y: Float, radius: Float) = drawRect(
                    Brush.radialGradient(
                        0f to color.copy(alpha = alpha),
                        0.45f to color.copy(alpha = alpha * 0.72f),
                        0.75f to color.copy(alpha = alpha * 0.22f),
                        1f to color.copy(alpha = 0f),
                        center = Offset(x, y),
                        radius = radius,
                    ),
                )
                glow(accent, strength, w * 0.87f, w * 0.12f, w * 0.62f)
                glow(second, strength * 0.62f, -w * 0.01f, h * 0.51f, w * 0.52f)
                glow(accent, strength * 0.5f, w * 0.90f, h * 0.91f, w * 0.54f)
            },
    )
}

@Composable
private fun edgeBrush(): Brush {
    val c = Fit.colors
    return Brush.linearGradient(listOf(c.edgeLight, c.edgeShade, c.edgeShade, c.edgeLight.copy(alpha = c.edgeLight.alpha * 0.35f)))
}

/**
 * Glass for content that scrolls. The glow behind it is already smooth, so blurring it would cost
 * frames and change nothing: translucency and a lit edge give the same look at every tier.
 */
@Composable
fun Modifier.restingGlass(shape: Shape = CardShape, tint: Color = Color.Transparent): Modifier {
    val c = Fit.colors
    val sheen = Brush.verticalGradient(listOf(c.glassStrong.copy(alpha = (c.glassStrong.alpha * 0.9f)), c.glass))
    return this
        .clip(shape)
        .background(sheen)
        .background(tintBrush(tint))
        .border(0.8.dp, edgeBrush(), shape)
}

/** See-through tints pool at the top of the glass and thin out below. Solid ones stay even. */
private fun tintBrush(tint: Color): Brush =
    if (tint.alpha == 0f || tint.alpha > 0.5f) SolidColor(tint)
    else Brush.verticalGradient(listOf(tint.copy(alpha = (tint.alpha * 2.4f).coerceAtMost(0.5f)), tint.copy(alpha = tint.alpha * 0.8f)))

/** Glass that floats over moving content: bars, sheets, map and camera overlays. */
@Composable
fun Modifier.floatingGlass(shape: Shape = PillShape, tint: Color = Color.Transparent, solidity: Float = 0.62f): Modifier {
    val c = Fit.colors
    val tier = LocalGlassTier.current
    val backdrop = LocalBackdrop.current
    if (backdrop == null || tier == GlassTier.Plain) {
        return this
            .clip(shape)
            .background(c.inkRaised.copy(alpha = 0.94f))
            .background(tint)
            .border(0.8.dp, edgeBrush(), shape)
    }
    return this
        .drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                vibrancy()
                blur((if (tier == GlassTier.Refract) 10.dp else 18.dp).toPx())
                if (tier == GlassTier.Refract) {
                    lens(16.dp.toPx(), 26.dp.toPx())
                }
            },
            highlight = { if (tier == GlassTier.Refract) Highlight.Default else Highlight.Plain },
            shadow = { Shadow(radius = 20.dp, color = Color.Black.copy(alpha = if (c.isDark) 0.35f else 0.12f)) },
            onDrawSurface = {
                drawRect(c.inkRaised.copy(alpha = solidity))
                drawRect(tint)
            },
        )
        .clip(shape)
}

@Composable
fun Modifier.springyClick(
    label: String? = null,
    role: Role = Role.Button,
    enabled: Boolean = true,
    /** The colour of the control, which a sheet or screen it opens starts with. */
    color: Color = Color.Transparent,
    onClick: () -> Unit,
): Modifier {
    val taps = LocalTaps.current
    val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.965f else 1f,
        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .onPlaced { place[0] = it }
        .clickable(source, indication = null, enabled = enabled, onClickLabel = label, role = role) {
            taps.record(place[0], color)
            onClick()
        }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    tint: Color = Color.Transparent,
    shape: Shape = CardShape,
    padding: PaddingValues = PaddingValues(18.dp),
    spacing: Dp = Space.m,
    content: @Composable ColumnScope.() -> Unit,
) {
    val click = if (onClick != null) Modifier.springyClick(onClick = onClick) else Modifier
    CompositionLocalProvider(LocalContentColor provides Fit.colors.text) {
        Column(
            modifier.fillMaxWidth().then(click).restingGlass(shape, tint).padding(padding),
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content,
        )
    }
}

enum class ButtonKind { Primary, Glass, Danger }

@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    trailing: String? = null,
    /** Shows the loading dots in place of the icon and takes no taps. */
    busy: Boolean = false,
) {
    val c = Fit.colors
    val accent = Fit.accent
    val fg = when (kind) {
        ButtonKind.Primary -> c.onAccent
        ButtonKind.Glass -> c.text
        ButtonKind.Danger -> c.danger
    }
    val surface = if (kind == ButtonKind.Primary) {
        Modifier
            .clip(PillShape)
            .background(accent)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent)))
            .border(0.8.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.05f))), PillShape)
    } else {
        Modifier.restingGlass(PillShape)
    }
    Row(
        modifier
            .springyClick(enabled = enabled && !busy, color = if (kind == ButtonKind.Primary) accent else Color.Transparent, onClick = onClick)
            .graphicsLayer { alpha = if (enabled || busy) 1f else 0.45f }
            .then(surface)
            .defaultMinSize(minHeight = 52.dp)
            .padding(horizontal = 22.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) LoadingDots(size = 24.dp, color = fg) else if (icon != null) Icon(icon, null, Modifier.size(20.dp), tint = fg)
        Text(text, style = Fit.type.labelLarge, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (trailing != null) Text(trailing, style = Fit.type.labelLarge, color = fg, maxLines = 1)
    }
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    floating: Boolean = true,
    tint: Color = Color.Unspecified,
    fill: Color = Color.Transparent,
    enabled: Boolean = true,
    badge: Int = 0,
) {
    val c = Fit.colors
    Box(modifier) {
        Box(
            Modifier
                .springyClick(enabled = enabled, color = fill, onClick = onClick)
                .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
                .then(if (floating) Modifier.floatingGlass(CircleShape, fill) else Modifier.restingGlass(CircleShape, fill))
                .size(size),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, label, Modifier.size(size * 0.44f), tint = if (tint == Color.Unspecified) c.text else tint)
        }
        if (badge > 0) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .defaultMinSize(20.dp, 20.dp)
                    .clip(PillShape)
                    .background(Fit.accent)
                    .padding(horizontal = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("$badge", style = Fit.type.labelSmall, color = c.onAccent)
            }
        }
    }
}

@Composable
fun GlassChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val c = Fit.colors
    val accent = Fit.accent
    val bg by animateColorAsState(if (selected) accent else Color.Transparent, label = "chip")
    val fg by animateColorAsState(if (selected) c.onAccent else c.text, label = "chipText")
    Row(
        modifier
            .springyClick(onClick = onClick)
            .semanticsSelected(selected)
            .restingGlass(PillShape, bg)
            .defaultMinSize(minHeight = 44.dp)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(16.dp), tint = fg)
        Text(text, style = Fit.type.titleSmall, color = fg, maxLines = 1)
    }
}
