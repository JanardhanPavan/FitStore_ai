package com.fitstore.app.feature.orders

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.fitstore.app.core.data.CartRepository
import com.fitstore.app.core.data.OrderRepository
import com.fitstore.app.core.designsystem.ButtonKind
import com.fitstore.app.core.designsystem.Chevron
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.FitScreen
import com.fitstore.app.core.designsystem.GlassButton
import com.fitstore.app.core.designsystem.GlassCard
import com.fitstore.app.core.designsystem.GlassSheet
import com.fitstore.app.core.designsystem.Hairline
import com.fitstore.app.core.designsystem.ListRow
import com.fitstore.app.core.designsystem.MapCanvas
import com.fitstore.app.core.designsystem.MapMarker
import com.fitstore.app.core.designsystem.MessageState
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.ProductArt
import com.fitstore.app.core.designsystem.ProgressLine
import com.fitstore.app.core.designsystem.SampleNote
import com.fitstore.app.core.designsystem.SectionHeader
import com.fitstore.app.core.designsystem.Space
import com.fitstore.app.core.designsystem.Tag
import com.fitstore.app.core.designsystem.restingGlass
import com.fitstore.app.core.domain.dayOf
import com.fitstore.app.core.domain.rupees
import com.fitstore.app.core.domain.timeOf
import com.fitstore.app.core.model.MapPoint
import com.fitstore.app.core.model.Order
import com.fitstore.app.core.model.OrderStage
import com.fitstore.app.navigation.Navigator
import com.fitstore.app.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class OrdersViewModel @Inject constructor(repo: OrderRepository) : ViewModel() {
    val orders: StateFlow<List<Order>> = repo.orders
}

@HiltViewModel
class OrderViewModel @Inject constructor(handle: SavedStateHandle, private val repo: OrderRepository, private val cart: CartRepository) : ViewModel() {
    private val id: String = handle.get<String>("id").orEmpty()
    val order: StateFlow<Order?> = repo.orders.map { list -> list.find { it.id == id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), repo.orders.value.find { it.id == id })

    fun cancel() = repo.cancel(id)
    fun buyAgain() = order.value?.lines?.forEach { cart.add(it.product, it.option, it.quantity) }
}

private fun status(o: Order): String = if (o.cancelled) "Cancelled" else o.stage.label

@Composable
fun OrdersScreen(go: Navigator, vm: OrdersViewModel = hiltViewModel()) {
    val orders by vm.orders.collectAsStateWithLifecycle()
    FitScreen(Pillar.Store, "Your orders", onBack = go::back) {
        if (orders.isEmpty()) {
            item { MessageState(FitIcons.Package, "No orders yet", "Orders you place show up here with live tracking.", action = "Browse the store", onAction = { go.tab(Routes.STORE) }) }
        }
        items(orders, key = { it.id }) { o ->
            GlassCard(onClick = { go.to(Routes.order(o.id)) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(o.id, style = Fit.type.titleMedium, color = Fit.colors.text)
                        Text("${dayOf(o.placedAt.toLocalDate())}, ${rupees(o.total)}", style = Fit.type.bodySmall, color = Fit.colors.textMuted)
                    }
                    Tag(status(o), color = when { o.cancelled -> Fit.colors.danger; o.isActive -> Fit.accent; else -> Fit.colors.positive })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically) {
                    o.lines.take(4).forEach { ProductArt(it.product.shape, Color(it.product.colorHex), Modifier.size(52.dp)) }
                    Text(o.lines.joinToString { it.product.name }, Modifier.weight(1f), style = Fit.type.bodySmall, color = Fit.colors.textMuted, maxLines = 2)
                    Chevron()
                }
                if (o.isActive) ProgressLine((o.stage.ordinal + 1) / 5f, height = 5.dp)
            }
        }
    }
}

private val CourierRoute = listOf(MapPoint(.12f, .82f), MapPoint(.12f, .56f), MapPoint(.38f, .56f), MapPoint(.38f, .30f), MapPoint(.66f, .30f), MapPoint(.66f, .50f), MapPoint(.88f, .50f), MapPoint(.88f, .24f))

