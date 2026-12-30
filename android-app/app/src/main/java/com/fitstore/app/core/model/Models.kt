package com.fitstore.app.core.model

import androidx.compose.runtime.Immutable
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.ceil

// People ------------------------------------------------------------------------------------------

enum class Goal(val label: String, val detail: String) {
    BuildMuscle("Build muscle", "Progressive strength work and enough protein"),
    LoseFat("Lose fat", "A small calorie gap with steady training"),
    GetFitter("Get fitter", "Stamina first, with strength twice a week"),
    StayActive("Stay active", "Simple movement you can keep up"),
}

enum class Diet(val label: String) { Vegetarian("Vegetarian"), Eggs("Eggs, no meat"), Vegan("Vegan"), Everything("I eat everything") }

@Immutable
data class Profile(
    val name: String = "",
    val email: String = "",
    val goal: Goal = Goal.BuildMuscle,
    val diet: Diet = Diet.Everything,
    val weightKg: Int = 70,
    val heightCm: Int = 172,
    val trainingDays: Int = 4,
    /** How height is shown. It is always kept in centimetres. */
    val heightInFeet: Boolean = true,
    /** The weight they chose to aim for. Until they choose, [goalKg] suggests one. */
    val targetKg: Int? = null,
    /** Their weight when the target was set, so progress has a beginning. */
    val startKg: Int? = null,
) {
    val initials: String
        get() = name.trim().split(" ").filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "FS" }
    val firstName: String get() = name.trim().substringBefore(" ")
    /** No target goes below a healthy weight for the height (BMI 18.5). */
    val lowestTargetKg: Int get() = ceil(18.5f * heightCm * heightCm / 10_000).toInt().coerceAtLeast(35)
    val goalKg: Int
        get() {
            // Far above a healthy weight, a tenth less is a first step that can be reached.
            val highest = maxOf((24.9f * heightCm * heightCm / 10_000).toInt(), weightKg * 9 / 10, lowestTargetKg)
            val wish = when (goal) {
                Goal.BuildMuscle -> weightKg + 4
                Goal.LoseFat -> weightKg - 4
                Goal.GetFitter, Goal.StayActive -> weightKg
            }
            return targetKg?.coerceAtLeast(lowestTargetKg) ?: wish.coerceIn(lowestTargetKg, highest)
        }

    /** How much of the way from [startKg] to [goalKg] is done, 0 to 1. */
    val weightProgress: Float
        get() {
            val start = startKg ?: weightKg
            if (weightKg == goalKg) return 1f
            return if (start == goalKg) 0f else ((start - weightKg) / (start - goalKg).toFloat()).coerceIn(0f, 1f)
        }

    /** Weeks to the target at half a kilo down, or a quarter up, each week. */
    val weeksToGoal: Int get() = if (weightKg > goalKg) (weightKg - goalKg) * 2 else (goalKg - weightKg) * 4
    val targets: Targets get() = Targets.forProfile(this)
}

@Immutable
data class Targets(val calories: Int, val protein: Int, val carbs: Int, val fat: Int, val moveCalories: Int, val waterMl: Int) {
    companion object {
        /** Rough everyday estimates. They guide the sample screens and are not medical advice. */
        fun forProfile(p: Profile): Targets {
            val base = 10 * p.weightKg + 6.25 * p.heightCm - 80
            val active = base * (1.3 + 0.05 * p.trainingDays)
            val calories = when (p.goal) {
                Goal.BuildMuscle -> active + 250
                Goal.LoseFat -> active - 400
                Goal.GetFitter, Goal.StayActive -> active
            }.toInt() / 10 * 10
            val protein = (p.weightKg * if (p.goal == Goal.BuildMuscle || p.goal == Goal.LoseFat) 1.8 else 1.3).toInt()
            val fat = (calories * 0.27 / 9).toInt()
            val carbs = (calories - protein * 4 - fat * 9) / 4
            return Targets(calories, protein, carbs, fat, 350 + 50 * p.trainingDays, p.weightKg * 35 / 50 * 50)
        }
    }
}

// Store -------------------------------------------------------------------------------------------

enum class ProductShape { Tub, Dumbbell, Bands, Mat, Bottle, Shoe, Bar, Strap }

enum class Category(val label: String) { Nutrition("Nutrition"), Strength("Strength"), Mobility("Mobility"), Running("Running"), Accessories("Accessories") }

