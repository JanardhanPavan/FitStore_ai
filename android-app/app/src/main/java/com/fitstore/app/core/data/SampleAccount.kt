package com.fitstore.app.core.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.fitstore.app.core.designsystem.GlassQuality
import com.fitstore.app.core.model.DayHealth
import com.fitstore.app.core.model.DeviceKind
import com.fitstore.app.core.model.Diet
import com.fitstore.app.core.model.Goal
import com.fitstore.app.core.model.HealthData
import com.fitstore.app.core.model.Profile
import com.fitstore.app.core.model.Wearable
import com.fitstore.app.core.model.WearableState
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private inline fun <reified E : Enum<E>> SharedPreferences.enum(key: String, default: E): E =
    enumValues<E>().find { it.name == getString(key, null) } ?: default

@Singleton
class LocalSettingsRepository @Inject constructor(@ApplicationContext context: Context) : SettingsRepository {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    override val settings = MutableStateFlow(
        Settings(
            prefs.enum("theme", ThemeChoice.Dark),
            prefs.enum("glass", GlassQuality.Auto),
            prefs.getBoolean("voice", true),
            prefs.getBoolean("orders", true),
            prefs.getBoolean("reminders", true),
            prefs.getBoolean("shareRuns", false),
        ),
    )

    override fun update(change: (Settings) -> Settings) {
        settings.update(change)
        val s = settings.value
        prefs.edit {
            putString("theme", s.theme.name)
            putString("glass", s.glass.name)
            putBoolean("voice", s.voiceCues)
            putBoolean("orders", s.orderAlerts)
            putBoolean("reminders", s.workoutReminders)
            putBoolean("shareRuns", s.shareRunsByDefault)
        }
    }
}

/** Accepts any valid-looking login until the backend is connected. The password is never stored. */
@Singleton
class SampleAccountRepository @Inject constructor(@ApplicationContext context: Context, private val body: BodyRepository) : AccountRepository {
    private val prefs = context.getSharedPreferences("account", Context.MODE_PRIVATE)

    override val step = MutableStateFlow(prefs.enum("step", AuthStep.SignedOut))
    override val profile = MutableStateFlow(
        Profile(
            prefs.getString("name", "").orEmpty(),
            prefs.getString("email", "").orEmpty(),
            prefs.enum("goal", Goal.BuildMuscle),
            prefs.enum("diet", Diet.Everything),
            prefs.getInt("weight", 70),
            prefs.getInt("height", 172),
            prefs.getInt("days", 4),
            prefs.getBoolean("heightInFeet", true),
            prefs.getInt("target", 0).takeIf { it > 0 },
            prefs.getInt("start", 0).takeIf { it > 0 },
        ),
    )

    init {
        // Accounts made before targets existed start with the suggested one.
        if (step.value == AuthStep.Ready && profile.value.targetKg == null) startWithTarget()
    }

    private fun startWithTarget() = saveProfile(profile.value.let { it.copy(targetKg = it.goalKg, startKg = it.weightKg) })

    override suspend fun signIn(email: String, password: String): Result<Unit> {
        delay(700)
        val name = profile.value.name.ifEmpty { email.substringBefore("@").filter { it.isLetter() }.replaceFirstChar { it.uppercase() }.ifEmpty { "Athlete" } }
        saveProfile(profile.value.copy(name = name, email = email))
        setStep(AuthStep.Ready)
        return Result.success(Unit)
    }

    override suspend fun register(name: String, email: String, password: String): Result<Unit> {
        delay(700)
        saveProfile(Profile(name = name.trim(), email = email))
        setStep(AuthStep.NeedsProfile)
        return Result.success(Unit)
    }

    override fun saveProfile(profile: Profile) {
        this.profile.value = profile
        prefs.edit {
            putString("name", profile.name)
            putString("email", profile.email)
            putString("goal", profile.goal.name)
            putString("diet", profile.diet.name)
            putInt("weight", profile.weightKg)
            putInt("height", profile.heightCm)
            putInt("days", profile.trainingDays)
            putBoolean("heightInFeet", profile.heightInFeet)
            putInt("target", profile.targetKg ?: 0)
            putInt("start", profile.startKg ?: 0)
        }
    }

    override fun finishSetup() {
        // Whatever target was on screen is the one they start with.
        startWithTarget()
        setStep(AuthStep.Ready)
    }

    override fun signOut() {
        prefs.edit { clear() }
        body.clear()
        profile.value = Profile()
        step.value = AuthStep.SignedOut
    }

    private fun setStep(value: AuthStep) {
        step.value = value
        prefs.edit { putString("step", value.name) }
    }
}

@Singleton
class SampleWearableRepository @Inject constructor(@param:AppScope private val scope: CoroutineScope) : WearableRepository {
    private var job: Job? = null
    override val state = MutableStateFlow<WearableState>(WearableState.None)
    override val sharing = MutableStateFlow(emptySet<HealthData>())
    override val today = MutableStateFlow(DayHealth(steps = 6840, restingHeartRate = 61, sleepMinutes = 432))

    override val heartRate: Flow<Int> = flow {
        var t = 0
        while (true) {
            emit((74 + sin(t / 6.0) * 7 + sin(t / 2.3) * 3).toInt())
            t++
            delay(1000)
        }
    }

    override fun scan() {
        job?.cancel()
        state.value = WearableState.Scanning
        job = scope.launch {
            delay(1800)
            state.value = WearableState.Found(
                listOf(
                    Wearable("w1", "Pulse Watch 2", DeviceKind.Watch, 82),
                    Wearable("w2", "Motion Band", DeviceKind.Band, 57),
                    Wearable("w3", "FitStore Chest Strap", DeviceKind.Strap, 94),
                ),
            )
        }
    }

    override fun connect(device: Wearable) {
        job?.cancel()
        state.value = WearableState.Connecting(device)
        job = scope.launch {
            delay(1200)
            state.value = WearableState.Connected(device)
        }
    }

    override fun disconnect() {
        job?.cancel()
        state.value = WearableState.None
    }

    override fun setSharing(data: HealthData, on: Boolean) = sharing.update { if (on) it + data else it - data }
}
