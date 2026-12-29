package com.fitstore.app.feature.store

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.FitScreen
import com.fitstore.app.core.designsystem.GlassButton
import com.fitstore.app.core.designsystem.GlassCard
import com.fitstore.app.core.designsystem.GlassChip
import com.fitstore.app.core.designsystem.GlassIconButton
import com.fitstore.app.core.designsystem.Hairline
import com.fitstore.app.core.designsystem.MessageState
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.ProductArt
import com.fitstore.app.core.designsystem.SectionHeader
import com.fitstore.app.core.designsystem.Space
import com.fitstore.app.core.designsystem.Stepper
import com.fitstore.app.core.designsystem.Tag
import com.fitstore.app.core.domain.rupees
import com.fitstore.app.core.model.Cart
import com.fitstore.app.navigation.Navigator
import com.fitstore.app.navigation.Routes

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductScreen(go: Navigator, vm: ProductViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val count by vm.cartCount.collectAsStateWithLifecycle()
    val p = s.product
    FitScreen(
        Pillar.Store,
        "",
        onBack = go::back,
        actions = { GlassIconButton(FitIcons.Cart, "Cart, $count items", { go.to(Routes.CART) }, badge = count) },
        bottomAction = if (p == null) null else {
            {
                Stepper("${s.quantity}", "quantity", vm::quantity, canDecrease = s.quantity > 1, canIncrease = s.quantity < 10, valueWidth = 34.dp)
                if (s.added) GlassButton("Go to cart", { go.to(Routes.CART) }, Modifier.weight(1f), icon = FitIcons.Check)
                else GlassButton("Add to cart", vm::add, Modifier.weight(1f), trailing = rupees(p.price * s.quantity))
            }
        },
    ) {
        if (s.missing) item { MessageState(FitIcons.Package, "This product is gone", "It may have sold out. The store has plenty more.", action = "Back to the store", onAction = go::back) }
        if (p == null) return@FitScreen
        item {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { ProductArt(p.shape, Color(p.colorHex), Modifier.size(250.dp)) }
        }
        item { Text(p.name, style = Fit.type.headlineLarge, color = Fit.colors.text) }
        item { Text(p.tagline, style = Fit.type.bodyLarge, color = Fit.colors.textMuted) }
        item { Rating(p) }
        item { PriceLine(p, large = true) }
        s.pick?.let { pick ->
            item {
                GlassCard(tint = Fit.accent.copy(alpha = 0.14f), spacing = Space.s) {
                    Text("Why this fits your week", style = Fit.type.titleMedium, color = Fit.colors.text)
                    Text(pick.reason, style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                    Tag(pick.evidence)
                }
            }
        }
        if (p.options.isNotEmpty()) {
            item { SectionHeader(p.optionLabel) }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    p.options.forEach { GlassChip(it, s.option == it, { vm.option(it) }) }
                }
            }
        }
        item { SectionHeader("About") }
        item { Text(p.description, style = Fit.type.bodyLarge, color = Fit.colors.textMuted) }
        item {
            GlassCard {
                p.facts.forEachIndexed { i, (label, value) ->
                    if (i > 0) Hairline()
                    Row(Modifier.padding(vertical = 2.dp)) {
                        Text(label, Modifier.weight(1f), style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                        Text(value, Modifier.weight(1.4f), style = Fit.type.titleSmall, color = Fit.colors.text)
                    }
                }
            }
        }
        item {
            Text("Free delivery on orders from ${rupees(Cart.FREE_DELIVERY_FROM)}.", style = Fit.type.bodySmall, color = Fit.colors.textMuted)
        }
    }
}