@Immutable
data class Product(
    val id: Long,
    val name: String,
    val tagline: String,
    val description: String,
    val price: Int,
    val mrp: Int,
    val category: Category,
    val shape: ProductShape,
    val colorHex: Long,
    val rating: Float,
    val ratings: Int,
    val options: List<String> = emptyList(),
    val optionLabel: String = "",
    val facts: List<Pair<String, String>> = emptyList(),
) {
    val percentOff: Int get() = if (mrp > price) (mrp - price) * 100 / mrp else 0
}

@Immutable
data class CartLine(val product: Product, val option: String?, val quantity: Int) {
    val key: String get() = "${product.id}/${option.orEmpty()}"
    val total: Int get() = product.price * quantity
}

@Immutable
data class Cart(val lines: List<CartLine> = emptyList()) {
    val count: Int get() = lines.sumOf { it.quantity }
    val subtotal: Int get() = lines.sumOf { it.total }
    val savings: Int get() = lines.sumOf { (it.product.mrp - it.product.price) * it.quantity }
    val delivery: Int get() = if (lines.isEmpty() || subtotal >= FREE_DELIVERY_FROM) 0 else DELIVERY_FEE
    val total: Int get() = subtotal + delivery

    companion object {
        const val FREE_DELIVERY_FROM = 999
        const val DELIVERY_FEE = 79
    }
}

@Immutable
data class Address(val name: String, val phone: String, val line: String, val city: String, val pincode: String)

enum class PaymentMethod(val label: String, val detail: String) {
    Upi("UPI", "Pay from any UPI app"),
    Card("Debit or credit card", "Visa, Mastercard, RuPay"),
    Cash("Cash on delivery", "Pay when it arrives"),
}

enum class OrderStage(val label: String, val detail: String) {
    Placed("Order placed", "We have your order"),
    Packed("Packed", "Sealed and ready for pickup"),
    Shipped("Shipped", "On its way to your city"),
    OutForDelivery("Out for delivery", "The courier is close to you"),
    Delivered("Delivered", "Handed over at your door"),
}

@Immutable
data class Order(
    val id: String,
    val lines: List<CartLine>,
    val total: Int,
    val address: Address,
    val payment: PaymentMethod,
    val placedAt: LocalDateTime,
    val stage: OrderStage,
    val stageTimes: Map<OrderStage, LocalDateTime>,
    val expected: LocalDate,
    val courierProgress: Float = 0f,
    val cancelled: Boolean = false,
) {
    val isActive: Boolean get() = !cancelled && stage != OrderStage.Delivered
    val canCancel: Boolean get() = !cancelled && stage < OrderStage.Shipped
    val itemCount: Int get() = lines.sumOf { it.quantity }
}

// Training ----------------------------------------------------------------------------------------

enum class Muscle(val label: String) { Chest("Chest"), Back("Back"), Shoulders("Shoulders"), Biceps("Biceps"), Triceps("Triceps"), Legs("Legs"), Glutes("Glutes"), Core("Core") }

enum class Equipment(val label: String) { None("No equipment"), Dumbbells("Dumbbells"), Barbell("Barbell"), Bands("Bands"), Bar("Pull-up bar") }

enum class Motion { Squat, PushUp, Lunge, Curl, Plank, Press, FloorPress, Row, Deadlift, PullUp, Bridge, Raise, Extension, Crunch }

@Immutable
data class Exercise(
    val id: String,
    val name: String,
    val muscle: Muscle,
    val also: List<Muscle>,
    val equipment: Equipment,
    val motion: Motion,
    val steps: List<String>,
    val met: Float,
    val coached: Boolean = false,
    val timed: Boolean = false,
)

@Immutable
data class PlannedExercise(val exercise: Exercise, val sets: Int, val reps: Int, val weightKg: Float)

@Immutable
data class WorkoutPlan(val id: String, val name: String, val focus: String, val minutes: Int, val exercises: List<PlannedExercise>) {
    val totalSets: Int get() = exercises.sumOf { it.sets }
}

@Immutable
data class SetEntry(val reps: Int, val weightKg: Float, val done: Boolean = false)

@Immutable
data class SessionExercise(val exercise: Exercise, val sets: List<SetEntry>)

