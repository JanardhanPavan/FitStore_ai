package com.fitstore.app.feature.store

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitstore.app.core.designsystem.ButtonKind
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.FitScreen
import com.fitstore.app.core.designsystem.GlassButton
import com.fitstore.app.core.designsystem.GlassCard
import com.fitstore.app.core.designsystem.GlassField
import com.fitstore.app.core.designsystem.GlassSheet
import com.fitstore.app.core.designsystem.Hairline
import com.fitstore.app.core.designsystem.IconBadge
import com.fitstore.app.core.designsystem.ListRow
import com.fitstore.app.core.designsystem.MessageState
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.ProductArt
import com.fitstore.app.core.designsystem.ProgressLine
import com.fitstore.app.core.designsystem.SampleNote
import com.fitstore.app.core.designsystem.SectionHeader
import com.fitstore.app.core.designsystem.Space
import com.fitstore.app.core.designsystem.Stepper
import com.fitstore.app.core.domain.rupees
import com.fitstore.app.core.model.Address
import com.fitstore.app.core.model.Cart
import com.fitstore.app.core.model.PaymentMethod
import com.fitstore.app.navigation.Navigator
import com.fitstore.app.navigation.Routes

@Composable
fun CartScreen(go: Navigator, vm: CartViewModel = hiltViewModel()) {
    val cart by vm.cart.collectAsStateWithLifecycle()
    val removed by vm.removed.collectAsStateWithLifecycle()
    FitScreen(
        Pillar.Store,
        "Cart",
        onBack = go::back,
        bottomAction = if (cart.lines.isEmpty()) null else {
            { GlassButton("Check out", { go.to(Routes.CHECKOUT) }, Modifier.weight(1f), trailing = rupees(cart.total)) }
        },
    ) {
        removed?.let { line ->
            item(key = "undo") {
                GlassCard {
                    ListRow("${line.product.name} removed", trailing = { GlassButton("Undo", vm::undo, kind = ButtonKind.Glass) })
                }
            }
        }
        if (cart.lines.isEmpty()) {
            item(key = "empty") { MessageState(FitIcons.Cart, "Your cart is empty", "Find gear and nutrition that fit how you train.", action = "Browse the store", onAction = { go.tab(Routes.STORE) }) }
            return@FitScreen
        }
        val missing = Cart.FREE_DELIVERY_FROM - cart.subtotal
        item(key = "delivery") {
            GlassCard(spacing = Space.s) {
                Text(if (missing > 0) "Add ${rupees(missing)} more for free delivery" else "You get free delivery", style = Fit.type.titleSmall, color = Fit.colors.text)
                ProgressLine(cart.subtotal / Cart.FREE_DELIVERY_FROM.toFloat(), color = if (missing > 0) Fit.accent else Fit.colors.positive, height = 6.dp)
            }
        }
        items(cart.lines, key = { it.key }) { line ->
            GlassCard(Modifier.animateItem()) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    ProductArt(line.product.shape, Color(line.product.colorHex), Modifier.size(76.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(line.product.name, style = Fit.type.titleMedium, color = Fit.colors.text)
                        line.option?.let { Text(it, style = Fit.type.bodySmall, color = Fit.colors.textMuted) }
                        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(rupees(line.total), Modifier.weight(1f), style = Fit.type.titleLarge, color = Fit.colors.text)
                            Stepper("${line.quantity}", "quantity of ${line.product.name}", { vm.quantity(line, line.quantity + it) }, canIncrease = line.quantity < 10, valueWidth = 32.dp)
                        }
                    }
                }
            }
        }
        item(key = "bill") { Bill(cart) }
    }
}

@Composable
private fun Bill(cart: Cart) {
    GlassCard(Modifier.padding(top = Space.s), spacing = Space.s) {
        BillLine("Items (${cart.count})", rupees(cart.subtotal + cart.savings))
        if (cart.savings > 0) BillLine("Discount", rupees(-cart.savings), Fit.colors.positive)
        BillLine("Delivery", if (cart.delivery == 0) "Free" else rupees(cart.delivery))
        Hairline(Modifier.padding(vertical = 4.dp))
        Row {
            Text("Total", Modifier.weight(1f), style = Fit.type.titleLarge, color = Fit.colors.text)
            Text(rupees(cart.total), style = Fit.type.titleLarge, color = Fit.colors.text)
        }
    }
}

