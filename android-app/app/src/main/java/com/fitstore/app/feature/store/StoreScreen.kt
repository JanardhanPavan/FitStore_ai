package com.fitstore.app.feature.store

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitstore.app.core.designsystem.bleed
import com.fitstore.app.core.designsystem.ChipRow
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.FitScreen
import com.fitstore.app.core.designsystem.GlassCard
import com.fitstore.app.core.designsystem.GlassChip
import com.fitstore.app.core.designsystem.GlassField
import com.fitstore.app.core.designsystem.GlassIconButton
import com.fitstore.app.core.designsystem.GlassSheet
import com.fitstore.app.core.designsystem.ListRow
import com.fitstore.app.core.designsystem.MessageState
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.ProductArt
import com.fitstore.app.core.designsystem.SectionHeader
import com.fitstore.app.core.designsystem.Skeleton
import com.fitstore.app.core.designsystem.Space
import com.fitstore.app.core.designsystem.Tag
import com.fitstore.app.core.domain.Suggestion
import com.fitstore.app.core.domain.rupees
import com.fitstore.app.core.model.Category
import com.fitstore.app.core.model.Product
import com.fitstore.app.navigation.Navigator
import com.fitstore.app.navigation.Routes

@Composable
fun StoreScreen(go: Navigator, vm: StoreViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    var sorting by remember { mutableStateOf(false) }
    val browsing = s.filters.query.isBlank() && s.filters.category == null
    FitScreen(
        Pillar.Store,
        "Store",
        tab = true,
        actions = {
            GlassIconButton(FitIcons.Receipt, "Your orders", { go.to(Routes.ORDERS) })
            GlassIconButton(FitIcons.Cart, "Cart, ${s.cartCount} items", { go.to(Routes.CART) }, badge = s.cartCount)
        },
        overlay = {
            GlassSheet(sorting, "Sort products", { sorting = false }) {
                SortBy.entries.forEach { sort ->
                    ListRow(sort.label, onClick = { vm.sort(sort); sorting = false }, trailing = { if (s.filters.sort == sort) Icon(FitIcons.Check, "Selected", Modifier.size(22.dp), tint = Fit.accent) })
                }
            }
        },
    ) {
        item(key = "search") {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically) {
                GlassField(s.filters.query, vm::search, "Search the store", Modifier.weight(1f), hint = "Protein, bands, shoes", icon = FitIcons.Search, showLabel = false, keyboard = KeyboardOptions(imeAction = ImeAction.Search))
                GlassIconButton(FitIcons.Sliders, "Sort products", { sorting = true }, size = 52.dp, floating = false)
            }
        }
        item(key = "categories") {
            ChipRow {
                GlassChip("All", s.filters.category == null, { vm.category(null) })
                Category.entries.forEach { GlassChip(it.label, s.filters.category == it, { vm.category(it) }) }
            }
        }
        if (s.failed) {
            item(key = "failed") { MessageState(FitIcons.Refresh, "The store did not load", "Check your connection and try again. Your cart is safe.", action = "Try again", onAction = vm::refresh) }
            return@FitScreen
        }
        if (s.loading) {
            items(3) { Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) { repeat(2) { Skeleton(Modifier.weight(1f), 210.dp) } } }
            return@FitScreen
        }
        if (browsing && s.picks.isNotEmpty()) {
            item(key = "picks-title") { SectionHeader("Picked from your week", action = "See why", onAction = { go.to(Routes.REPORT) }) }
            item(key = "picks") {
                LazyRow(Modifier.bleed(Space.gutter), contentPadding = PaddingValues(horizontal = Space.gutter), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                    items(s.picks, key = { it.product.id }) { PickCard(it) { go.to(Routes.product(it.product.id)) } }
                }
            }
        }
        item(key = "all-title") { SectionHeader(if (browsing) "Everything" else "${s.shown.size} ${if (s.shown.size == 1) "product" else "products"}") }
        if (s.shown.isEmpty()) {
            item(key = "none") { MessageState(FitIcons.Search, "Nothing matches that", "Try a shorter word, or look in every category.", action = "Clear search", onAction = vm::reset) }
        }
        items(s.shown.chunked(2), key = { row -> row.joinToString { it.id.toString() } }) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                row.forEach { p -> ProductCard(p, Modifier.weight(1f)) { go.to(Routes.product(p.id)) } }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PickCard(pick: Suggestion, onClick: () -> Unit) {
    GlassCard(Modifier.width(290.dp), onClick = onClick, tint = Fit.accent.copy(alpha = 0.12f)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            ProductArt(pick.product.shape, Color(pick.product.colorHex), Modifier.size(78.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(pick.product.name, style = Fit.type.titleMedium, color = Fit.colors.text, maxLines = 2)
                Text(rupees(pick.product.price), style = Fit.type.titleLarge, color = Fit.colors.text)
            }
        }
        Text(pick.reason, style = Fit.type.bodySmall, color = Fit.colors.textMuted, minLines = 2, maxLines = 3)
        Tag(pick.evidence)
    }
}

@Composable
private fun ProductCard(p: Product, modifier: Modifier, onClick: () -> Unit) {
    GlassCard(modifier, onClick = onClick, padding = PaddingValues(14.dp), spacing = 6.dp) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.25f), contentAlignment = Alignment.Center) {
            ProductArt(p.shape, Color(p.colorHex), Modifier.padding(4.dp))
        }
        Text(p.name, style = Fit.type.titleMedium, color = Fit.colors.text, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Rating(p)
        PriceLine(p)
    }
}

@Composable
fun Rating(p: Product) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(FitIcons.Star, "Rated", Modifier.size(13.dp), tint = Fit.colors.sun)
        Text("${p.rating} (${p.ratings})", style = Fit.type.labelSmall, color = Fit.colors.textMuted)
    }
}

@Composable
fun PriceLine(p: Product, large: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(rupees(p.price), Modifier.alignByBaseline(), style = if (large) Fit.type.displaySmall else Fit.type.titleLarge, color = Fit.colors.text)
        if (p.percentOff > 0) {
            Text(rupees(p.mrp), Modifier.alignByBaseline(), style = Fit.type.labelMedium, color = Fit.colors.textMuted, textDecoration = TextDecoration.LineThrough)
            if (large) Text("${p.percentOff}% off", Modifier.alignByBaseline(), style = Fit.type.titleSmall, color = Fit.colors.positive)
        }
    }
}
