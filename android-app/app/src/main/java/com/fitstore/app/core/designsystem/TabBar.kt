package com.fitstore.app.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlin.math.abs

data class TabItem(val pillar: Pillar, val label: String, val icon: ImageVector)

/** The floating bar. One glass lens slides under the selected tab and takes that tab's color. */
@Composable
fun GlassTabBar(items: List<TabItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = Fit.colors
    BoxWithConstraints(
        modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .floatingGlass(PillShape)
            .padding(6.dp)
            .height(58.dp),
    ) {
        val cell = maxWidth / items.size
        // Two springs chase the same tab. The gap between them stretches the drop while it flows.
        val quick by animateFloatAsState(selected.toFloat(), spring(0.85f, 290f), label = "front")
        val slow by animateFloatAsState(selected.toFloat(), spring(0.72f, 110f), label = "tail")
        val tint by animateColorAsState(c.of(items[selected].pillar), tween(260), label = "tab")
        val bends = LocalGlassTier.current == GlassTier.Refract
        val base = c.inkRaised
        val icons = rememberLayerBackdrop { drawRect(base); drawContent() }
        val lens = @Composable {
            LiquidGlass(
                drops = {
                    val w = cell.toPx()
                    val stretch = abs(quick - slow)
                    val swell = 3.dp.toPx() * (stretch * 2).coerceAtMost(1f)
                    val h = 58.dp.toPx()
                    val left = minOf(quick, slow) * w
                    listOf(Drop(Rect(left, -swell, left + w + stretch * w, h + swell), h / 2 + swell, tint.copy(alpha = 0.30f)))
                },
                modifier = Modifier.matchParentSize(),
                backdrop = icons,
                outset = 6.dp,
                blur = 0.dp,
                bend = { 0.12f + 0.22f * (abs(quick - slow) * 2).coerceAtMost(1f) },
                shadow = 0f,
            )
        }
        if (!bends) lens()
        Row(Modifier.fillMaxSize().then(if (bends) Modifier.layerBackdrop(icons) else Modifier).selectableGroup()) {
            items.forEachIndexed { i, item ->
                val on = i == selected
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(PillShape)
                        .selectable(on, remember { MutableInteractionSource() }, null, role = Role.Tab) { onSelect(i) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                ) {
                    Icon(item.icon, null, Modifier.size(22.dp), tint = if (on) c.of(item.pillar) else c.textMuted)
                    Text(item.label, style = Fit.type.labelSmall, color = if (on) c.text else c.textMuted, maxLines = 1)
                }
            }
        }
        if (bends) lens()
    }
}
