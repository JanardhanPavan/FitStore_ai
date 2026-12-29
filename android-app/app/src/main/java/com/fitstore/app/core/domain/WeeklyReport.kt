package com.fitstore.app.core.domain

import androidx.compose.runtime.Immutable
import com.fitstore.app.core.model.FoodDay
import com.fitstore.app.core.model.Muscle
import com.fitstore.app.core.model.Product
import com.fitstore.app.core.model.Profile
import com.fitstore.app.core.model.RunRecord
import com.fitstore.app.core.model.WorkoutSession
import java.time.LocalDate

@Immutable
data class DayTotals(val date: LocalDate, val burned: Int, val eaten: Int, val protein: Int, val waterMl: Int, val runMeters: Int, val liftedKg: Int)

@Immutable
data class Suggestion(val product: Product, val reason: String, val evidence: String)

@Immutable
data class WeeklyReport(
    val days: List<DayTotals>,
    val workouts: Int,
    val runs: Int,
    val trainingGoal: Int,
    val avgProtein: Int,
    val proteinGoal: Int,
    val calorieGoal: Int,
    val setsByMuscle: List<Pair<Muscle, Int>>,
    val headline: String,
    val notes: List<String>,
    val suggestions: List<Suggestion>,
) {
    val burned: Int get() = days.sumOf { it.burned }
    val runMeters: Int get() = days.sumOf { it.runMeters }
    val liftedKg: Int get() = days.sumOf { it.liftedKg }
}

/** Turns seven days of training and food into a summary. Product picks follow plain rules, each with its reason. */
object WeeklyReportBuilder {

    fun build(
        today: LocalDate,
        profile: Profile,
        sessions: List<WorkoutSession>,
        runs: List<RunRecord>,
        food: List<FoodDay>,
        catalog: List<Product>,
    ): WeeklyReport {
        val dates = (6 downTo 0).map { today.minusDays(it.toLong()) }
        val weekSessions = sessions.filter { it.startedAt.toLocalDate() in dates }
        val weekRuns = runs.filter { it.date.toLocalDate() in dates }
        val targets = profile.targets
        val days = dates.map { date ->
            val s = weekSessions.filter { it.startedAt.toLocalDate() == date }
            val r = weekRuns.filter { it.date.toLocalDate() == date }
            val f = food.find { it.date == date }
            DayTotals(date, s.sumOf { it.calories } + r.sumOf { it.calories }, f?.calories ?: 0, f?.protein ?: 0, f?.waterMl ?: 0, r.sumOf { it.meters }, s.sumOf { it.volumeKg })
        }
        // Today is still in progress, so averages use finished days that have food logged.
        val logged = days.filter { it.eaten > 0 && it.date != today }
        val avgProtein = if (logged.isEmpty()) 0 else logged.map { it.protein }.average().toInt()
        val avgWater = if (logged.isEmpty()) 0 else logged.map { it.waterMl }.average().toInt()
        val sets = weekSessions.flatMap { it.setsByMuscle }.groupBy({ it.first }, { it.second }).map { it.key to it.value.sum() }.sortedByDescending { it.second }
        val active = days.count { it.burned > 0 }

        val headline = when {
            active == 0 && logged.isEmpty() -> "Your week starts with one session"
            active >= profile.trainingDays -> "You hit your training goal"
            active == 0 -> "Food is logged, movement is next"
            else -> "$active of ${profile.trainingDays} training days done"
        }
        val notes = buildList {
            if (logged.isNotEmpty()) {
                val gap = targets.protein - avgProtein
                add(if (gap > 10) "Protein averaged $avgProtein g a day, $gap g under your target." else "Protein averaged $avgProtein g a day, right around your target.")
            }
            if (sets.isNotEmpty()) {
                add("${sets.first().first.label} got the most work with ${sets.first().second} sets.")
                if (sets.none { it.first == Muscle.Legs || it.first == Muscle.Glutes }) add("No leg sets this week. One short session would balance it.")
            }
            if (weekRuns.isNotEmpty()) add("You ran ${km(weekRuns.sumOf { it.meters })} km over ${weekRuns.size} ${if (weekRuns.size == 1) "run" else "runs"}.")
        }
        return WeeklyReport(
            days, weekSessions.size, weekRuns.size, profile.trainingDays, avgProtein, targets.protein, targets.calories, sets, headline, notes,
            suggest(targets.protein, avgProtein, logged.size, targets.waterMl, avgWater, weekSessions, weekRuns, sets, catalog),
        )
    }

    private fun suggest(
        proteinGoal: Int, avgProtein: Int, loggedDays: Int, waterGoal: Int, avgWater: Int,
        sessions: List<WorkoutSession>, runs: List<RunRecord>, sets: List<Pair<Muscle, Int>>, catalog: List<Product>,
    ): List<Suggestion> {
        val byId = catalog.associateBy { it.id }
        fun pick(id: Long, reason: String, evidence: String) = byId[id]?.let { Suggestion(it, reason, evidence) }
        val runKm = runs.sumOf { it.meters } / 1000f
        return listOfNotNull(
            if (loggedDays >= 2 && proteinGoal - avgProtein > 10) {
                pick(CatalogIds.WHEY, "One scoop adds about 24 g and closes most of your protein gap.", "$avgProtein g a day against a $proteinGoal g target")
            } else null,
            if (runKm >= 8f) {
                pick(CatalogIds.SHOES, "Your distance is climbing, and cushioned shoes help on road runs.", "${km(runs.sumOf { it.meters })} km this week")
            } else null,
            if (loggedDays >= 2 && avgWater < waterGoal * 0.8) {
                pick(CatalogIds.BOTTLE, "A marked bottle makes it easier to see how much is left to drink.", "${avgWater / 100 / 10f} L a day against ${waterGoal / 100 / 10f} L")
            } else null,
            if (sessions.isNotEmpty() && (sets.find { it.first == Muscle.Back }?.second ?: 0) < 6) {
                pick(CatalogIds.BANDS, "Band rows are an easy way to add back work at home.", "${sets.find { it.first == Muscle.Back }?.second ?: 0} back sets this week")
            } else null,
            if (sessions.size >= 3) {
                pick(CatalogIds.YOGA_MAT, "You trained often this week. Ten minutes of stretching fits well after a session.", "${sessions.size} workouts this week")
            } else null,
        ).take(3)
    }
}

/** Ids the suggestion rules point at. They match the sample catalog. */
object CatalogIds {
    const val WHEY = 1L
    const val CREATINE = 2L
    const val BANDS = 4L
    const val YOGA_MAT = 5L
    const val SHOES = 6L
    const val BOTTLE = 7L
}
