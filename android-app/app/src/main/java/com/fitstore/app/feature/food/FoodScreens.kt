package com.fitstore.app.feature.food

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitstore.app.core.designsystem.ChipRow
import com.fitstore.app.core.designsystem.Bar
import com.fitstore.app.core.designsystem.BarChart
import com.fitstore.app.core.designsystem.ButtonKind
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.FitScreen
import com.fitstore.app.core.designsystem.GlassButton
import com.fitstore.app.core.designsystem.GlassCard
import com.fitstore.app.core.designsystem.GlassChip
import com.fitstore.app.core.designsystem.GlassField
import com.fitstore.app.core.designsystem.GlassIconButton
import com.fitstore.app.core.designsystem.GlassSheet
import com.fitstore.app.core.designsystem.Hairline
import com.fitstore.app.core.designsystem.ListRow
import com.fitstore.app.core.designsystem.MacroMeter
import com.fitstore.app.core.designsystem.MessageState
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.ProgressLine
import com.fitstore.app.core.designsystem.RingValue
import com.fitstore.app.core.designsystem.Rings
import com.fitstore.app.core.designsystem.SampleNote
import com.fitstore.app.core.designsystem.SectionHeader
import com.fitstore.app.core.designsystem.Skeleton
import com.fitstore.app.core.designsystem.Space
import com.fitstore.app.core.designsystem.Stat
import com.fitstore.app.core.designsystem.StatRow
import com.fitstore.app.core.designsystem.Stepper
import com.fitstore.app.core.designsystem.TileShape
import com.fitstore.app.core.designsystem.restingGlass
import com.fitstore.app.core.designsystem.semanticsSelected
import com.fitstore.app.core.designsystem.springyClick
import com.fitstore.app.core.domain.dayOf
import com.fitstore.app.core.domain.grouped
import com.fitstore.app.core.domain.servings
import com.fitstore.app.core.model.FoodEntry
import com.fitstore.app.core.model.Meal
import com.fitstore.app.navigation.Navigator
import com.fitstore.app.navigation.Routes
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private fun short(date: LocalDate) = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).take(3)

@Composable
fun FoodScreen(go: Navigator, vm: FoodViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf<FoodEntry?>(null) }
    var last by remember { mutableStateOf<FoodEntry?>(null) }
    val s = state
    FitScreen(
        Pillar.Food,
        "Food",
        tab = true,
        actions = {
            GlassIconButton(FitIcons.Scan, "Scan a meal", { go.to(Routes.FOOD_SCAN) })
            GlassIconButton(FitIcons.Plus, "Add food", { go.to(Routes.FOOD_ADD) }, fill = Fit.accent, tint = Fit.colors.onAccent)
        },
        overlay = {
            GlassSheet(open != null, last?.food?.name.orEmpty(), { open = null }) {
                last?.let { e ->
                    Text(portion(e), style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                    StatRow {
                        Stat("${e.calories}", "Energy", Modifier.weight(1f), unit = "kcal")
                        Stat("${e.protein.toInt()}", "Protein", Modifier.weight(1f), unit = "g")
                        Stat("${e.carbs.toInt()}", "Carbs", Modifier.weight(1f), unit = "g")
                        Stat("${e.fat.toInt()}", "Fat", Modifier.weight(1f), unit = "g")
                    }
                    if (s?.isToday == true) GlassButton("Remove from today", { vm.remove(e); open = null }, Modifier.fillMaxWidth(), ButtonKind.Danger, FitIcons.Trash)
                }
            }
        },
    ) {
        if (s == null) {
            items(3) { Skeleton(height = 150.dp) }
            return@FitScreen
        }
        item(key = "days") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                s.week.forEach { d ->
                    val on = d.date == s.date
                    Column(
                        Modifier.weight(1f).springyClick("Show ${dayOf(d.date)}") { vm.pick(d.date) }.semanticsSelected(on).restingGlass(TileShape, if (on) Fit.accent else Color.Transparent).defaultMinSize(minHeight = 58.dp).padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        Text(short(d.date), style = Fit.type.labelSmall, color = if (on) Fit.colors.onAccent else Fit.colors.textMuted)
                        Text("${d.date.dayOfMonth}", style = Fit.type.titleLarge, color = if (on) Fit.colors.onAccent else Fit.colors.text)
                    }
                }
            }
        }
        if (s.removed != null && s.isToday) {
            item(key = "undo") { GlassCard(padding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)) { ListRow("${s.removed.food.name} removed", trailing = { GlassButton("Undo", vm::undo, kind = ButtonKind.Glass) }) } }
        }
        item(key = "summary") {
            val t = s.targets
            val left = t.calories - s.day.calories
            GlassCard {
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
                    Rings(listOf(RingValue(s.day.calories / t.calories.toFloat(), Fit.accent)), "${s.day.calories} of ${t.calories} kilocalories eaten", Modifier.size(138.dp), stroke = 15.dp) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(grouped(abs(left)), style = Fit.type.displaySmall, color = Fit.colors.text)
                            Text(if (left >= 0) "kcal left" else "kcal over", style = Fit.type.labelSmall, color = Fit.colors.textMuted)
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Stat(grouped(s.day.calories), "Eaten", unit = "kcal")
                        Stat(grouped(t.calories), "Daily target", unit = "kcal")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.l)) {
                    MacroMeter("Protein", s.day.protein, t.protein, Fit.colors.leaf, Modifier.weight(1f))
                    MacroMeter("Carbs", s.day.carbs, t.carbs, Fit.colors.sun, Modifier.weight(1f))
                    MacroMeter("Fat", s.day.fat, t.fat, Fit.colors.ember, Modifier.weight(1f))
                }
            }
        }
        item(key = "water") {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Stat("${s.day.waterMl / 1000f}", "Water, goal ${s.targets.waterMl / 1000f} L", Modifier.weight(1f), unit = "L", accent = Fit.colors.tide)
                    if (s.isToday) Stepper("250 ml", "water", { vm.water(it * 250) }, canDecrease = s.day.waterMl > 0, valueWidth = 70.dp)
                }
                ProgressLine(s.day.waterMl / s.targets.waterMl.toFloat(), color = Fit.colors.tide)
            }
        }
        if (s.day.entries.isEmpty()) {
            item(key = "empty") { MessageState(FitIcons.Food, "Nothing logged ${if (s.isToday) "yet" else "that day"}", "Add a meal and your targets fill in.", action = if (s.isToday) "Add food" else null, onAction = { go.to(Routes.FOOD_ADD) }) }
        }
        Meal.entries.forEach { meal ->
            val list = s.day.entries.filter { it.meal == meal }
            if (list.isNotEmpty()) {
                item(key = meal.name) {
                    GlassCard(spacing = 4.dp) {
                        Row {
                            Text(meal.label, Modifier.weight(1f), style = Fit.type.titleLarge, color = Fit.colors.text)
                            Text("${list.sumOf { it.calories }} kcal", style = Fit.type.titleSmall, color = Fit.colors.textMuted)
                        }
                        list.forEach { e ->
                            Hairline()
                            ListRow(e.food.name, detail = portion(e), onClick = { last = e; open = e }, trailing = { Text("${e.calories}", style = Fit.type.titleMedium, color = Fit.colors.text) })
                        }
                    }
                }
            }
        }
        item(key = "week-title") { SectionHeader("Protein this week") }
        item(key = "week") {
            GlassCard {
                BarChart(s.week.map { Bar(short(it.date), it.protein.toFloat(), if (it.protein > 0) "${it.protein}" else "", it.date == s.date) }, "Grams of protein each day this week. The goal is ${s.targets.protein}.", goal = s.targets.protein.toFloat())
                Text("Grams a day. The dashed line is your ${s.targets.protein} g target.", style = Fit.type.labelSmall, color = Fit.colors.textMuted)
            }
        }
    }
}

