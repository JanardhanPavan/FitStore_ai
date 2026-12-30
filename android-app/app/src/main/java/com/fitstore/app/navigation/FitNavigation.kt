package com.fitstore.app.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.fitstore.app.core.data.AuthStep
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.GlassTabBar
import com.fitstore.app.core.designsystem.LocalBackdrop
import com.fitstore.app.core.designsystem.LocalOverlayState
import com.fitstore.app.core.designsystem.LocalPillar
import com.fitstore.app.core.designsystem.OverlayState
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.LocalTaps
import com.fitstore.app.core.designsystem.TabItem
import com.fitstore.app.core.designsystem.Taps
import com.fitstore.app.feature.body.BodyScreen
import com.fitstore.app.feature.body.TransformationScreen
import com.fitstore.app.feature.coach.CoachScreen
import com.fitstore.app.feature.food.AddFoodScreen
import com.fitstore.app.feature.food.FoodScanScreen
import com.fitstore.app.feature.food.FoodScreen
import com.fitstore.app.feature.health.HealthScreen
import com.fitstore.app.feature.home.HomeScreen
import com.fitstore.app.feature.orders.OrderScreen
import com.fitstore.app.feature.orders.OrdersScreen
import com.fitstore.app.feature.profile.ProfileScreen
import com.fitstore.app.feature.profile.SettingsScreen
import com.fitstore.app.feature.report.ReportScreen
import com.fitstore.app.feature.run.LiveRunScreen
import com.fitstore.app.feature.run.PlanRunScreen
import com.fitstore.app.feature.run.RunScreen
import com.fitstore.app.feature.run.RunShareScreen
import com.fitstore.app.feature.run.RunSummaryScreen
import com.fitstore.app.feature.store.CartScreen
import com.fitstore.app.feature.store.CheckoutScreen
import com.fitstore.app.feature.store.ProductScreen
import com.fitstore.app.feature.store.StoreScreen
import com.fitstore.app.feature.train.ExerciseScreen
import com.fitstore.app.feature.train.LibraryScreen
import com.fitstore.app.feature.train.SessionReportScreen
import com.fitstore.app.feature.train.SessionScreen
import com.fitstore.app.feature.train.TrainScreen
import com.fitstore.app.feature.welcome.WelcomeFlow
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

object Routes {
    const val HOME = "home"
    const val TRAIN = "train"
    const val RUN = "run"
    const val FOOD = "food"
    const val STORE = "store"
    const val LIBRARY = "library"
    const val SESSION = "session"
    const val LIVE_RUN = "live-run"
    const val PLAN_RUN = "plan-run"
    const val FOOD_ADD = "food-add"
    const val FOOD_SCAN = "food-scan"
    const val CART = "cart"
    const val CHECKOUT = "checkout"
    const val ORDERS = "orders"
    const val HEALTH = "health"
    const val REPORT = "report"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val BODY = "body"
    const val BODY_CHANGE = "body-change"
    fun product(id: Long) = "product/$id"
    fun order(id: String) = "order/$id"
    fun exercise(id: String) = "exercise/$id"
    fun coach(id: String) = "coach/$id"
    fun sessionReport(id: Long) = "session-report/$id"
    fun runSummary(id: Long) = "run-summary/$id"
    fun runShare(id: Long) = "run-share/$id"
}

private val Tabs = listOf(
    Routes.HOME to TabItem(Pillar.Home, "Home", FitIcons.Home),
    Routes.TRAIN to TabItem(Pillar.Train, "Train", FitIcons.Dumbbell),
    Routes.RUN to TabItem(Pillar.Run, "Run", FitIcons.Route),
    Routes.FOOD to TabItem(Pillar.Food, "Food", FitIcons.Food),
    Routes.STORE to TabItem(Pillar.Store, "Store", FitIcons.Store),
)

/** Moves around the app. Screens get this instead of the nav controller. */
class Navigator(private val nav: NavHostController) {
    fun back() {
        if (nav.previousBackStackEntry != null) nav.popBackStack()
    }

    fun to(route: String) = nav.navigate(route) { launchSingleTop = true }

    /** Opens [route] and drops the current screen, so Back does not return to a finished step. */
    fun replace(route: String) {
        val current = nav.currentDestination?.id
        nav.navigate(route) {
            launchSingleTop = true
            if (current != null) popUpTo(current) { inclusive = true }
        }
    }

