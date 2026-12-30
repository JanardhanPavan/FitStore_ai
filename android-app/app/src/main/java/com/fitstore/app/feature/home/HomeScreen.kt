package com.fitstore.app.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import com.fitstore.app.core.data.AccountRepository
import com.fitstore.app.core.designsystem.ButtonKind
import com.fitstore.app.core.domain.WeekPlanner
import com.fitstore.app.core.data.AppRefresher
import com.fitstore.app.core.data.CatalogRepository
import com.fitstore.app.core.data.FoodRepository
import com.fitstore.app.core.data.HealthRepository
import com.fitstore.app.core.data.OrderRepository
import com.fitstore.app.core.data.RunRepository
import com.fitstore.app.core.data.WearableRepository
import com.fitstore.app.core.data.WorkoutRepository
import com.fitstore.app.core.data.on
import com.fitstore.app.core.designsystem.Bar
import com.fitstore.app.core.designsystem.BarChart
import com.fitstore.app.core.designsystem.Chevron
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.FitScreen
import com.fitstore.app.core.designsystem.GlassButton
import com.fitstore.app.core.designsystem.GlassCard
import com.fitstore.app.core.designsystem.IconBadge
import com.fitstore.app.core.designsystem.ListRow
import com.fitstore.app.core.designsystem.Loading
import com.fitstore.app.core.designsystem.LocalPillar
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.PoseFigure
import com.fitstore.app.core.designsystem.ProductArt
import com.fitstore.app.core.designsystem.ProgressLine
import com.fitstore.app.core.designsystem.RingValue
import com.fitstore.app.core.designsystem.Rings
import com.fitstore.app.core.designsystem.SampleNote
import com.fitstore.app.core.designsystem.SectionHeader
import com.fitstore.app.core.designsystem.Space
import com.fitstore.app.core.designsystem.Stat
import com.fitstore.app.core.designsystem.StatRow
import com.fitstore.app.core.designsystem.floatingGlass
import com.fitstore.app.core.designsystem.springyClick
import com.fitstore.app.core.domain.WeeklyReport
import com.fitstore.app.core.domain.WeeklyReportBuilder
import com.fitstore.app.core.domain.greeting
import com.fitstore.app.core.domain.grouped
import com.fitstore.app.core.domain.rupees
import com.fitstore.app.core.model.Beat
import com.fitstore.app.core.model.DayHealth
import com.fitstore.app.core.model.FoodDay
import com.fitstore.app.core.model.Order
import com.fitstore.app.core.model.Product
import com.fitstore.app.core.model.Profile
import com.fitstore.app.core.model.WorkoutPlan
import com.fitstore.app.core.model.WorkoutSession
import com.fitstore.app.feature.update.UpdateCard
import com.fitstore.app.feature.update.UpdateSheet
import com.fitstore.app.feature.update.UpdateViewModel
import com.fitstore.app.navigation.Navigator
import com.fitstore.app.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