@Immutable
data class WorkoutSession(
    val id: Long,
    val name: String,
    val startedAt: LocalDateTime,
    val seconds: Int,
    val exercises: List<SessionExercise>,
    val bodyWeightKg: Int,
) {
    private val finished: List<Pair<Exercise, SetEntry>>
        get() = exercises.flatMap { e -> e.sets.filter { it.done }.map { e.exercise to it } }
    val setsDone: Int get() = finished.size
    val setsTotal: Int get() = exercises.sumOf { it.sets.size }
    val reps: Int get() = finished.filterNot { it.first.timed }.sumOf { it.second.reps }
    val volumeKg: Int get() = finished.filterNot { it.first.timed }.sumOf { (it.second.reps * it.second.weightKg).toDouble() }.toInt()

    /** MET x body weight x hours. An estimate, and the app says so wherever it shows this. */
    val calories: Int
        get() {
            val met = finished.map { it.first.met }.ifEmpty { return 0 }.average()
            return (met * bodyWeightKg * seconds / 3600.0).toInt()
        }
    val setsByMuscle: List<Pair<Muscle, Int>>
        get() = finished.groupingBy { it.first.muscle }.eachCount().toList().sortedByDescending { it.second }
}

// Food --------------------------------------------------------------------------------------------

enum class Meal(val label: String) { Breakfast("Breakfast"), Lunch("Lunch"), Snack("Snack"), Dinner("Dinner") }

@Immutable
data class FoodItem(val id: String, val name: String, val serving: String, val calories: Int, val protein: Float, val carbs: Float, val fat: Float)

@Immutable
data class FoodEntry(val id: Long, val food: FoodItem, val servings: Float, val meal: Meal) {
    val calories: Int get() = (food.calories * servings).toInt()
    val protein: Float get() = food.protein * servings
    val carbs: Float get() = food.carbs * servings
    val fat: Float get() = food.fat * servings
}

@Immutable
data class FoodDay(val date: LocalDate, val entries: List<FoodEntry> = emptyList(), val waterMl: Int = 0) {
    val calories: Int get() = entries.sumOf { it.calories }
    val protein: Int get() = entries.sumOf { it.protein.toDouble() }.toInt()
    val carbs: Int get() = entries.sumOf { it.carbs.toDouble() }.toInt()
    val fat: Int get() = entries.sumOf { it.fat.toDouble() }.toInt()
}

// Running -----------------------------------------------------------------------------------------

/** A spot on the drawn map, each axis from 0 to 1. */
@Immutable
data class MapPoint(val x: Float, val y: Float)

/** A spot on the real map, in degrees. */
@Immutable
data class GeoPoint(val lat: Double, val lon: Double)

/** A spot with a name, such as a search result. */
@Immutable
data class Place(val name: String, val detail: String, val at: GeoPoint)

/** One reading of where the phone is. [accuracyM] is how far off it can be. */
@Immutable
data class Fix(val at: GeoPoint, val accuracyM: Float, val timeMs: Long)

/** A walking route. [direct] is a straight line, used when no route could be fetched. */
@Immutable
data class WalkRoute(val path: List<GeoPoint>, val meters: Int, val direct: Boolean = false)

@Immutable
data class Friend(val id: String, val name: String, val initials: String, val colorHex: Long, val paceSecPerKm: Int, val online: Boolean)

/** A run someone planned. [end] is null when only a distance was set, and [startsAt] is null for any time. */
/** What the person does on a route. Rides show speed instead of pace. Calories per kg per km are rough averages. */
enum class Sport(val label: String, val verb: String, val kcalPerKgKm: Float, val showsSpeed: Boolean) {
    Run("Run", "run", 1.0f, false),
    Walk("Walk", "walk", 0.55f, false),
    Ride("Ride", "ride", 0.3f, true),
}

@Immutable
data class RunPlan(
    val id: Long,
    val title: String,
    val start: Place,
    val end: Place?,
    val path: List<GeoPoint>,
    val goalMeters: Int,
    val startsAt: LocalDateTime?,
    val invited: List<Friend> = emptyList(),
    val sport: Sport = Sport.Run,
    /** Places to pass on the way from [start] to [end], in order. */
    val stops: List<Place> = emptyList(),
)

@Immutable
data class RunRecord(val id: Long, val title: String, val date: LocalDateTime, val meters: Int, val seconds: Int, val avgHeartRate: Int?, val splits: List<Int>, val calories: Int, val track: List<GeoPoint> = emptyList(), val withFriends: List<Friend> = emptyList(), val sport: Sport = Sport.Run) {
    val paceSecPerKm: Int get() = if (meters < 10) 0 else (seconds * 1000L / meters).toInt()
}

