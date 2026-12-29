package com.fitstore.app.feature.report

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.fitstore.app.core.data.AccountRepository
import com.fitstore.app.core.data.CartRepository
import com.fitstore.app.core.data.CatalogRepository
import com.fitstore.app.core.data.FoodRepository
import com.fitstore.app.core.data.RunRepository
import com.fitstore.app.core.data.WorkoutRepository
import com.fitstore.app.core.designsystem.Bar
import com.fitstore.app.core.designsystem.BarChart
import com.fitstore.app.core.designsystem.ButtonKind
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.FitScreen
import com.fitstore.app.core.designsystem.GlassButton
import com.fitstore.app.core.designsystem.GlassCard
import com.fitstore.app.core.designsystem.GlassIconButton
import com.fitstore.app.core.designsystem.Loading
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.ProductArt
import com.fitstore.app.core.designsystem.ProgressLine
import com.fitstore.app.core.designsystem.SampleNote
import com.fitstore.app.core.designsystem.SectionHeader
import com.fitstore.app.core.designsystem.Space
import com.fitstore.app.core.designsystem.Stat
import com.fitstore.app.core.designsystem.StatRow
import com.fitstore.app.core.designsystem.Tag
import com.fitstore.app.core.domain.Suggestion
import com.fitstore.app.core.domain.WeeklyReport
import com.fitstore.app.core.domain.WeeklyReportBuilder
import com.fitstore.app.core.domain.grouped
import com.fitstore.app.core.domain.km
import com.fitstore.app.core.domain.rupees
import com.fitstore.app.core.model.Product
import com.fitstore.app.navigation.Navigator
import com.fitstore.app.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class ReportViewModel @Inject constructor(
    account: AccountRepository, workouts: WorkoutRepository, runs: RunRepository, food: FoodRepository, catalog: CatalogRepository, private val cart: CartRepository,
) : ViewModel() {
    val report: StateFlow<WeeklyReport?> = combine(account.profile, workouts.history, runs.history, food.days, flow { emit(catalog.products()) }) { p, w, r, f, c ->
        WeeklyReportBuilder.build(LocalDate.now(), p, w, r, f, c)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val inCart: StateFlow<Set<Long>> = cart.cart.map { c -> c.lines.map { it.product.id }.toSet() }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())
    val cartCount: StateFlow<Int> = cart.cart.map { it.count }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun add(p: Product) = cart.add(p, p.options.firstOrNull())
}

@Composable
fun ReportScreen(go: Navigator, vm: ReportViewModel = hiltViewModel()) {
    val report by vm.report.collectAsStateWithLifecycle()
    val inCart by vm.inCart.collectAsStateWithLifecycle()
    val count by vm.cartCount.collectAsStateWithLifecycle()
    val r = report
    FitScreen(
        Pillar.Home,
        "Weekly report",
        onBack = go::back,
        actions = { if (count > 0) GlassIconButton(FitIcons.Cart, "Cart, $count items", { go.to(Routes.CART) }, badge = count) },
    ) {
        if (r == null) {
            item { Loading("Putting your week together") }
            return@FitScreen
        }
        val format = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
        fun label(d: LocalDate) = d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).take(3)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(r.headline, style = Fit.type.headlineLarge, color = Fit.colors.text)
                Text("${r.days.first().date.format(format)} to ${r.days.last().date.format(format)}", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
            }
        }
        item {
            GlassCard {
                StatRow {
                    Stat("${r.workouts}", "Workouts", Modifier.weight(1f), accent = Fit.colors.ember, large = true)
                    Stat(km(r.runMeters), "Run", Modifier.weight(1.3f), unit = "km", accent = Fit.colors.tide, large = true)
                    Stat("${r.avgProtein}", "Protein a day", Modifier.weight(1f), unit = "g", accent = Fit.colors.leaf, large = true)
                }
                Text("You lifted ${grouped(r.liftedKg)} kg in total.", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
            }
        }
        item { SectionHeader("What stood out") }
        item {
            GlassCard {
                r.notes.forEach { note ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(FitIcons.Sparkles, null, Modifier.padding(top = 2.dp).size(18.dp), tint = Fit.accent)
                        Text(note, Modifier.weight(1f), style = Fit.type.bodyLarge, color = Fit.colors.text)
                    }
                }
            }
        }
        item { SectionHeader("Burned") }
        item {
            GlassCard {
                BarChart(r.days.map { Bar(label(it.date), it.burned.toFloat(), if (it.burned > 0) "${it.burned}" else "") }, "Calories burned each day, ${r.burned} in total", color = Fit.colors.ember)
                Text("${grouped(r.burned)} kcal from workouts and runs, estimated", style = Fit.type.labelSmall, color = Fit.colors.textMuted)
            }
        }
        item { SectionHeader("Eaten") }
        item {
            GlassCard {
                BarChart(r.days.map { Bar(label(it.date), it.eaten.toFloat(), if (it.eaten > 0) "${it.eaten}" else "") }, "Calories eaten each day. The target is ${r.calorieGoal}.", color = Fit.colors.leaf, goal = r.calorieGoal.toFloat())
                Text("Dashed line is your ${grouped(r.calorieGoal)} kcal target", style = Fit.type.labelSmall, color = Fit.colors.textMuted)
            }
        }
        if (r.setsByMuscle.isNotEmpty()) {
            item { SectionHeader("Muscles worked") }
            item {
                GlassCard {
                    r.setsByMuscle.forEach { (m, sets) ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(m.label, Modifier.weight(0.9f), style = Fit.type.titleSmall, color = Fit.colors.text)
                            ProgressLine(sets / r.setsByMuscle.first().second.toFloat(), Modifier.weight(2f), Fit.colors.ember)
                            Text("$sets sets", style = Fit.type.labelMedium, color = Fit.colors.textMuted)
                        }
                    }
                }
            }
        }
        if (r.suggestions.isNotEmpty()) {
            item { SectionHeader("Could help next week") }
            items(r.suggestions.size, key = { r.suggestions[it].product.id }) { i ->
                val pick = r.suggestions[i]
                SuggestionCard(pick, pick.product.id in inCart, { go.to(Routes.product(pick.product.id)) }) { vm.add(pick.product) }
            }
        }
        item { SampleNote("Picks follow simple rules on your own numbers. Nobody pays to appear here, and none of this is medical advice.") }
    }
}

@Composable
private fun SuggestionCard(s: Suggestion, added: Boolean, onOpen: () -> Unit, onAdd: () -> Unit) {
    GlassCard(onClick = onOpen, tint = Fit.colors.iris.copy(alpha = 0.10f)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            ProductArt(s.product.shape, Color(s.product.colorHex), Modifier.size(76.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(s.product.name, style = Fit.type.titleMedium, color = Fit.colors.text)
                Text(s.reason, style = Fit.type.bodySmall, color = Fit.colors.textMuted)
            }
        }
        Tag(s.evidence, color = Fit.colors.iris)
        GlassButton(if (added) "In your cart" else "Add to cart", onAdd, Modifier.fillMaxWidth().padding(top = Space.xs), ButtonKind.Glass, if (added) FitIcons.Check else FitIcons.Cart, enabled = !added, trailing = rupees(s.product.price))
    }
}