data class HomeState(
    val profile: Profile,
    val food: FoodDay,
    val health: DayHealth,
    val report: WeeklyReport,
    /** Today's workout from the week plan. Null on a rest day or before the week is planned. */
    val plan: WorkoutPlan?,
    val activeSession: WorkoutSession?,
    val order: Order?,
    val weekPlanned: Boolean = false,
    /** The next training day after a rest day, such as "Back and biceps on Thursday". */
    val nextUp: String? = null,
) {
    val burnedToday: Int get() = report.days.last().burned
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    account: AccountRepository,
    food: FoodRepository,
    private val workouts: WorkoutRepository,
    runs: RunRepository,
    orders: OrderRepository,
    private val health: HealthRepository,
    catalog: CatalogRepository,
    watch: WearableRepository,
    refresher: AppRefresher,
) : ViewModel() {
    /** Live from a connected watch, band or strap. */
    val beat: StateFlow<Beat?> = watch.heartRate
    private val training = combine(workouts.history, workouts.active, runs.history) { h, a, r -> Triple(h, a, r) }
    // A new tick after a pull or when the app comes back, so "today" moves on after midnight.
    private val health2 = combine(health.today, workouts.week, refresher.ticks) { h, w, _ -> h to w }
    private val products = flow { emit(emptyList<Product>()); emit(catalog.products()) }

    val state: StateFlow<HomeState?> = combine(account.profile, combine(food.days, products, ::Pair), training, orders.orders, health2) { profile, (days, list), (history, active, runList), allOrders, (health, week) ->
        val today = LocalDate.now()
        val next = (1..7L).map { today.plusDays(it) }.firstOrNull { !week[it.dayOfWeek].isNullOrEmpty() }
        HomeState(
            profile, days.on(today), health,
            WeeklyReportBuilder.build(today, profile, history, runList, days, list),
            workouts.planFor(today), active, allOrders.find { it.isActive }, week.isNotEmpty(),
            next?.let { "${WeekPlanner.name(week.getValue(it.dayOfWeek))} on ${it.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}" },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun start(plan: WorkoutPlan) = workouts.start(plan)

    /** Watch apps sync now and then, so Home looks again while it is open. */
    fun refreshHealth() = health.refresh()
}

@Composable
fun HomeScreen(go: Navigator, vm: HomeViewModel = hiltViewModel(), updates: UpdateViewModel = hiltViewModel()) {
    val update by updates.state.collectAsStateWithLifecycle()
    var updating by rememberSaveable { mutableStateOf(false) }
    val state by vm.state.collectAsStateWithLifecycle()
    val beat by vm.beat.collectAsStateWithLifecycle()
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                vm.refreshHealth()
                delay(15_000)
            }
        }
    }
    val s = state
    FitScreen(
        Pillar.Home,
        greeting(),
        tab = true,
        actions = {
            Box(
                Modifier
                    .springyClick("Open your profile") { go.to(Routes.PROFILE) }
                    .floatingGlass(CircleShape)
                    .size(48.dp)
                    .semantics { contentDescription = "Profile" },
                contentAlignment = Alignment.Center,
            ) { Text(s?.profile?.initials.orEmpty(), style = Fit.type.titleSmall, color = Fit.colors.text) }
        },
        overlay = { UpdateSheet(updating, update, updates::download, { updating = false; updates.postpone() }, { updating = false }) },
    ) {
        if (s == null) {
            item { Loading("Getting your day ready") }
            return@FitScreen
        }
        if (update.update != null && !update.postponed) item(key = "update") { UpdateCard(update) { updating = true } }
        s.order?.let { order ->
            item(key = "order") {
                GlassCard(onClick = { go.to(Routes.order(order.id)) }, tint = Fit.colors.iris.copy(alpha = 0.12f), spacing = Space.s) {
                    ListRow(order.stage.label, detail = "${order.itemCount} ${if (order.itemCount == 1) "item" else "items"}, ${rupees(order.total)}", leading = { IconBadge(FitIcons.Truck, Fit.colors.iris) }, trailing = { Chevron() })
                    ProgressLine((order.stage.ordinal + 1) / 5f, color = Fit.colors.iris, height = 5.dp)
                }
            }
        }
        item(key = "today") { TodayCard(s, go) }
        item(key = "plan") { PlanCard(s, go) { s.plan?.let(vm::start); go.to(Routes.SESSION) } }
        item(key = "body") {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                GlassCard(Modifier.weight(1f), onClick = { go.to(Routes.HEALTH) }) {
                    Icon(FitIcons.HeartPulse, null, Modifier.size(22.dp), tint = Fit.colors.danger)
                    Stat("${beat?.bpm ?: s.health.latestHeartRate ?: "--"}", if (beat != null) "Heart rate now" else "Heart rate", unit = "bpm")
                    Text("Resting ${s.health.restingHeartRate?.let { "$it bpm" } ?: "--"}", style = Fit.type.labelSmall, color = Fit.colors.textMuted)
                }
                GlassCard(Modifier.weight(1f), onClick = { go.to(Routes.HEALTH) }) {
                    Icon(FitIcons.Moon, null, Modifier.size(22.dp), tint = Fit.colors.iris)
                    Stat(s.health.sleepMinutes?.let { "${it / 60}:${"%02d".format(it % 60)}" } ?: "--", "Sleep last night", unit = "h")
                }
            }
        }
        item(key = "week-title") { SectionHeader("Your week", action = "Full report", onAction = { go.to(Routes.REPORT) }) }
        item(key = "week") {
            GlassCard(onClick = { go.to(Routes.REPORT) }) {
                Text(s.report.headline, style = Fit.type.titleMedium, color = Fit.colors.text)
                BarChart(
                    s.report.days.map { Bar(it.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).take(2), it.burned.toFloat(), if (it.burned > 0) "${it.burned}" else "", it.date == LocalDate.now()) },
                    "Calories burned this week, ${s.report.burned} in total", height = 104.dp,
                )
                Text("Calories burned in workouts and runs, estimated", style = Fit.type.labelSmall, color = Fit.colors.textMuted)
            }
        }
        s.report.suggestions.firstOrNull()?.let { pick ->
            item(key = "pick-title") { SectionHeader("Picked from your week", action = "Open store", onAction = { go.tab(Routes.STORE) }) }
            item(key = "pick") {
                GlassCard(onClick = { go.to(Routes.product(pick.product.id)) }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        ProductArt(pick.product.shape, Color(pick.product.colorHex), Modifier.size(84.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(pick.product.name, style = Fit.type.titleMedium, color = Fit.colors.text)
                            Text(pick.reason, style = Fit.type.bodySmall, color = Fit.colors.textMuted)
                            Text(rupees(pick.product.price), Modifier.padding(top = 2.dp), style = Fit.type.titleMedium, color = Fit.colors.iris)
                        }
                    }
                }
            }
        }
        item(key = "note") { SampleNote("Showing sample history until your own data comes in.", Modifier.padding(top = Space.s)) }
    }
}

