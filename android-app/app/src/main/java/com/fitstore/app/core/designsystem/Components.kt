package com.fitstore.app.core.designsystem

import androidx.compose.ui.layout.layout
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun Modifier.semanticsSelected(isSelected: Boolean): Modifier = semantics { selected = isSelected }

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().padding(top = Space.m).defaultMinSize(minHeight = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f).semantics { heading() }, style = Fit.type.headlineSmall, color = Fit.colors.text)
        if (action != null) {
            Box(Modifier.springyClick(onClick = onAction).defaultMinSize(minHeight = 44.dp).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                Text(action, style = Fit.type.titleSmall, color = Fit.accent)
            }
        }
    }
}

/** A number and what it means. */
@Composable
fun Stat(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    accent: Color = Color.Unspecified,
    large: Boolean = false,
) {
    Column(modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                value,
                Modifier.alignByBaseline(),
                style = if (large) Fit.type.displaySmall else Fit.type.headlineSmall,
                color = if (accent == Color.Unspecified) Fit.colors.text else accent,
                maxLines = 1,
            )
            if (unit != null) Text(unit, Modifier.alignByBaseline(), style = Fit.type.labelMedium, color = Fit.colors.textMuted, maxLines = 1)
        }
        Text(label, style = Fit.type.labelMedium, color = Fit.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun StatRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.Bottom, content = content)
}

@Composable
fun IconBadge(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    Box(modifier.size(size).clip(CircleShape).background(tint.copy(alpha = 0.17f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(size * 0.46f), tint = tint)
    }
}

/** One line of a list: leading slot, two lines of text, trailing slot. */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.springyClick(onClick = onClick) else Modifier)
            .defaultMinSize(minHeight = 52.dp)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = Fit.type.titleMedium, color = Fit.colors.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (detail != null) Text(detail, style = Fit.type.bodySmall, color = Fit.colors.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke(this)
    }
}

@Composable
fun Chevron() = Icon(FitIcons.Forward, null, Modifier.size(20.dp), tint = Fit.colors.textMuted)

@Composable
fun Hairline(modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().height(1.dp).background(Fit.colors.hairline))

@Composable
fun Tag(text: String, modifier: Modifier = Modifier, color: Color = Fit.accent, icon: ImageVector? = null) {
    Row(
        modifier.clip(PillShape).background(color.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(13.dp), tint = color)
        Text(text, style = Fit.type.labelSmall, color = color, maxLines = 1)
    }
}

@Composable
fun GlassSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val c = Fit.colors
    val track by animateColorAsState(if (checked) Fit.accent else c.textMuted.copy(alpha = 0.35f), label = "track")
    val x by animateDpAsState(if (checked) 22.dp else 2.dp, label = "thumb")
    Box(modifier.size(50.dp, 30.dp).clip(PillShape).background(track)) {
        Box(Modifier.offset(x, 2.dp).size(26.dp).clip(CircleShape).background(Color.White))
    }
}

@Composable
fun ToggleRow(
    title: String,
    detail: String?,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    leading: (@Composable () -> Unit)? = null,
) {
    ListRow(
        title,
        Modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange),
        detail = detail,
        leading = leading,
        trailing = { GlassSwitch(checked) },
    )
}

/** Minus, value, plus. [onStep] gets -1 or +1. */
@Composable
fun Stepper(
    value: String,
    what: String,
    onStep: (Int) -> Unit,
    modifier: Modifier = Modifier,
    canDecrease: Boolean = true,
    canIncrease: Boolean = true,
    valueWidth: Dp = 48.dp,
    buttonSize: Dp = 44.dp,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        GlassIconButton(FitIcons.Minus, "Decrease $what", { onStep(-1) }, size = buttonSize, floating = false, enabled = canDecrease)
        Text(
            value,
            Modifier.width(valueWidth).semantics { contentDescription = "$what $value"; liveRegion = LiveRegionMode.Polite },
            style = Fit.type.titleLarge,
            color = Fit.colors.text,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        GlassIconButton(FitIcons.Plus, "Increase $what", { onStep(1) }, size = buttonSize, floating = false, enabled = canIncrease)
    }
}

