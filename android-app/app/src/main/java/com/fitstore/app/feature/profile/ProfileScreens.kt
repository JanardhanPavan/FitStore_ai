package com.fitstore.app.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitstore.app.core.data.AccountRepository
import com.fitstore.app.core.data.Settings
import com.fitstore.app.core.data.SettingsRepository
import com.fitstore.app.core.data.ThemeChoice
import com.fitstore.app.core.designsystem.BodyFigure
import com.fitstore.app.core.designsystem.ButtonKind
import com.fitstore.app.core.designsystem.Chevron
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.FitScreen
import com.fitstore.app.core.designsystem.GlassButton
import com.fitstore.app.core.designsystem.GlassCard
import com.fitstore.app.core.designsystem.GlassChip
import com.fitstore.app.core.designsystem.GlassIconButton
import com.fitstore.app.core.designsystem.GlassQuality
import com.fitstore.app.core.designsystem.GlassSheet
import com.fitstore.app.core.designsystem.GlassTier
import com.fitstore.app.core.designsystem.IconBadge
import com.fitstore.app.core.designsystem.ListRow
import com.fitstore.app.core.designsystem.LocalGlassTier
import com.fitstore.app.core.designsystem.LocalPhysique
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.SectionHeader
import com.fitstore.app.core.designsystem.Space
import com.fitstore.app.core.designsystem.Stat
import com.fitstore.app.core.designsystem.StatRow
import com.fitstore.app.core.designsystem.ToggleRow
import com.fitstore.app.core.designsystem.restingGlass
import com.fitstore.app.core.domain.grouped
import com.fitstore.app.core.model.Diet
import com.fitstore.app.core.model.Goal
import com.fitstore.app.core.model.Profile
import com.fitstore.app.feature.update.UpdateSheet
import com.fitstore.app.feature.update.UpdateViewModel
import com.fitstore.app.feature.update.VersionCard
import com.fitstore.app.feature.welcome.BodyCard
import com.fitstore.app.navigation.Navigator
import com.fitstore.app.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

@HiltViewModel
class ProfileViewModel @Inject constructor(private val account: AccountRepository) : ViewModel() {
    val profile: StateFlow<Profile> = account.profile
    fun change(p: Profile) = account.saveProfile(p)
    fun signOut() = account.signOut()
}

@HiltViewModel
class SettingsViewModel @Inject constructor(private val repo: SettingsRepository) : ViewModel() {
    val settings: StateFlow<Settings> = repo.settings
    fun change(block: (Settings) -> Settings) = repo.update(block)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(go: Navigator, vm: ProfileViewModel = hiltViewModel()) {
    val p by vm.profile.collectAsStateWithLifecycle()
    var goals by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    FitScreen(
        Pillar.Home,
        "Profile",
        onBack = go::back,
        actions = { GlassIconButton(FitIcons.Settings, "Settings", { go.to(Routes.SETTINGS) }) },
        overlay = {
            GlassSheet(goals, "Your main goal", { goals = false }) {
                Goal.entries.forEach { g ->
                    ListRow(g.label, detail = g.detail, onClick = { vm.change(p.copy(goal = g)); goals = false }, trailing = { if (p.goal == g) Icon(FitIcons.Check, "Selected", Modifier.size(22.dp), tint = Fit.accent) })
                }
            }
            GlassSheet(leaving, "Sign out?", { leaving = false }) {
                Text("Your profile and targets are cleared from this phone.", style = Fit.type.bodyLarge, color = Fit.colors.textMuted)
                GlassButton("Sign out", { leaving = false; vm.signOut() }, Modifier.fillMaxWidth(), ButtonKind.Danger)
                GlassButton("Stay signed in", { leaving = false }, Modifier.fillMaxWidth(), ButtonKind.Glass)
            }
        },
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(72.dp).restingGlass(CircleShape, Fit.accent.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                    Text(p.initials, style = Fit.type.headlineMedium, color = Fit.colors.text)
                }
                Column {
                    Text(p.name, style = Fit.type.headlineMedium, color = Fit.colors.text)
                    Text(p.email, style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                }
            }
        }
        item {
            val t = p.targets
            GlassCard(tint = Fit.accent.copy(alpha = 0.08f)) {
                Text("Daily targets", style = Fit.type.titleLarge, color = Fit.colors.text)
                StatRow {
                    Stat(grouped(t.calories), "Eat", Modifier.weight(1f), unit = "kcal")
                    Stat("${t.protein}", "Protein", Modifier.weight(1f), unit = "g")
                }
                StatRow {
                    Stat("${t.moveCalories}", "Move", Modifier.weight(1f), unit = "kcal")
                    Stat("${t.waterMl / 1000f}", "Water", Modifier.weight(1f), unit = "L")
                }
            }
        }
        item {
            GlassCard(onClick = { go.to(Routes.BODY) }) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    BodyFigure(LocalPhysique.current, "Your figure", Modifier.height(112.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("My body", style = Fit.type.titleLarge, color = Fit.colors.text)
                        Text("See yourself in shape, and more muscular with every workout", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
                    }
                    Chevron()
                }
            }
        }
        item { SectionHeader("Goal and body") }
        item { GlassCard(onClick = { goals = true }) { ListRow(p.goal.label, detail = p.goal.detail, leading = { IconBadge(FitIcons.Target, Fit.accent) }, trailing = { Chevron() }) } }
        item { BodyCard(p, vm::change) }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                Diet.entries.forEach { GlassChip(it.label, p.diet == it, { vm.change(p.copy(diet = it)) }) }
            }
        }
        item { SectionHeader("More") }
        item {
            GlassCard(spacing = 4.dp, padding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)) {
                ListRow("Weekly report", onClick = { go.to(Routes.REPORT) }, leading = { IconBadge(FitIcons.Chart, Fit.accent, size = 40.dp) }, trailing = { Chevron() })
                ListRow("Orders", onClick = { go.to(Routes.ORDERS) }, leading = { IconBadge(FitIcons.Package, Fit.colors.iris, size = 40.dp) }, trailing = { Chevron() })
                ListRow("Watch and health", onClick = { go.to(Routes.HEALTH) }, leading = { IconBadge(FitIcons.Watch, Fit.colors.tide, size = 40.dp) }, trailing = { Chevron() })
                ListRow("Settings", onClick = { go.to(Routes.SETTINGS) }, leading = { IconBadge(FitIcons.Settings, Fit.colors.textMuted, size = 40.dp) }, trailing = { Chevron() })
            }
        }
        item { GlassButton("Sign out", { leaving = true }, Modifier.fillMaxWidth(), ButtonKind.Glass, FitIcons.LogOut) }
    }
}

