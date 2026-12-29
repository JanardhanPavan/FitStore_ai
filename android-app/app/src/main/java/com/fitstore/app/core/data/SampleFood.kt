package com.fitstore.app.core.data

import com.fitstore.app.core.model.FoodDay
import com.fitstore.app.core.model.FoodEntry
import com.fitstore.app.core.model.FoodItem
import com.fitstore.app.core.model.Meal
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Typical values for home-style servings. */
val SampleFoods: List<FoodItem> = listOf(
    FoodItem("idli", "Idli with sambar", "3 idli, 1 bowl", 290, 10f, 56f, 3f),
    FoodItem("dosa", "Masala dosa", "1 dosa", 330, 7f, 52f, 11f),
    FoodItem("poha", "Poha", "1 plate", 270, 6f, 46f, 7f),
    FoodItem("oats", "Oats with milk and banana", "1 bowl", 340, 13f, 56f, 8f),
    FoodItem("eggs", "Boiled eggs", "2 eggs", 156, 13f, 1f, 11f),
    FoodItem("roti", "Roti", "1 piece", 110, 3f, 20f, 2f),
    FoodItem("rice", "Steamed rice", "1 cup", 205, 4f, 45f, 0.4f),
    FoodItem("dal", "Dal tadka", "1 bowl", 190, 10f, 26f, 5f),
    FoodItem("chicken", "Grilled chicken", "150 g", 248, 46f, 0f, 5f),
    FoodItem("chickencurry", "Chicken curry", "1 bowl", 310, 28f, 9f, 18f),
    FoodItem("biryani", "Chicken biryani", "1 plate", 560, 29f, 66f, 19f),
    FoodItem("paneer", "Paneer bhurji", "1 bowl", 320, 19f, 8f, 24f),
    FoodItem("rajma", "Rajma", "1 bowl", 230, 13f, 36f, 4f),
    FoodItem("curd", "Curd", "1 cup", 100, 6f, 8f, 5f),
    FoodItem("sprouts", "Sprouts salad", "1 bowl", 140, 10f, 24f, 1f),
    FoodItem("banana", "Banana", "1 medium", 105, 1.3f, 27f, 0.4f),
    FoodItem("almonds", "Almonds", "20 pieces", 140, 5f, 5f, 12f),
    FoodItem("whey", "Whey protein shake", "1 scoop in water", 120, 24f, 3f, 1.5f),
    FoodItem("chai", "Chai with sugar", "1 cup", 90, 2f, 13f, 3f),
    FoodItem("tofu", "Tofu stir-fry", "1 bowl", 240, 18f, 14f, 13f),
)

@Singleton
class SampleFoodRepository @Inject constructor() : FoodRepository {
    private val ids = AtomicLong(1)
    private var removed: FoodEntry? = null

    private fun entry(id: String, servings: Float, meal: Meal) = FoodEntry(ids.getAndIncrement(), SampleFoods.first { it.id == id }, servings, meal)

    private fun sampleWeek(): List<FoodDay> {
        val today = LocalDate.now()
        fun day(ago: Long, water: Int, vararg e: FoodEntry) = FoodDay(today.minusDays(ago), e.toList(), water)
        return listOf(
            day(6, 1500, entry("poha", 1f, Meal.Breakfast), entry("rice", 1.5f, Meal.Lunch), entry("dal", 1f, Meal.Lunch), entry("banana", 1f, Meal.Snack), entry("roti", 3f, Meal.Dinner), entry("chickencurry", 1f, Meal.Dinner), entry("curd", 1f, Meal.Dinner)),
            day(5, 1750, entry("idli", 1f, Meal.Breakfast), entry("biryani", 1f, Meal.Lunch), entry("chai", 1f, Meal.Snack), entry("almonds", 1f, Meal.Snack), entry("roti", 3f, Meal.Dinner), entry("paneer", 1f, Meal.Dinner)),
            day(4, 1250, entry("eggs", 1.5f, Meal.Breakfast), entry("oats", 1f, Meal.Breakfast), entry("rice", 1f, Meal.Lunch), entry("rajma", 1f, Meal.Lunch), entry("banana", 1f, Meal.Snack), entry("chicken", 1f, Meal.Dinner), entry("roti", 2f, Meal.Dinner)),
            day(3, 2000, entry("dosa", 1f, Meal.Breakfast), entry("rice", 1.5f, Meal.Lunch), entry("chickencurry", 1f, Meal.Lunch), entry("sprouts", 1f, Meal.Snack), entry("roti", 3f, Meal.Dinner), entry("dal", 1f, Meal.Dinner)),
            day(2, 1500, entry("oats", 1f, Meal.Breakfast), entry("biryani", 1f, Meal.Lunch), entry("curd", 1f, Meal.Lunch), entry("chai", 2f, Meal.Snack), entry("roti", 2f, Meal.Dinner), entry("paneer", 1f, Meal.Dinner)),
            day(1, 1750, entry("eggs", 1f, Meal.Breakfast), entry("poha", 1f, Meal.Breakfast), entry("rice", 1f, Meal.Lunch), entry("dal", 1f, Meal.Lunch), entry("almonds", 1f, Meal.Snack), entry("chicken", 1f, Meal.Dinner), entry("roti", 2f, Meal.Dinner)),
            day(0, 1000, entry("eggs", 1f, Meal.Breakfast), entry("oats", 1f, Meal.Breakfast), entry("rice", 1f, Meal.Lunch), entry("chickencurry", 1f, Meal.Lunch)),
        )
    }

    override val days = MutableStateFlow(sampleWeek())

    override suspend fun search(query: String): List<FoodItem> {
        val q = query.trim()
        if (q.isEmpty()) return SampleFoods.take(8)
        delay(120)
        return SampleFoods.filter { it.name.contains(q, ignoreCase = true) }
    }

    override suspend fun recognise(): List<FoodItem> {
        delay(1400)
        return listOf("rice", "dal", "curd").map { id -> SampleFoods.first { it.id == id } }
    }

    private fun change(block: (FoodDay) -> FoodDay) = days.update { all ->
        val today = LocalDate.now()
        if (all.any { it.date == today }) all.map { if (it.date == today) block(it) else it } else all + block(FoodDay(today))
    }

    override fun add(food: FoodItem, servings: Float, meal: Meal) =
        change { it.copy(entries = it.entries + FoodEntry(ids.getAndIncrement(), food, servings, meal)) }

    override fun remove(entryId: Long) = change { day ->
        removed = day.entries.find { it.id == entryId } ?: removed
        day.copy(entries = day.entries.filterNot { it.id == entryId })
    }

    override fun undoRemove() {
        val entry = removed ?: return
        removed = null
        change { it.copy(entries = (it.entries + entry).sortedBy { e -> e.id }) }
    }

    override fun addWater(ml: Int) = change { it.copy(waterMl = (it.waterMl + ml).coerceIn(0, 8000)) }
}
