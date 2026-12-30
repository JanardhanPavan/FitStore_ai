package com.fitstore.app

import android.app.ActivityManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitstore.app.core.data.AccountRepository
import com.fitstore.app.core.data.AppRefresher
import com.fitstore.app.core.data.BodyRepository
import com.fitstore.app.core.data.HealthRepository
import com.fitstore.app.core.data.LocationRepository
import com.fitstore.app.core.data.RunRepository
import com.fitstore.app.core.data.WearableRepository
import com.fitstore.app.core.data.SettingsRepository
import com.fitstore.app.core.data.ThemeChoice
import com.fitstore.app.core.data.UpdateRepository
import com.fitstore.app.core.designsystem.LocalRefresh
import com.fitstore.app.core.designsystem.FitTheme
import com.fitstore.app.core.designsystem.GlassTier
import com.fitstore.app.core.designsystem.LocalPhysique
import com.fitstore.app.core.domain.BodyProgress
import com.fitstore.app.navigation.FitNavigation
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var account: AccountRepository
    @Inject lateinit var body: BodyRepository
    @Inject lateinit var updates: UpdateRepository
    @Inject lateinit var health: HealthRepository
    @Inject lateinit var location: LocationRepository
    @Inject lateinit var runs: RunRepository
    @Inject lateinit var watch: WearableRepository

    @Inject lateinit var refresher: AppRefresher

    override fun onStart() {
        super.onStart()
        refresher.refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val lowRam = getSystemService(ActivityManager::class.java).isLowRamDevice
        val power = getSystemService(PowerManager::class.java)
        setContent {
            val current by settings.settings.collectAsStateWithLifecycle()
            val step by account.step.collectAsStateWithLifecycle()
            val dark = when (current.theme) {
                ThemeChoice.Dark -> true
                ThemeChoice.Light -> false
                ThemeChoice.System -> isSystemInDarkTheme()
            }
            LaunchedEffect(dark) {
                val clear = android.graphics.Color.TRANSPARENT
                val style = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
                enableEdgeToEdge(style, style)
            }
            val tier = remember(current.glass) { GlassTier.resolve(current.glass, Build.VERSION.SDK_INT, lowRam, power.isPowerSaveMode) }
            val profile by account.profile.collectAsStateWithLifecycle()
            val record by body.record.collectAsStateWithLifecycle()
            val physique = remember(profile, record) { BodyProgress.now(profile, record, LocalDate.now()).figure }
            FitTheme(dark, tier) { CompositionLocalProvider(LocalPhysique provides physique, LocalRefresh provides { refresher.refresh(byHand = false) }) { FitNavigation(step) } }
        }
    }
}
