package com.fitstore.app.feature.body

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitstore.app.core.designsystem.BodyFigure
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.FitScreen
import com.fitstore.app.core.designsystem.GlassButton
import com.fitstore.app.core.designsystem.GlassCard
import com.fitstore.app.core.designsystem.MuscleRed
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.ProgressLine
import com.fitstore.app.core.designsystem.SampleNote
import com.fitstore.app.core.designsystem.SectionHeader
import com.fitstore.app.core.designsystem.Stat
import com.fitstore.app.core.designsystem.StatRow
import com.fitstore.app.core.model.Muscle
import com.fitstore.app.core.model.Physique
import com.fitstore.app.core.model.Profile
import com.fitstore.app.navigation.Navigator
import com.fitstore.app.navigation.Routes
import kotlin.math.abs

private fun weightNote(p: Profile): String {
    val left = abs(p.weightKg - p.goalKg)
    if (left == 0) return "You are at your target weight. Update your weight or target in Profile."
    val weeks = if (p.weeksToGoal == 1) "1 week" else "${p.weeksToGoal} weeks"
    val pace = if (p.weightKg > p.goalKg) "half a kilo" else "a quarter of a kilo"
    return "$left kg to go. About $weeks at $pace a week. Update your weight in Profile as it changes."
}

/** A muscle that only helped counts for half a set. */
private fun setsLabel(sets: Float): String {
    val count = if (sets % 1f == 0f) "${sets.toInt()}" else "$sets"
    return if (sets == 1f) "1 set" else "$count sets"
}

/** Front and back of the figure, side by side. */
@Composable
fun BothSides(physique: Physique, modifier: Modifier = Modifier, worked: Map<Muscle, Float> = emptyMap()) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (back in listOf(false, true)) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BodyFigure(physique, if (back) "Your figure from the back" else "Your figure from the front", Modifier.fillMaxWidth(), back, worked)
                Text(if (back) "Back" else "Front", style = Fit.type.labelMedium, color = Fit.colors.textMuted)
            }
        }
    }
}

@Composable
fun BodyScreen(go: Navigator, vm: BodyViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val body = ui.body
    val p = ui.profile
    FitScreen(
        Pillar.Train,
        "My body",
        onBack = go::back,
        bottomAction = { GlassButton("Watch my transformation", { go.to(Routes.BODY_CHANGE) }, Modifier.weight(1f), icon = FitIcons.Play) },
    ) {
        item {
            GlassCard {
                BothSides(body.figure, worked = body.level)
                Text("You in good shape, made from your height and weight.", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
            }
        }
        item {
            GlassCard {
                StatRow {
                    Stat("${p.weightKg}", "Now", Modifier.weight(1f), unit = "kg", large = true)
                    Stat("${p.goalKg}", "Target", Modifier.weight(1f), unit = "kg", accent = Fit.accent, large = true)
                }
                ProgressLine(p.weightProgress)
                Text(weightNote(p), style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
            }
        }
        item { SectionHeader("On the way to muscular") }
        if (body.level.isEmpty()) {
            item { GlassCard { Text("Finish a workout and the muscles you trained turn red and start to grow here.", style = Fit.type.bodyLarge, color = Fit.colors.text) } }
        } else {
            item {
                GlassCard {
                    body.level.entries.sortedByDescending { it.value }.forEach { (muscle, level) ->
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row {
                                Text(muscle.label, Modifier.weight(1f), style = Fit.type.titleMedium, color = Fit.colors.text)
                                Text(setsLabel(body.sets[muscle] ?: 0f), style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                            }
                            ProgressLine(level, color = MuscleRed)
                        }
                    }
                }
            }
        }
        item { SampleNote("Your figure is a goal that fills in with your finished sets. It is not a measurement, and every body changes at its own pace.") }
    }
}