@Composable
private fun BillLine(label: String, value: String, color: Color = Fit.colors.text) {
    Row {
        Text(label, Modifier.weight(1f), style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
        Text(value, style = Fit.type.titleSmall, color = color)
    }
}

@Composable
fun CheckoutScreen(go: Navigator, vm: CheckoutViewModel = hiltViewModel()) {
    val cart by vm.cart.collectAsStateWithLifecycle()
    val s by vm.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }
    LaunchedEffect(s.placed) { s.placed?.let { go.orderPlaced(it.id) } }
    FitScreen(
        Pillar.Store,
        "Checkout",
        onBack = go::back,
        bottomAction = {
            GlassButton(if (s.placing) "Placing your order" else "Place order", vm::place, Modifier.weight(1f), enabled = !s.placing, trailing = if (s.placing) null else rupees(cart.total))
        },
        overlay = {
            GlassSheet(editing, "Delivery address", { editing = false }) {
                AddressForm(s.address) { vm.address(it); editing = false }
            }
        },
    ) {
        item { SectionHeader("Deliver to", action = "Change", onAction = { editing = true }) }
        item {
            GlassCard {
                ListRow(s.address.name, detail = "${s.address.line}, ${s.address.city} ${s.address.pincode}", leading = { IconBadge(FitIcons.MapPin, Fit.accent) })
                Text("Phone ${s.address.phone}", style = Fit.type.bodySmall, color = Fit.colors.textMuted)
            }
        }
        item { SectionHeader("Pay with") }
        items(PaymentMethod.entries, key = { it.name }) { method ->
            val on = s.payment == method
            GlassCard(onClick = { vm.payment(method) }, tint = if (on) Fit.accent.copy(alpha = 0.18f) else Color.Transparent) {
                ListRow(
                    method.label, detail = method.detail,
                    leading = { IconBadge(when (method) { PaymentMethod.Upi -> FitIcons.Wallet; PaymentMethod.Card -> FitIcons.Card; PaymentMethod.Cash -> FitIcons.Banknote }, Fit.accent) },
                    trailing = { if (on) Icon(FitIcons.Check, "Selected", Modifier.size(22.dp), tint = Fit.accent) },
                )
            }
        }
        item { SectionHeader("Your order") }
        item { Bill(cart) }
        item { SampleNote("Practice checkout. No money is taken and nothing ships.") }
    }
}

@Composable
private fun AddressForm(start: Address, onSave: (Address) -> Unit) {
    var a by remember { mutableStateOf(start) }
    var tried by remember { mutableStateOf(false) }
    val next = KeyboardOptions(imeAction = ImeAction.Next)
    val digits = a.phone.filter { it.isDigit() }
    val phoneOk = digits.length in 10..12
    val pinOk = a.pincode.length == 6
    fun need(ok: Boolean, message: String) = if (tried && !ok) message else null
    GlassField(a.name, { a = a.copy(name = it) }, "Name", error = need(a.name.isNotBlank(), "Add the name for the parcel"), keyboard = next)
    GlassField(a.phone, { v -> a = a.copy(phone = v.filter { it.isDigit() || it == ' ' || it == '+' }) }, "Phone", error = need(phoneOk, "Use a 10-digit mobile number"), keyboard = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next))
    GlassField(a.line, { a = a.copy(line = it) }, "Address", error = need(a.line.isNotBlank(), "Add your flat, building and street"), keyboard = next)
    Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
        GlassField(a.city, { a = a.copy(city = it) }, "City", Modifier.weight(1f), error = need(a.city.isNotBlank(), "Add your city"), keyboard = next)
        GlassField(a.pincode, { v -> a = a.copy(pincode = v.filter { it.isDigit() }.take(6)) }, "PIN code", Modifier.weight(1f), error = need(pinOk, "PIN codes have 6 digits"), keyboard = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done))
    }
    GlassButton("Save address", {
        tried = true
        if (a.name.isNotBlank() && phoneOk && a.line.isNotBlank() && a.city.isNotBlank() && pinOk) onSave(a)
    }, Modifier.fillMaxWidth())
}