enum class RunPhase { Idle, Running, Paused }

@Immutable
data class LiveRun(
    val phase: RunPhase = RunPhase.Idle,
    val sport: Sport = Sport.Run,
    val title: String = "",
    /** The planned route, or empty for a run without a plan. */
    val path: List<GeoPoint> = emptyList(),
    /** The planned stops, and how many of them the person has been to. */
    val stops: List<Place> = emptyList(),
    val stopsReached: Int = 0,
    val goalMeters: Int? = null,
    /** Where the person has really been. */
    val track: List<GeoPoint> = emptyList(),
    val here: Fix? = null,
    val meters: Float = 0f,
    val seconds: Int = 0,
    val currentPace: Int = 0,
    /** From a connected watch, or null without one. */
    val heartRate: Int? = null,
    val beatSum: Int = 0,
    val beatCount: Int = 0,
    val splits: List<Int> = emptyList(),
    val friends: List<Friend> = emptyList(),
    val friendMeters: Map<String, Float> = emptyMap(),
    val sharing: Boolean = false,
) {
    val avgHeartRate: Int? get() = if (beatCount == 0) null else beatSum / beatCount
    val avgPace: Int get() = if (meters < 10f) 0 else (seconds * 1000 / meters).toInt()
    val progress: Float? get() = goalMeters?.let { if (it <= 0) null else (meters / it).coerceIn(0f, 1f) }
}

// Watch and health --------------------------------------------------------------------------------

enum class DeviceKind(val label: String) { Watch("Watch"), Band("Fitness band"), Strap("Chest strap"), Other("Heart rate device") }

/**
 * A device found over Bluetooth. [battery] is known once it is connected, if the device tells it. [live] is true when it
 * says it shares heart rate, [paired] when it is already paired with or connected to this phone, and [signal] is its
 * strength in dBm when it was heard nearby.
 */
@Immutable
data class Wearable(
    val id: String,
    val name: String,
    val kind: DeviceKind,
    val battery: Int? = null,
    val live: Boolean = true,
    val paired: Boolean = false,
    val signal: Int? = null,
)

enum class WearableProblem { NoBluetooth, BluetoothOff, NotAllowed, LocationOff, CouldNotSearch, CouldNotConnect, NoHeartRate }

sealed interface WearableState {
    data class None(val problem: WearableProblem? = null) : WearableState
    data class Scanning(val devices: List<Wearable> = emptyList()) : WearableState
    data class Found(val devices: List<Wearable>) : WearableState
    /** [again] is true while looking for a device that went out of reach. */
    data class Connecting(val device: Wearable, val again: Boolean = false) : WearableState
    data class Connected(val device: Wearable) : WearableState
}

/** One heart rate reading. [at] is the time in milliseconds, so two equal readings in a row still count as two. */
@Immutable
data class Beat(val bpm: Int, val at: Long)

enum class HealthData(val label: String, val detail: String) {
    Steps("Steps", "Fills your daily movement"),
    HeartRate("Heart rate", "Your latest and resting heart rate"),
    Sleep("Sleep", "How long you slept last night"),
    Exercise("Exercise", "Workouts recorded on your watch"),
}

enum class HealthLink { Checking, NotSupported, NeedsInstall, Ready }

@Immutable
data class HealthAccess(val link: HealthLink = HealthLink.Checking, val allowed: Set<HealthData> = emptySet())

@Immutable
data class WatchWorkout(val id: String, val name: String, val startedAt: LocalDateTime, val minutes: Int, val source: String)

/** What the person's own watch and health apps say about today. Null means nothing was shared or recorded. */
@Immutable
data class DayHealth(
    val steps: Int? = null,
    val restingHeartRate: Int? = null,
    val sleepMinutes: Int? = null,
    val latestHeartRate: Int? = null,
    val latestHeartRateAt: LocalDateTime? = null,
    val workouts: List<WatchWorkout> = emptyList(),
    /** The day these values belong to. */
    val date: LocalDate = LocalDate.now(),
) {
    /** True when no app has written anything yet. Zero steps alone don't count as data. */
    val isEmpty: Boolean get() = copy(steps = steps?.takeIf { it > 0 }) == DayHealth(date = date)

    /** The same values seen on [day]. A new day starts at 0 steps and without last night's sleep, until new data comes in. */
    fun on(day: LocalDate): DayHealth = if (date == day) this else copy(steps = steps?.let { 0 }, sleepMinutes = null, date = day)
}