@Composable
fun OrderScreen(go: Navigator, vm: OrderViewModel = hiltViewModel()) {
    val order by vm.order.collectAsStateWithLifecycle()
    var confirming by remember { mutableStateOf(false) }
    val o = order
    FitScreen(
        Pillar.Store,
        "Order ${o?.id.orEmpty()}",
        onBack = go::back,
        overlay = {
            GlassSheet(confirming, "Cancel this order?", { confirming = false }) {
                Text("It has not shipped yet, so you will get the full ${rupees(o?.total ?: 0)} back.", style = Fit.type.bodyLarge, color = Fit.colors.textMuted)
                GlassButton("Cancel order", { vm.cancel(); confirming = false }, Modifier.fillMaxWidth(), ButtonKind.Danger)
                GlassButton("Keep my order", { confirming = false }, Modifier.fillMaxWidth(), ButtonKind.Glass)
            }
        },
    ) {
        if (o == null) {
            item { MessageState(FitIcons.Package, "We could not find that order", "It may belong to another account.", action = "See all orders", onAction = { go.replace(Routes.ORDERS) }) }
            return@FitScreen
        }
        item(key = "headline") {
            Column(Modifier.padding(top = Space.s), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(headline(o), style = Fit.type.headlineLarge, color = Fit.colors.text)
                Text(subline(o), style = Fit.type.bodyLarge, color = Fit.colors.textMuted)
            }
        }
        if (!o.cancelled && o.stage == OrderStage.OutForDelivery) {
            item(key = "map") {
                Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    Box(Modifier.fillMaxWidth().height(240.dp).restingGlass()) {
                        MapCanvas(CourierRoute, "Map with your courier ${(o.courierProgress * 100).roundToInt()} percent of the way to you", seed = 12, done = o.courierProgress.coerceAtLeast(0.01f), markers = listOf(MapMarker(o.courierProgress, Fit.accent, big = true)))
                    }
                }
            }
        }
        item(key = "timeline") {
            GlassCard {
                if (o.cancelled) {
                    ListRow("Order cancelled", detail = "Your refund of ${rupees(o.total)} goes back to ${o.payment.label}", leading = { Icon(FitIcons.Close, null, Modifier.size(24.dp), tint = Fit.colors.danger) })
                } else {
                    Column { OrderStage.entries.forEach { TimelineRow(o, it) } }
                }
            }
        }
        item(key = "items-title") { SectionHeader("In this order") }
        item(key = "items") {
            GlassCard {
                o.lines.forEach { line ->
                    ListRow(
                        line.product.name, detail = listOfNotNull(line.option, "Quantity ${line.quantity}").joinToString(", "),
                        leading = { ProductArt(line.product.shape, Color(line.product.colorHex), Modifier.size(52.dp)) },
                        trailing = { Text(rupees(line.total), style = Fit.type.titleSmall, color = Fit.colors.text) },
                    )
                }
                Hairline()
                Row {
                    Text("Total, ${o.payment.label}", Modifier.weight(1f), style = Fit.type.titleMedium, color = Fit.colors.text)
                    Text(rupees(o.total), style = Fit.type.titleMedium, color = Fit.colors.text)
                }
            }
        }
        item(key = "address") {
            GlassCard { ListRow("Delivering to ${o.address.name}", detail = "${o.address.line}, ${o.address.city} ${o.address.pincode}", leading = { Icon(FitIcons.MapPin, null, Modifier.size(24.dp), tint = Fit.accent) }) }
        }
        item(key = "actions") {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                if (o.canCancel) GlassButton("Cancel order", { confirming = true }, Modifier.weight(1f), ButtonKind.Danger)
                if (!o.isActive) GlassButton("Buy again", { vm.buyAgain(); go.to(Routes.CART) }, Modifier.weight(1f), icon = FitIcons.Refresh)
            }
        }
        if (o.isActive) item(key = "note") { SampleNote("Practice order. It moves to the next step every few seconds so you can see tracking work.") }
    }
}

private fun headline(o: Order) = when {
    o.cancelled -> "Order cancelled"
    o.stage == OrderStage.Delivered -> "Delivered"
    o.stage == OrderStage.OutForDelivery -> {
        val minutes = ((1 - o.courierProgress) * 25).roundToInt()
        if (minutes <= 1) "Arriving now" else "$minutes min away"
    }
    else -> "Arriving ${dayOf(o.expected).let { if (it == "Tomorrow" || it == "Today") it.lowercase() else it }}"
}

private fun subline(o: Order) = when {
    o.cancelled -> "Nothing will be delivered."
    o.stage == OrderStage.Delivered -> "Enjoy your new gear."
    else -> o.stage.detail + "."
}

private fun iconOf(stage: OrderStage): ImageVector = when (stage) {
    OrderStage.Placed -> FitIcons.Receipt
    OrderStage.Packed -> FitIcons.Package
    OrderStage.Shipped -> FitIcons.Truck
    OrderStage.OutForDelivery -> FitIcons.MapPin
    OrderStage.Delivered -> FitIcons.PackageCheck
}

@Composable
private fun TimelineRow(o: Order, stage: OrderStage) {
    val done = stage <= o.stage
    val current = stage == o.stage && o.isActive
    val c = Fit.colors
    val accent = Fit.accent
    Row(
        Modifier.height(IntrinsicSize.Min).semantics(mergeDescendants = true) { stateDescription = if (current) "Current step" else if (done) "Done" else "Not yet" },
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(if (done) accent else c.hairline), contentAlignment = Alignment.Center) {
                Icon(iconOf(stage), null, Modifier.size(18.dp), tint = if (done) c.onAccent else c.textMuted)
            }
            if (stage != OrderStage.Delivered) {
                Box(Modifier.width(3.dp).weight(1f).background(if (stage < o.stage) accent else c.hairline))
            }
        }
        Column(Modifier.weight(1f).padding(top = 1.dp, bottom = if (stage == OrderStage.Delivered) 0.dp else 20.dp)) {
            Text(stage.label, style = Fit.type.titleMedium, color = if (done) c.text else c.textMuted)
            Text(o.stageTimes[stage]?.let { "${dayOf(it.toLocalDate())}, ${timeOf(it)}" } ?: stage.detail, style = Fit.type.bodySmall, color = c.textMuted)
        }
        if (current) Tag("Now")
    }
}