private fun portion(e: FoodEntry): String = if (e.servings == 1f) e.food.serving else "${servings(e.servings)} x ${e.food.serving}"

@Composable
private fun MealPicker(selected: Meal, onPick: (Meal) -> Unit) {
    ChipRow {
        Meal.entries.forEach { GlassChip(it.label, it == selected, { onPick(it) }) }
    }
}

@Composable
fun AddFoodScreen(go: Navigator, vm: AddFoodViewModel = hiltViewModel()) {
    val query by vm.query.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val meal by vm.meal.collectAsStateWithLifecycle()
    val chosen by vm.chosen.collectAsStateWithLifecycle()
    var last by remember { mutableStateOf<Portion?>(null) }
    chosen?.let { last = it }
    FitScreen(
        Pillar.Food,
        "Add food",
        onBack = go::back,
        actions = { GlassIconButton(FitIcons.Scan, "Scan a meal", { go.replace(Routes.FOOD_SCAN) }) },
        overlay = {
            GlassSheet(chosen != null, last?.food?.name.orEmpty(), { vm.choose(null) }) {
                val p = last ?: return@GlassSheet
                ListRow("Servings", detail = p.food.serving, trailing = { Stepper(servings(p.servings), "servings", vm::servings, canDecrease = p.servings > 0.5f) })
                StatRow {
                    Stat("${(p.food.calories * p.servings).toInt()}", "Energy", Modifier.weight(1f), unit = "kcal")
                    Stat("${(p.food.protein * p.servings).toInt()}", "Protein", Modifier.weight(1f), unit = "g")
                    Stat("${(p.food.carbs * p.servings).toInt()}", "Carbs", Modifier.weight(1f), unit = "g")
                    Stat("${(p.food.fat * p.servings).toInt()}", "Fat", Modifier.weight(1f), unit = "g")
                }
                GlassButton("Add to ${meal.label.lowercase()}", { vm.save(); go.back() }, Modifier.fillMaxWidth())
            }
        },
    ) {
        item { GlassField(query, { vm.query.value = it }, "Search food", hint = "Dal, roti, eggs", icon = FitIcons.Search, showLabel = false, keyboard = KeyboardOptions(imeAction = ImeAction.Search)) }
        item { MealPicker(meal) { vm.meal.value = it } }
        item { SectionHeader(if (query.isBlank()) "Often logged" else "Results") }
        val list = results
        if (list == null) {
            items(4) { Skeleton(height = 64.dp) }
        } else if (list.isEmpty()) {
            item { MessageState(FitIcons.Food, "No match for \"${query.trim()}\"", "Try a simpler name, like the main ingredient.") }
        } else {
            items(list, key = { it.id }) { f ->
                GlassCard(Modifier.animateItem(), onClick = { vm.choose(f) }, padding = PaddingValues(horizontal = 18.dp, vertical = 6.dp)) {
                    ListRow(f.name, detail = "${f.serving}, ${f.protein.toInt()} g protein", trailing = { Text("${f.calories} kcal", style = Fit.type.titleSmall, color = Fit.accent) })
                }
            }
        }
    }
}

