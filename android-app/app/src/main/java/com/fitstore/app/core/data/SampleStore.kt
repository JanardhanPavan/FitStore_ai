package com.fitstore.app.core.data

import com.fitstore.app.core.model.Address
import com.fitstore.app.core.model.Cart
import com.fitstore.app.core.model.CartLine
import com.fitstore.app.core.model.Order
import com.fitstore.app.core.model.OrderStage
import com.fitstore.app.core.model.PaymentMethod
import com.fitstore.app.core.model.Product
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Singleton
class SampleCartRepository @Inject constructor() : CartRepository {
    override val cart = MutableStateFlow(Cart())

    override fun add(product: Product, option: String?, quantity: Int) = cart.update { c ->
        val line = CartLine(product, option, quantity)
        val existing = c.lines.find { it.key == line.key }
        if (existing == null) c.copy(lines = c.lines + line)
        else c.copy(lines = c.lines.map { if (it.key == line.key) it.copy(quantity = (it.quantity + quantity).coerceAtMost(MAX_PER_LINE)) else it })
    }

    override fun setQuantity(key: String, quantity: Int) = cart.update { c ->
        c.copy(lines = if (quantity <= 0) c.lines.filterNot { it.key == key } else c.lines.map { if (it.key == key) it.copy(quantity = quantity.coerceAtMost(MAX_PER_LINE)) else it })
    }

    override fun clear() {
        cart.value = Cart()
    }

    companion object {
        const val MAX_PER_LINE = 10
    }
}

/** Orders move through their stages on a short timer, so the tracking screen can be seen working. */
@Singleton
class SampleOrderRepository @Inject constructor(@param:AppScope private val scope: CoroutineScope) : OrderRepository {
    override val address = MutableStateFlow(Address("Home", "98765 43210", "Flat 402, Lake View Apartments, Road No. 12", "Hyderabad", "500034"))
    private var nextNumber = 20418

    private fun past(id: String, daysAgo: Long, vararg lines: CartLine): Order {
        val placed = LocalDateTime.now().minusDays(daysAgo).withHour(18).withMinute(24)
        val total = Cart(lines.toList()).total
        return Order(
            id, lines.toList(), total, address.value, PaymentMethod.Upi, placed, OrderStage.Delivered,
            OrderStage.entries.associateWith { placed.plusHours(it.ordinal * 15L) }, placed.plusDays(3).toLocalDate(), 1f,
        )
    }

    override val orders = MutableStateFlow(
        listOf(
            past("FS-20391", 9, CartLine(SampleProducts[3], null, 1), CartLine(SampleProducts[6], null, 1)),
            past("FS-20274", 27, CartLine(SampleProducts[1], "100 g", 1)),
        ),
    )

    override fun saveAddress(address: Address) {
        this.address.value = address
    }

    override suspend fun place(cart: Cart, address: Address, payment: PaymentMethod): Order {
        delay(900)
        val now = LocalDateTime.now()
        val order = Order(
            "FS-${nextNumber++}", cart.lines, cart.total, address, payment, now, OrderStage.Placed,
            mapOf(OrderStage.Placed to now), LocalDate.now().plusDays(3),
        )
        orders.update { listOf(order) + it }
        scope.launch { progress(order.id) }
        return order
    }

    private suspend fun progress(id: String) {
        for (stage in OrderStage.entries.drop(1)) {
            if (stage == OrderStage.Delivered) {
                for (step in 1..40) {
                    delay(700)
                    change(id) { it.copy(courierProgress = step / 40f) }
                }
            } else {
                delay(STAGE_MS)
            }
            if (orders.value.find { it.id == id }?.cancelled != false) return
            change(id) { it.copy(stage = stage, stageTimes = it.stageTimes + (stage to LocalDateTime.now())) }
        }
    }

    private fun change(id: String, block: (Order) -> Order) = orders.update { all -> all.map { if (it.id == id && !it.cancelled) block(it) else it } }

    override fun cancel(id: String) = change(id) { if (it.canCancel) it.copy(cancelled = true) else it }

    private companion object {
        const val STAGE_MS = 12_000L
    }
}