@Composable
fun GlassField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    hint: String = "",
    icon: ImageVector? = null,
    error: String? = null,
    secret: Boolean = false,
    showLabel: Boolean = true,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    actions: KeyboardActions = KeyboardActions.Default,
    onBlur: () -> Unit = {},
) {
    val c = Fit.colors
    var focused by remember { mutableStateOf(false) }
    var revealed by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (showLabel) Text(label, style = Fit.type.titleSmall, color = c.textMuted)
        Row(
            Modifier
                .fillMaxWidth()
                .restingGlass(TileShape, if (focused) Fit.accent.copy(alpha = 0.10f) else Color.Transparent)
                .defaultMinSize(minHeight = 52.dp)
                .padding(start = 16.dp, end = if (secret) 4.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (icon != null) Icon(icon, null, Modifier.size(20.dp), tint = if (focused) Fit.accent else c.textMuted)
            BasicTextField(
                value,
                onValueChange,
                Modifier
                    .weight(1f)
                    .padding(vertical = 14.dp)
                    .onFocusChanged {
                        if (focused && !it.isFocused) onBlur()
                        focused = it.isFocused
                    }
                    .semantics {
                        contentDescription = label
                        if (error != null) error(error)
                    },
                textStyle = Fit.type.bodyLarge.copy(color = c.text),
                singleLine = true,
                cursorBrush = SolidColor(Fit.accent),
                keyboardOptions = keyboard,
                keyboardActions = actions,
                visualTransformation = if (secret && !revealed) PasswordVisualTransformation() else VisualTransformation.None,
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) Text(hint, style = Fit.type.bodyLarge, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        inner()
                    }
                },
            )
            if (secret) {
                GlassIconButton(
                    if (revealed) FitIcons.EyeOff else FitIcons.Eye,
                    if (revealed) "Hide password" else "Show password",
                    { revealed = !revealed },
                    size = 44.dp,
                    floating = false,
                )
            }
        }
        if (error != null) Text(error, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = Fit.type.bodySmall, color = c.danger)
    }
}

/** Shared empty and error state: says what happened and offers the way out. */
@Composable
fun MessageState(
    icon: ImageVector,
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        IconBadge(icon, Fit.accent, size = 64.dp)
        Text(title, style = Fit.type.headlineSmall, color = Fit.colors.text, textAlign = TextAlign.Center)
        Text(detail, style = Fit.type.bodyMedium, color = Fit.colors.textMuted, textAlign = TextAlign.Center)
        if (action != null) GlassButton(action, onAction, Modifier.padding(top = Space.s), kind = ButtonKind.Glass)
    }
}

/** Placeholder block shown while data loads. */
@Composable
fun Skeleton(modifier: Modifier = Modifier, height: Dp = 96.dp) {
    val pulse by rememberInfiniteTransition(label = "skeleton").animateFloat(
        0.45f,
        1f,
        infiniteRepeatable(tween(850, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )
    Box(modifier.fillMaxWidth().height(height).graphicsLayer { alpha = pulse }.restingGlass(CardShape))
}

/** Tells people when a screen runs on sample data. */
@Composable
fun SampleNote(text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(FitIcons.Info, null, Modifier.size(15.dp), tint = Fit.colors.textMuted)
        Text(text, style = Fit.type.bodySmall, color = Fit.colors.textMuted)
    }
}

/** Widens a sideways list past the padding around it, so items slide off the edge and not under a margin. */
fun Modifier.bleed(inset: Dp): Modifier = layout { measurable, constraints ->
    val extra = inset.roundToPx() * 2
    val width = constraints.maxWidth + extra
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}

/** A row of chips that scrolls sideways from edge to edge. */
@Composable
fun ChipRow(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.bleed(Space.gutter).horizontalScroll(rememberScrollState()).padding(horizontal = Space.gutter),
        horizontalArrangement = Arrangement.spacedBy(Space.s),
        content = content,
    )
}
