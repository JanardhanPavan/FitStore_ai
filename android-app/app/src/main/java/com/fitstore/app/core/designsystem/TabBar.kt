package com.fitstore.app.core.designsystem

import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.unit.dp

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
        val x by animateDpAsState(cell * selected, spring(0.72f, 380f), label = "lens")
        Box(
            Modifier
                .offset(x)
                .width(cell)
                .fillMaxHeight()
                .restingGlass(PillShape, c.of(items[selected].pillar).copy(alpha = 0.22f)),
        )
        Row(Modifier.fillMaxSize().selectableGroup()) {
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
                    val tint = if (on) c.of(item.pillar) else c.textMuted
                    Icon(item.icon, null, Modifier.size(22.dp), tint = tint)
                    Text(item.label, style = Fit.type.labelSmall, color = if (on) c.text else c.textMuted, maxLines = 1)
                }
            }
        }
    }
}
