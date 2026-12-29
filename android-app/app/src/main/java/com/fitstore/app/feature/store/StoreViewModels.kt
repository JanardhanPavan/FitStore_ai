package com.fitstore.app.feature.store

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitstore.app.core.data.AccountRepository
import com.fitstore.app.core.data.CartRepository
import com.fitstore.app.core.data.CatalogRepository
import com.fitstore.app.core.data.FoodRepository
import com.fitstore.app.core.data.OrderRepository
import com.fitstore.app.core.data.RunRepository
import com.fitstore.app.core.data.WorkoutRepository
import com.fitstore.app.core.domain.Suggestion
import com.fitstore.app.core.domain.WeeklyReportBuilder
import com.fitstore.app.core.model.Address
import com.fitstore.app.core.model.Cart
import com.fitstore.app.core.model.CartLine
import com.fitstore.app.core.model.Category
import com.fitstore.app.core.model.Order
import com.fitstore.app.core.model.PaymentMethod
import com.fitstore.app.core.model.Product
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Works out this week's picks, with reasons, from training and food. */
class SuggestionSource @Inject constructor(
    private val account: AccountRepository,
    private val workouts: WorkoutRepository,
    private val runs: RunRepository,
    private val food: FoodRepository,
) {
    fun forCatalog(catalog: List<Product>) = combine(account.profile, workouts.history, runs.history, food.days) { p, w, r, f ->
        WeeklyReportBuilder.build(LocalDate.now(), p, w, r, f, catalog).suggestions
    }
}

enum class SortBy(val label: String) { Popular("Most popular"), LowPrice("Price, low to high"), HighPrice("Price, high to low"), Rating("Best rated") }

data class Filters(val query: String = "", val category: Category? = null, val sort: SortBy = SortBy.Popular)

data class StoreState(val filters: Filters = Filters(), val loading: Boolean = true, val failed: Boolean = false, val shown: List<Product> = emptyList(), val picks: List<Suggestion> = emptyList(), val cartCount: Int = 0)

@HiltViewModel
class StoreViewModel @Inject constructor(private val catalog: CatalogRepository, private val suggestions: SuggestionSource, private val cart: CartRepository) : ViewModel() {
    private sealed interface Load {
        data object Busy : Load
        data object Failed : Load
        data class Done(val products: List<Product>) : Load
    }

    private val filters = MutableStateFlow(Filters())
    private val load = MutableStateFlow<Load>(Load.Busy)
    private val picks = MutableStateFlow(emptyList<Suggestion>())

    val state: StateFlow<StoreState> = combine(filters, load, picks, cart.cart) { f, l, p, c ->
        StoreState(f, l is Load.Busy, l is Load.Failed, (l as? Load.Done)?.products.orEmpty().matching(f), p, c.count)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StoreState())

    init {
        refresh()
    }

    fun refresh() {
        load.value = Load.Busy
        viewModelScope.launch {
            val result = runCatching { catalog.products() }
            load.value = result.fold({ Load.Done(it) }, { Load.Failed })
            result.getOrNull()?.let { list -> suggestions.forCatalog(list).collect { picks.value = it } }
        }
    }

    fun search(q: String) = filters.update { it.copy(query = q) }
    fun category(c: Category?) = filters.update { it.copy(category = c) }
    fun sort(s: SortBy) = filters.update { it.copy(sort = s) }
    fun reset() {
        filters.value = Filters()
    }
}

fun List<Product>.matching(f: Filters): List<Product> {
    val q = f.query.trim()
    val found = filter { p ->
        (f.category == null || p.category == f.category) &&
            (q.isEmpty() || listOf(p.name, p.tagline, p.category.label).any { it.contains(q, ignoreCase = true) })
    }
    return when (f.sort) {
        SortBy.Popular -> found.sortedByDescending { it.ratings }
        SortBy.LowPrice -> found.sortedBy { it.price }
        SortBy.HighPrice -> found.sortedByDescending { it.price }
        SortBy.Rating -> found.sortedByDescending { it.rating }
    }
}

data class ProductState(val product: Product? = null, val missing: Boolean = false, val option: String? = null, val quantity: Int = 1, val pick: Suggestion? = null, val added: Boolean = false)

@HiltViewModel
class ProductViewModel @Inject constructor(handle: SavedStateHandle, catalog: CatalogRepository, suggestions: SuggestionSource, private val cart: CartRepository) : ViewModel() {
    private val id = handle.get<String>("id")?.toLongOrNull() ?: -1L
    val state = MutableStateFlow(ProductState())
    val cartCount: StateFlow<Int> = cart.cart.map { it.count }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), cart.cart.value.count)

    init {
        viewModelScope.launch {
            val p = catalog.product(id)
            state.update { it.copy(product = p, missing = p == null, option = p?.options?.firstOrNull()) }
            suggestions.forCatalog(catalog.products()).collect { list -> state.update { it.copy(pick = list.find { s -> s.product.id == id }) } }
        }
    }

    fun option(o: String) = state.update { it.copy(option = o, added = false) }
    fun quantity(step: Int) = state.update { it.copy(quantity = (it.quantity + step).coerceIn(1, 10), added = false) }
    fun add() {
        val s = state.value
        cart.add(s.product ?: return, s.option, s.quantity)
        state.update { it.copy(added = true) }
    }
}

@HiltViewModel
class CartViewModel @Inject constructor(private val repo: CartRepository) : ViewModel() {
    val cart: StateFlow<Cart> = repo.cart
    val removed = MutableStateFlow<CartLine?>(null)

    fun quantity(line: CartLine, quantity: Int) {
        if (quantity <= 0) removed.value = line
        repo.setQuantity(line.key, quantity)
    }

    fun undo() {
        removed.value?.let { repo.add(it.product, it.option, it.quantity) }
        removed.value = null
    }
}

data class CheckoutState(val address: Address, val payment: PaymentMethod = PaymentMethod.Upi, val placing: Boolean = false, val placed: Order? = null)

@HiltViewModel
class CheckoutViewModel @Inject constructor(private val carts: CartRepository, private val orders: OrderRepository, account: AccountRepository) : ViewModel() {
    val cart: StateFlow<Cart> = carts.cart
    val state = MutableStateFlow(CheckoutState(orders.address.value.let { a -> if (a.name == "Home") a.copy(name = account.profile.value.name.ifEmpty { "Home" }) else a }))

    fun payment(p: PaymentMethod) = state.update { it.copy(payment = p) }

    fun address(a: Address) {
        orders.saveAddress(a)
        state.update { it.copy(address = a) }
    }

    fun place() {
        if (state.value.placing || cart.value.lines.isEmpty()) return
        state.update { it.copy(placing = true) }
        viewModelScope.launch {
            val order = orders.place(cart.value, state.value.address, state.value.payment)
            // Placed is set first, so the emptied cart never shows as an empty checkout.
            state.update { it.copy(placed = order) }
            carts.clear()
        }
    }
}