@Composable
fun SettingsScreen(go: Navigator, vm: SettingsViewModel = hiltViewModel(), updates: UpdateViewModel = hiltViewModel()) {
    val update by updates.state.collectAsStateWithLifecycle()
    var updating by rememberSaveable { mutableStateOf(false) }
    val s by vm.settings.collectAsStateWithLifecycle()
    val tier = LocalGlassTier.current
    FitScreen(
        Pillar.Home,
        "Settings",
        onBack = go::back,
        overlay = { UpdateSheet(updating, update, updates::download, { updating = false; updates.postpone() }, { updating = false }) },
    ) {
        item { SectionHeader("App") }
        item { VersionCard(update, updates.current, updates::check) { updating = true } }
        item { SectionHeader("Theme") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                ThemeChoice.entries.forEach { t -> GlassChip(t.label, s.theme == t, { vm.change { it.copy(theme = t) } }, icon = when (t) { ThemeChoice.Dark -> FitIcons.Moon; ThemeChoice.Light -> FitIcons.Sun; ThemeChoice.System -> null }) }
            }
        }
        item { SectionHeader("Glass effect") }
        items(GlassQuality.entries.size) { i ->
            val q = GlassQuality.entries[i]
            val on = s.glass == q
            GlassCard(onClick = { vm.change { it.copy(glass = q) } }, tint = if (on) Fit.accent.copy(alpha = 0.16f) else Color.Transparent, padding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)) {
                ListRow(q.label, detail = q.detail, trailing = { if (on) Icon(FitIcons.Check, "Selected", Modifier.size(22.dp), tint = Fit.accent) })
            }
        }
        item {
            Text(
                "This phone is showing ${when (tier) { GlassTier.Refract -> "full glass"; GlassTier.Frost -> "blur only"; GlassTier.Plain -> "the simple look" }}.",
                style = Fit.type.bodySmall, color = Fit.colors.textMuted,
            )
        }
        item { SectionHeader("Training and orders") }
        item {
            GlassCard {
                ToggleRow("Form coach voice", "Says reps and corrections out loud", s.voiceCues, { on -> vm.change { it.copy(voiceCues = on) } })
                ToggleRow("Workout reminders", "Sent once notifications are connected", s.workoutReminders, { on -> vm.change { it.copy(workoutReminders = on) } })
                ToggleRow("Order updates", "Sent once notifications are connected", s.orderAlerts, { on -> vm.change { it.copy(orderAlerts = on) } })
            }
        }
        item { SectionHeader("Privacy") }
        item {
            GlassCard {
                ToggleRow("Offer location sharing on shared runs", "Starts switched on when you run with friends. You can still turn it off each time.", s.shareRunsByDefault, { on -> vm.change { it.copy(shareRunsByDefault = on) } })
                ListRow("Camera", detail = "Form coach reads pictures on this phone. They are never saved or sent.", leading = { IconBadge(FitIcons.Shield, Fit.colors.positive, size = 40.dp) })
            }
        }
    }
}