@Composable
private fun TodayCard(s: HomeState, go: Navigator) {
    val c = Fit.colors
    val t = s.profile.targets
    GlassCard(padding = PaddingValues(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            Rings(
                listOf(
                    RingValue(s.burnedToday / t.moveCalories.toFloat(), c.ember),
                    RingValue(s.food.protein / t.protein.toFloat(), c.leaf),
                    RingValue(s.food.waterMl / t.waterMl.toFloat(), c.tide),
                ),
                "Today. Move ${s.burnedToday} of ${t.moveCalories} kilocalories. Protein ${s.food.protein} of ${t.protein} grams. Water ${s.food.waterMl} of ${t.waterMl} millilitres.",
                Modifier.size(136.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RingLegend("Move", "${s.burnedToday}", "/ ${t.moveCalories} kcal", c.ember) { go.tab(Routes.TRAIN) }
                RingLegend("Protein", "${s.food.protein}", "/ ${t.protein} g", c.leaf) { go.tab(Routes.FOOD) }
                RingLegend("Water", "${s.food.waterMl / 1000f}", "/ ${t.waterMl / 1000f} L", c.tide) { go.tab(Routes.FOOD) }
            }
        }
        StatRow {
            Stat(s.health.steps?.let(::grouped) ?: "--", "Steps", Modifier.weight(1f))
            Stat(grouped((t.calories - s.food.calories).coerceAtLeast(0)), "Calories left to eat", Modifier.weight(1.3f), unit = "kcal")
        }
    }
}

@Composable
private fun RingLegend(label: String, value: String, goal: String, color: Color, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().springyClick("Open $label", onClick = onClick).semantics(mergeDescendants = true) {}) {
        Text(label, style = Fit.type.labelMedium, color = color)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, Modifier.alignByBaseline(), style = Fit.type.headlineSmall, color = Fit.colors.text)
            Text(goal, Modifier.alignByBaseline(), style = Fit.type.labelMedium, color = Fit.colors.textMuted, maxLines = 1)
        }
    }
}

@Composable
private fun PlanCard(s: HomeState, go: Navigator, onStart: () -> Unit) {
    val active = s.activeSession
    val plan = s.plan
    CompositionLocalProvider(LocalPillar provides Pillar.Train) {
        GlassCard(tint = Fit.accent.copy(alpha = 0.10f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (active != null) "Workout in progress" else "Today's workout", style = Fit.type.labelMedium, color = Fit.accent)
                    Text(
                        active?.name ?: plan?.name ?: if (s.weekPlanned) "Rest day" else "Plan your week",
                        style = Fit.type.headlineMedium, color = Fit.colors.text,
                    )
                    Text(
                        when {
                            active != null -> "${active.setsDone} of ${active.setsTotal} sets done"
                            plan != null -> "${plan.exercises.size} exercises, about ${plan.minutes} min. ${plan.exercises.take(3).joinToString(", ") { it.exercise.name }}"
                            s.weekPlanned -> s.nextUp?.let { "Recover today. Next: $it." } ?: "Recover today."
                            else -> "Choose what you train each day, like chest and triceps or back and biceps."
                        },
                        style = Fit.type.bodyMedium, color = Fit.colors.textMuted,
                    )
                }
                (active?.exercises?.first()?.exercise ?: plan?.exercises?.first()?.exercise)?.let { PoseFigure(it, Modifier.size(92.dp), name = "the first exercise") }
            }
            when {
                active != null -> GlassButton("Continue workout", { go.to(Routes.SESSION) }, Modifier.fillMaxWidth(), icon = FitIcons.Play)
                plan != null -> GlassButton("Start workout", onStart, Modifier.fillMaxWidth(), icon = FitIcons.Play)
                else -> GlassButton(if (s.weekPlanned) "Change my week" else "Plan my week", { go.tab(Routes.TRAIN) }, Modifier.fillMaxWidth(), ButtonKind.Glass)
            }
        }
    }
}
