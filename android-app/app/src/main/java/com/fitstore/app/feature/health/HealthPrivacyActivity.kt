package com.fitstore.app.feature.health

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Text
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitScreen
import com.fitstore.app.core.designsystem.FitTheme
import com.fitstore.app.core.designsystem.GlassCard
import com.fitstore.app.core.designsystem.GlassQuality
import com.fitstore.app.core.designsystem.GlassTier
import com.fitstore.app.core.designsystem.Pillar

/** Health Connect opens this when someone taps the link that explains why FitStore wants their data. */
class HealthPrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FitTheme(isSystemInDarkTheme(), GlassTier.resolve(GlassQuality.Auto, Build.VERSION.SDK_INT, false, false)) {
                FitScreen(Pillar.Run, "Your health data", onBack = ::finish) {
                    val points = listOf(
                        "What FitStore reads" to "Steps, heart rate, sleep and workouts, and only the ones you allow. It never writes or changes anything in Health Connect.",
                        "What it is for" to "To show your day on Home and on the Watch and health page.",
                        "Where it goes" to "Nowhere. It is read when you open the app and shown on this phone. It is not saved, uploaded, sold or used for ads.",
                        "How to stop" to "Open Health Connect, choose App permissions, then FitStore, and turn off what you like.",
                    )
                    items(points.size) { i ->
                        GlassCard {
                            Text(points[i].first, style = Fit.type.titleLarge, color = Fit.colors.text)
                            Text(points[i].second, style = Fit.type.bodyLarge, color = Fit.colors.textMuted)
                        }
                    }
                }
            }
        }
    }
}