    fun tab(route: String) = nav.navigate(route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    /** Leaves the checkout behind and shows the new order on top of the store. */
    fun orderPlaced(id: String) = nav.navigate(Routes.order(id)) { popUpTo(Routes.CART) { inclusive = true } }
}

@Composable
fun FitNavigation(step: AuthStep) {
    Crossfade(step == AuthStep.Ready, animationSpec = tween(450), label = "auth") { ready ->
        if (ready) MainApp() else WelcomeFlow(step)
    }
}

@Composable
private fun MainApp() {
    val nav = rememberNavController()
    val go = remember(nav) { Navigator(nav) }
    val entry by nav.currentBackStackEntryAsState()
    val overlays = remember { OverlayState() }
    val backdrop = rememberLayerBackdrop()
    val tab = Tabs.indexOfFirst { it.first == entry?.destination?.route }

    val taps = remember { Taps() }
    val unfolding = remember { Unfolding() }
    CompositionLocalProvider(LocalOverlayState provides overlays, LocalTaps provides taps, LocalUnfolding provides unfolding) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(Fit.colors.ink)) {
                NavHost(
                    nav,
                    startDestination = Routes.HOME,
                    enterTransition = {
                        if (targetState.destination.route.isTab()) { unfolding.swaps(targetState.id); fadeIn(tween(220)) }
                        else { unfolding.opens(targetState.id, taps.fresh()); EnterTransition.None }
                    },
                    exitTransition = {
                        if (targetState.destination.route.isTab()) { unfolding.swaps(initialState.id); fadeOut(tween(180)) }
                        else { unfolding.stays(initialState.id); ExitTransition.KeepUntilTransitionsFinished }
                    },
                    popEnterTransition = { if (initialState.destination.route.isTab()) { unfolding.swaps(targetState.id); fadeIn(tween(220)) } else EnterTransition.None },
                    popExitTransition = {
                        if (initialState.destination.route.isTab()) fadeOut(tween(180))
                        else { unfolding.closes(initialState.id); ExitTransition.KeepUntilTransitionsFinished }
                    },
                ) { graph(go) }
            }
            // Remember the last tab, so the bar keeps its look while it slides away.
            val shown = remember { intArrayOf(0) }
            if (tab >= 0) shown[0] = tab
            AnimatedVisibility(
                tab >= 0 && overlays.open == 0,
                Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                CompositionLocalProvider(LocalBackdrop provides backdrop, LocalPillar provides Tabs[shown[0]].second.pillar) {
                    GlassTabBar(
                        Tabs.map { it.second },
                        shown[0],
                        { go.tab(Tabs[it].first) },
                        Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}

private fun String?.isTab() = Tabs.any { it.first == this }

/** A screen that unfolds from the card or button that was tapped. */
private fun NavGraphBuilder.opened(route: String, content: @Composable () -> Unit) = composable(route) { entry -> Unfold(entry.id) { content() } }

private fun NavGraphBuilder.graph(go: Navigator) {
    composable(Routes.HOME) { entry -> Unfold(entry.id) { HomeScreen(go) } }

    composable(Routes.TRAIN) { entry -> Unfold(entry.id) { TrainScreen(go) } }
    opened(Routes.LIBRARY) { LibraryScreen(go) }
    opened("exercise/{id}") { ExerciseScreen(go) }
    opened(Routes.SESSION) { SessionScreen(go) }
    opened("session-report/{id}") { SessionReportScreen(go) }
    opened("coach/{id}") { CoachScreen(go) }

    composable(Routes.RUN) { entry -> Unfold(entry.id) { RunScreen(go) } }
    opened(Routes.LIVE_RUN) { LiveRunScreen(go) }
    opened(Routes.PLAN_RUN) { PlanRunScreen(go) }
    opened("run-summary/{id}") { RunSummaryScreen(go) }
    opened("run-share/{id}") { RunShareScreen(go) }

    composable(Routes.FOOD) { entry -> Unfold(entry.id) { FoodScreen(go) } }
    opened(Routes.FOOD_ADD) { AddFoodScreen(go) }
    opened(Routes.FOOD_SCAN) { FoodScanScreen(go) }

    composable(Routes.STORE) { entry -> Unfold(entry.id) { StoreScreen(go) } }
    opened("product/{id}") { ProductScreen(go) }
    opened(Routes.CART) { CartScreen(go) }
    opened(Routes.CHECKOUT) { CheckoutScreen(go) }
    opened(Routes.ORDERS) { OrdersScreen(go) }
    opened("order/{id}") { OrderScreen(go) }

    opened(Routes.HEALTH) { HealthScreen(go) }
    opened(Routes.REPORT) { ReportScreen(go) }
    opened(Routes.PROFILE) { ProfileScreen(go) }
    opened(Routes.SETTINGS) { SettingsScreen(go) }
    opened(Routes.BODY) { BodyScreen(go) }
    opened(Routes.BODY_CHANGE) { TransformationScreen(go) }
}
