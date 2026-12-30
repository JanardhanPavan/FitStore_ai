package com.fitstore.app.core.data

import com.fitstore.app.core.model.FoodDay
import com.fitstore.app.core.model.FoodEntry
import com.fitstore.app.core.model.FoodItem
import com.fitstore.app.core.model.Meal
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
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

/** What the person eats and drinks. It starts empty each new day and is kept in a file on this phone. */
@Singleton
class LocalFoodRepository @Inject constructor(
    @ApplicationContext context: Context,
    @AppScope scope: CoroutineScope,
    account: AccountRepository,
) : FoodRepository {
    private val file = JsonFile(context, "food.json", scope)
    private val ids = AtomicLong(System.currentTimeMillis())
    private var removed: FoodEntry? = null

    override val days = MutableStateFlow(file.read()?.let { runCatching { FoodFile.read(it) }.getOrNull() }.orEmpty())

    init {
        scope.launch {
            account.step.collect { step ->
                if (step == AuthStep.SignedOut && days.value.isNotEmpty()) {
                    days.value = emptyList()
                    save()
                }
            }
        }
    }

    private fun save() = file.write(FoodFile.write(days.value))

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

    private fun change(block: (FoodDay) -> FoodDay) {
        days.update { all ->
            val today = LocalDate.now()
            // Two months is plenty for the reports.
            val kept = all.filter { it.date > today.minusDays(60) }
            if (kept.any { it.date == today }) kept.map { if (it.date == today) block(it) else it } else kept + block(FoodDay(today))
        }
        save()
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

/** The saved format. Each food is kept whole, so foods added later still load. */
object FoodFile {
    fun write(days: List<FoodDay>): String = JSONObject().put("version", 1).put("days", JSONArray(days.map { d ->
        JSONObject().put("date", d.date.toString()).put("water", d.waterMl).put("entries", JSONArray(d.entries.map { e ->
            val f = e.food
            JSONObject().put("id", e.id).put("servings", e.servings.toDouble()).put("meal", e.meal.name)
                .put("food", JSONObject().put("id", f.id).put("name", f.name).put("serving", f.serving).put("kcal", f.calories)
                    .put("protein", f.protein.toDouble()).put("carbs", f.carbs.toDouble()).put("fat", f.fat.toDouble()))
        }))
    })).toString()

    fun read(text: String): List<FoodDay> {
        val days = JSONObject(text).getJSONArray("days")
        return List(days.length()) { days.getJSONObject(it) }.map { d ->
            val entries = d.getJSONArray("entries")
            FoodDay(LocalDate.parse(d.getString("date")), List(entries.length()) { entries.getJSONObject(it) }.map { e ->
                val f = e.getJSONObject("food")
                FoodEntry(
                    e.getLong("id"),
                    FoodItem(f.getString("id"), f.getString("name"), f.getString("serving"), f.getInt("kcal"), f.getDouble("protein").toFloat(), f.getDouble("carbs").toFloat(), f.getDouble("fat").toFloat()),
                    e.getDouble("servings").toFloat(), Meal.valueOf(e.getString("meal")),
                )
            }, d.getInt("water"))
        }
    }
}