@Composable
fun FoodScanScreen(go: Navigator, vm: FoodScanViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val meal by vm.meal.collectAsStateWithLifecycle()
    FitScreen(
        Pillar.Food,
        "Scan a meal",
        onBack = go::back,
        bottomAction = {
            if (s.found.isEmpty()) GlassButton(if (s.busy) "Looking at your plate" else "Scan sample plate", vm::scan, Modifier.weight(1f), enabled = !s.busy, icon = FitIcons.Scan)
            else GlassButton("Add to ${meal.label.lowercase()}", { vm.save(); go.back() }, Modifier.weight(1f), trailing = "${s.found.sumOf { (it.food.calories * it.servings).toInt() }} kcal")
        },
    ) {
        item { Plate(s.busy) }
        item { SampleNote("Food recognition needs the server. Until then this sample plate shows how scanning will work.") }
        if (s.found.isNotEmpty()) {
            item { SectionHeader("Is this right?") }
            items(s.found.size, key = { s.found[it].food.id }) { i ->
                val p = s.found[i]
                GlassCard(padding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)) {
                    ListRow(p.food.name, detail = "${p.food.serving}, ${(p.food.calories * p.servings).toInt()} kcal", trailing = { Stepper(servings(p.servings), "servings of ${p.food.name}", { vm.servings(i, it) }, valueWidth = 38.dp, buttonSize = 40.dp) })
                }
            }
            item { MealPicker(meal) { vm.meal.value = it } }
        }
    }
}

/** A drawn thali: rice, dal and curd. */
@Composable
private fun Plate(scanning: Boolean) {
    val accent = Fit.accent
    val y by if (scanning) {
        rememberInfiniteTransition(label = "scan").animateFloat(0.12f, 0.88f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse), label = "line")
    } else {
        remember { mutableStateOf(-1f) }
    }
    Box(Modifier.fillMaxWidth().aspectRatio(1.15f).restingGlass()) {
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics { contentDescription = "A plate with rice, dal and curd" }) {
            val c = Offset(size.width / 2, size.height / 2)
            val r = size.minDimension * 0.40f
            drawCircle(Color(0xFF8E95A6), r, c)
            drawCircle(Color(0xFFC9CEDA), r * 0.95f, c)
            drawCircle(Color(0xFFB4BAC9), r * 0.84f, c)
            val rice = c + Offset(-r * 0.28f, r * 0.22f)
            drawCircle(Color(0xFFF7F4EA), r * 0.44f, rice)
            for (i in 0 until 46) {
                val a = i * 2.4f
                val d = r * 0.40f * sqrt(i / 46f)
                val p = rice + Offset(cos(a) * d, sin(a) * d)
                drawLine(Color(0xFFDCD6C2), p, p + Offset(r * 0.05f * cos(a * 1.7f), r * 0.05f * sin(a * 1.7f)), r * 0.02f, StrokeCap.Round)
            }
            fun bowl(at: Offset, size: Float, fill: Color, spot: Color) {
                drawCircle(Color(0xFF7D8496), size, at)
                drawCircle(fill, size * 0.86f, at)
                listOf(Offset(-.3f, -.2f), Offset(.25f, .1f), Offset(-.05f, .4f), Offset(.35f, -.35f)).forEach { drawCircle(spot, size * 0.08f, at + it * size) }
            }
            bowl(c + Offset(r * 0.38f, -r * 0.28f), r * 0.34f, Color(0xFFE0A52E), Color(0xFF7A9B3A))
            bowl(c + Offset(-r * 0.34f, -r * 0.46f), r * 0.25f, Color(0xFFFBFBF8), Color(0xFFE9E9E2))
            val m = size.minDimension * 0.07f
            val len = size.minDimension * 0.10f
            val w = 3.dp.toPx()
            listOf(Offset(m, m) to Offset(1f, 1f), Offset(size.width - m, m) to Offset(-1f, 1f), Offset(m, size.height - m) to Offset(1f, -1f), Offset(size.width - m, size.height - m) to Offset(-1f, -1f)).forEach { (p, dir) ->
                drawLine(accent, p, p + Offset(len * dir.x, 0f), w, StrokeCap.Round)
                drawLine(accent, p, p + Offset(0f, len * dir.y), w, StrokeCap.Round)
            }
            if (y >= 0) drawRoundRect(accent, Offset(m, size.height * y), Size(size.width - m * 2, w), CornerRadius(w))
        }
    }
}
