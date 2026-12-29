package com.fitstore.app.feature.body

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitstore.app.core.designsystem.ButtonKind
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitScreen
import com.fitstore.app.core.designsystem.GlassButton
import com.fitstore.app.core.designsystem.GlassCard
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.SampleNote
import com.fitstore.app.core.domain.BodyProgress
import com.fitstore.app.core.model.Muscle
import com.fitstore.app.core.model.Physique
import com.fitstore.app.navigation.Navigator
import kotlinx.coroutines.delay

@Composable
fun TransformationScreen(go: Navigator, vm: BodyViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val p = ui.profile
    var play by remember { mutableIntStateOf(0) }
    FitScreen(
        Pillar.Train,
        "Your transformation",
        onBack = go::back,
        bottomAction = {
            GlassButton("Play again", { play++ }, Modifier.weight(1f), ButtonKind.Glass)
            GlassButton("Let's go", go::back, Modifier.weight(1f))
        },
    ) {
        item { GlassCard { key(play) { Transformation(Physique.fromStats(p.weightKg, p.heightCm), BodyProgress.goal(p)) } } }
        item { Text("The body you are training for", style = Fit.type.headlineMedium, color = Fit.colors.text) }
        item { Text("Made from your height, your weight and your target of ${p.goalKg} kg. Your figure gets closer to it with every workout you finish.", style = Fit.type.bodyLarge, color = Fit.colors.textMuted) }
        item { SampleNote("A picture to aim for, not a promise. Every body changes at its own pace.") }
    }
}

private const val ROUNDS = 3

/**
 * Plays the change from the body of today to a normal one and on to a fit, muscular one. It runs
 * three times and rests on the fit body. Muscles light up on the way from normal to fit.
 */
@Composable
private fun Transformation(today: Physique, fit: Physique) {
    // 0 is the body of today, 1 the normal one and 2 the fit one.
    val stage = remember(today, fit) { Animatable(0f) }
    val shown = remember(today, fit) { Animatable(1f) }
    LaunchedEffect(today, fit) {
        repeat(ROUNDS) { round ->
            if (round > 0) {
                // Fades back to the start, so the figure is never seen shrinking.
                shown.animateTo(0f, tween(250))
                stage.snapTo(0f)
                shown.animateTo(1f, tween(250))
            }
            stage.animateTo(1f, tween(1_500, delayMillis = 600, easing = FastOutSlowInEasing))
            stage.animateTo(2f, tween(1_700, delayMillis = 450, easing = FastOutSlowInEasing))
            delay(1_000)
        }
    }
    // Whole steps, because each new shape has to be built before it is drawn.
    val step by remember(today, fit) { derivedStateOf { (stage.value * 30).toInt() / 30f } }
    val normal = remember(today, fit) { today.fit }
    val shape = if (step <= 1f) today.towards(normal) { step } else normal.towards(fit) { step - 1f }
    BothSides(shape, Modifier.graphicsLayer { alpha = shown.value }, worked = Muscle.entries.associateWith { (step - 1f).coerceIn(0f, 1f) * 0.75f })
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        listOf("Today", "Normal", "Fit").forEachIndexed { i, label ->
            val now = i == (step + 0.5f).toInt()
            Text(label, style = Fit.type.titleMedium, color = if (now) Fit.accent else Fit.colors.textMuted)
        }
    }
}
