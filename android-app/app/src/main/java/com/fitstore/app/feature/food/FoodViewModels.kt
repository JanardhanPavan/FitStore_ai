package com.fitstore.app.feature.food

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitstore.app.core.data.AccountRepository
import com.fitstore.app.core.data.FoodRepository
import com.fitstore.app.core.data.on
import com.fitstore.app.core.domain.today
import com.fitstore.app.core.model.FoodDay
import com.fitstore.app.core.model.FoodEntry
import com.fitstore.app.core.model.FoodItem
import com.fitstore.app.core.model.Meal
import com.fitstore.app.core.model.Targets
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

fun mealFor(time: LocalTime): Meal = when (time.hour) {
    in 4..10 -> Meal.Breakfast
    in 11..15 -> Meal.Lunch
    in 16..18 -> Meal.Snack
    else -> Meal.Dinner
}

data class FoodState(val date: LocalDate, val day: FoodDay, val week: List<FoodDay>, val targets: Targets, val removed: FoodEntry? = null) {
    val isToday: Boolean get() = date == week.last().date
}

@HiltViewModel
class FoodViewModel @Inject constructor(account: AccountRepository, private val repo: FoodRepository) : ViewModel() {
    /** An earlier day the person opened. Null follows today, also past midnight. */
    private val picked = MutableStateFlow<LocalDate?>(null)
    private val removed = MutableStateFlow<FoodEntry?>(null)

    val state: StateFlow<FoodState?> = combine(repo.days, picked, account.profile, removed, today()) { days, earlier, profile, gone, today ->
        val date = earlier ?: today
        FoodState(date, days.on(date), (6 downTo 0).map { days.on(today.minusDays(it.toLong())) }, profile.targets, gone)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun pick(date: LocalDate) {
        picked.value = date.takeIf { it != LocalDate.now() }
    }

    fun water(ml: Int) = repo.addWater(ml)

    fun remove(entry: FoodEntry) {
        removed.value = entry
        repo.remove(entry.id)
    }

    fun undo() {
        repo.undoRemove()
        removed.value = null
    }
}

data class Portion(val food: FoodItem, val servings: Float = 1f)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AddFoodViewModel @Inject constructor(private val repo: FoodRepository) : ViewModel() {
    val query = MutableStateFlow("")
    val meal = MutableStateFlow(mealFor(LocalTime.now()))
    val chosen = MutableStateFlow<Portion?>(null)
    val results: StateFlow<List<FoodItem>?> = query.mapLatest { repo.search(it) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun choose(food: FoodItem?) {
        chosen.value = food?.let { Portion(it) }
    }

    fun servings(step: Int) = chosen.update { p -> p?.copy(servings = (p.servings + step * 0.5f).coerceIn(0.5f, 10f)) }

    fun save() {
        val p = chosen.value ?: return
        repo.add(p.food, p.servings, meal.value)
        chosen.value = null
    }
}

data class ScanState(val busy: Boolean = false, val found: List<Portion> = emptyList())

@HiltViewModel
class FoodScanViewModel @Inject constructor(private val repo: FoodRepository) : ViewModel() {
    val state = MutableStateFlow(ScanState())
    val meal = MutableStateFlow(mealFor(LocalTime.now()))

    fun scan() {
        if (state.value.busy) return
        state.value = ScanState(busy = true)
        viewModelScope.launch { state.value = ScanState(found = repo.recognise().map { Portion(it) }) }
    }

    fun servings(index: Int, step: Int) = state.update { s ->
        s.copy(found = s.found.mapIndexedNotNull { i, p ->
            if (i != index) p else p.copy(servings = p.servings + step * 0.5f).takeIf { it.servings > 0f }
        })
    }

    fun save() = state.value.found.forEach { repo.add(it.food, it.servings, meal.value) }
}
