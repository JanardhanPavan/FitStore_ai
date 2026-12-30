package com.fitstore.app.core.data

import com.fitstore.app.core.designsystem.GlassQuality
import com.fitstore.app.core.domain.WeekPlan
import com.fitstore.app.core.model.Address
import com.fitstore.app.core.model.Beat
import com.fitstore.app.core.model.Cart
import com.fitstore.app.core.model.DayHealth
import com.fitstore.app.core.model.Exercise
import com.fitstore.app.core.model.FoodDay
import com.fitstore.app.core.model.FoodItem
import com.fitstore.app.core.model.Fix
import com.fitstore.app.core.model.Friend
import com.fitstore.app.core.model.GeoPoint
import com.fitstore.app.core.model.HealthAccess
import com.fitstore.app.core.model.LiveRun
import com.fitstore.app.core.model.Meal
import com.fitstore.app.core.model.Muscle
import com.fitstore.app.core.model.Order
import com.fitstore.app.core.model.PaymentMethod
import com.fitstore.app.core.model.Place
import com.fitstore.app.core.model.Product
import com.fitstore.app.core.model.Profile
import com.fitstore.app.core.model.RunPlan
import com.fitstore.app.core.model.RunRecord
import com.fitstore.app.core.model.SetEntry
import com.fitstore.app.core.model.Sport
import com.fitstore.app.core.model.WalkRoute
import com.fitstore.app.core.model.Wearable
import com.fitstore.app.core.model.WearableState
import com.fitstore.app.core.model.WorkoutPlan
import com.fitstore.app.core.model.WorkoutSession
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.StateFlow

/*
 * Screens only know these interfaces. Today sample implementations stand behind them. Connecting the
 * backend, or a phone sensor, means writing one new class and changing one line in DataModule.
 */

enum class ThemeChoice(val label: String) { Dark("Dark"), Light("Light"), System("Match phone") }

data class Settings(
    val theme: ThemeChoice = ThemeChoice.Dark,
    val glass: GlassQuality = GlassQuality.Auto,
    val voiceCues: Boolean = true,
    val orderAlerts: Boolean = true,
    val workoutReminders: Boolean = true,
    val shareRunsByDefault: Boolean = false,
)

interface SettingsRepository {
    val settings: StateFlow<Settings>
    fun update(change: (Settings) -> Settings)
}

enum class AuthStep { SignedOut, NeedsProfile, Ready }

interface AccountRepository {
    val step: StateFlow<AuthStep>
    val profile: StateFlow<Profile>
    suspend fun signIn(email: String, password: String): Result<Unit>
    suspend fun register(name: String, email: String, password: String): Result<Unit>
    fun saveProfile(profile: Profile)
    fun finishSetup()
    fun signOut()
}

interface CatalogRepository {
    suspend fun products(): List<Product>
    suspend fun product(id: Long): Product?
}

interface CartRepository {
    val cart: StateFlow<Cart>
    fun add(product: Product, option: String?, quantity: Int = 1)
    fun setQuantity(key: String, quantity: Int)
    fun clear()
}

interface OrderRepository {
    val orders: StateFlow<List<Order>>
    val address: StateFlow<Address>
    fun saveAddress(address: Address)
    suspend fun place(cart: Cart, address: Address, payment: PaymentMethod): Order
    fun cancel(id: String)
}

interface WorkoutRepository {
    val exercises: List<Exercise>
    val plans: List<WorkoutPlan>
    val history: StateFlow<List<WorkoutSession>>
    val active: StateFlow<WorkoutSession?>
    fun start(plan: WorkoutPlan)
    fun startSingle(exercise: Exercise)
    fun updateSet(exercise: Int, set: Int, entry: SetEntry)
    fun addSet(exercise: Int)
    fun finish(): WorkoutSession?
    fun discard()
    fun saveCoached(exercise: Exercise, reps: Int, seconds: Int)
    /** What the person trains on each weekday. */
    val week: StateFlow<WeekPlan>
    fun setDay(day: DayOfWeek, muscles: Set<Muscle>)
    /** The workout the week plan gives for [date], or null on a rest day or before a plan is set. */
    fun planFor(date: LocalDate): WorkoutPlan?
}

interface FoodRepository {
    val days: StateFlow<List<FoodDay>>
    suspend fun search(query: String): List<FoodItem>
    /** Food photo recognition. The sample returns a fixed guess and says so on screen. */
    suspend fun recognise(): List<FoodItem>
    fun add(food: FoodItem, servings: Float, meal: Meal)
    fun remove(entryId: Long)
    fun undoRemove()
    fun addWater(ml: Int)
}

interface RunRepository {
    val friends: List<Friend>
    val history: StateFlow<List<RunRecord>>
    val plans: StateFlow<List<RunPlan>>
    val live: StateFlow<LiveRun>
    fun save(plan: RunPlan)
    fun delete(id: Long)
    /** Starts recording. Without a [plan] it is an open run from wherever the person is. */
    fun start(plan: RunPlan?, friends: List<Friend>, share: Boolean, sport: Sport = plan?.sport ?: Sport.Run)
    fun pause()
    fun resume()
    fun setSharing(on: Boolean)
    /** Returns null when the run was too short to keep. */
    fun finish(): RunRecord?
}

enum class LocationAccess { NotAllowed, Off, Ready }

/** Where the phone is. It only listens while something collects [here]. */
interface LocationRepository {
    val access: StateFlow<LocationAccess>
    val here: StateFlow<Fix?>
    /** Call after the person answered the permission question or came back from the phone's settings. */
    fun refresh()
}

/** Place search and walking routes. These need the internet and throw when it is missing. */
interface PlacesRepository {
    suspend fun search(query: String, near: GeoPoint?): List<Place>
    /** The name of a spot on the map, or null when nothing is known there. */
    suspend fun nameOf(at: GeoPoint): Place?
    /** The way through all [points], in their order: the start, any stops, then the destination. */
    suspend fun route(points: List<GeoPoint>, sport: Sport = Sport.Run): WalkRoute
}

/** A watch, band or strap that sends its heart rate over Bluetooth. */
interface WearableRepository {
    val state: StateFlow<WearableState>
    /** The newest reading, or null when nothing is connected or the device is not being worn. */
    val heartRate: StateFlow<Beat?>
    /** The device used last time, to connect again with one tap. */
    val last: StateFlow<Wearable?>
    fun scan()
    fun connect(device: Wearable)
    /** Connects to [last] by itself when the app opens, if Bluetooth allows it. Says nothing when it can't. */
    fun resume()
    fun disconnect()
    fun forget()
}

/** Steps, sleep, heart rate and workouts that watch apps put in Health Connect. */
interface HealthRepository {
    val access: StateFlow<HealthAccess>
    val today: StateFlow<DayHealth>
    /** What to ask Android for, one name per permission. */
    val permissions: Set<String>
    fun refresh()
}

fun List<FoodDay>.on(date: LocalDate): FoodDay = find { it.date == date } ?: FoodDay(date)
