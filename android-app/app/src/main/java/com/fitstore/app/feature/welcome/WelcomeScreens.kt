package com.fitstore.app.feature.welcome

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitstore.app.core.data.AuthStep
import com.fitstore.app.core.data.SampleExercises
import com.fitstore.app.core.designsystem.ButtonKind
import com.fitstore.app.core.designsystem.CardShape
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.FitScreen
import com.fitstore.app.core.designsystem.GlassButton
import com.fitstore.app.core.designsystem.GlassCard
import com.fitstore.app.core.designsystem.GlassChip
import com.fitstore.app.core.designsystem.GlassField
import com.fitstore.app.core.designsystem.GlassIconButton
import com.fitstore.app.core.designsystem.GlassStage
import com.fitstore.app.core.designsystem.Hairline
import com.fitstore.app.core.designsystem.ListRow
import com.fitstore.app.core.designsystem.MapCanvas
import com.fitstore.app.core.designsystem.MapMarker
import com.fitstore.app.core.designsystem.PillShape
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.PoseFigure
import com.fitstore.app.core.designsystem.ProductArt
import com.fitstore.app.core.designsystem.RulerPicker
import com.fitstore.app.core.designsystem.SampleNote
import com.fitstore.app.core.designsystem.SectionHeader
import com.fitstore.app.core.designsystem.Space
import com.fitstore.app.core.designsystem.restingGlass
import com.fitstore.app.core.domain.BodyProgress
import com.fitstore.app.core.domain.cmOf
import com.fitstore.app.core.domain.feetInches
import com.fitstore.app.core.domain.inchesOf
import com.fitstore.app.core.model.Diet
import com.fitstore.app.core.model.Goal
import com.fitstore.app.core.model.MapPoint
import com.fitstore.app.core.model.ProductShape
import com.fitstore.app.core.model.Profile
import com.fitstore.app.feature.body.BothSides
import kotlinx.coroutines.launch

/** Only a picture for the welcome page. */
private val PictureRoute = listOf(.22f to .78f, .15f to .55f, .24f to .32f, .46f to .20f, .70f to .27f, .84f to .48f, .74f to .70f, .52f to .80f, .30f to .82f).map { (x, y) -> MapPoint(x, y) }

@Composable
fun WelcomeFlow(step: AuthStep) {
    var intro by rememberSaveable { mutableStateOf(true) }
    val vm: WelcomeViewModel = hiltViewModel()
    AnimatedContent(if (step == AuthStep.NeedsProfile) 2 else if (intro) 0 else 1, label = "welcome") { page ->
        when (page) {
            0 -> IntroScreen(onStart = { vm.mode(true); intro = false }, onSignIn = { vm.mode(false); intro = false })
            1 -> AuthScreen(vm) { intro = true }
            else -> SetupScreen(vm)
        }
    }
}

private data class IntroPage(val pillar: Pillar, val title: String, val detail: String)

private val IntroPages = listOf(
    IntroPage(Pillar.Train, "Train with a coach that watches your form", "Your camera follows your joints, counts your reps and tells you what to fix. Video never leaves your phone."),
    IntroPage(Pillar.Run, "Run together, wherever you are", "Pick a route, invite friends and see each other move along the map."),
    IntroPage(Pillar.Store, "A store that knows your week", "Your training and meals decide what we suggest, and we always tell you why."),
)

@Composable
private fun IntroScreen(onStart: () -> Unit, onSignIn: () -> Unit) {
    val pager = rememberPagerState { IntroPages.size }
    val scope = rememberCoroutineScope()
    val page = IntroPages[pager.currentPage]
    GlassStage(
        pillar = page.pillar,
        behind = {
            Column(Modifier.fillMaxSize().systemBarsPadding().padding(bottom = 196.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("FitStore", Modifier.padding(top = 20.dp), style = Fit.type.titleLarge, color = Fit.colors.text)
                HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { i ->
                    Column(
                        Modifier.fillMaxSize().padding(horizontal = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(Space.m, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.weight(1f, fill = false).widthIn(max = 340.dp).fillMaxWidth(), contentAlignment = Alignment.Center) { IntroPicture(i) }
                        Text(IntroPages[i].title, Modifier.widthIn(max = 480.dp).fillMaxWidth().semantics { heading() }, style = Fit.type.headlineLarge, color = Fit.colors.text)
                        Text(IntroPages[i].detail, Modifier.widthIn(max = 480.dp).fillMaxWidth(), style = Fit.type.bodyLarge, color = Fit.colors.textMuted)
                    }
                }
            }
        },
    ) {
        Column(
            Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(Space.gutter).widthIn(max = 480.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 4.dp)) {
                IntroPages.indices.forEach { i ->
                    val on = i == pager.currentPage
                    Box(Modifier.height(6.dp).width(if (on) 26.dp else 6.dp).clip(PillShape).background(if (on) Fit.accent else Fit.colors.textMuted.copy(alpha = 0.4f)))
                }
            }
            if (pager.currentPage < IntroPages.lastIndex) {
                GlassButton("Next", { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }, Modifier.fillMaxWidth())
            } else {
                GlassButton("Create my account", onStart, Modifier.fillMaxWidth())
            }
            GlassButton("I already have an account", onSignIn, Modifier.fillMaxWidth(), ButtonKind.Glass)
        }
    }
}

@Composable
private fun IntroPicture(page: Int) {
    val shape = CardShape
    when (page) {
        0 -> Box(Modifier.size(280.dp).restingGlass(shape), contentAlignment = Alignment.Center) { PoseFigure(SampleExercises.first { it.id == "squat" }, Modifier.size(260.dp), name = "a squat") }
        1 -> Box(Modifier.size(280.dp).restingGlass(shape)) {
            MapCanvas(PictureRoute, "A run route with two friends on it", done = 0.55f, markers = listOf(MapMarker(0.55f, Fit.accent, "ME", true), MapMarker(0.43f, Color(0xFFFFA36B), "AR"), MapMarker(0.66f, Color(0xFFA9D65C), "KS")))
        }
        else -> Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            Box(Modifier.size(130.dp, 170.dp).restingGlass(shape), contentAlignment = Alignment.Center) { ProductArt(ProductShape.Tub, Color(0xFFB08BFF), Modifier.size(110.dp)) }
            Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
                Box(Modifier.size(130.dp, 100.dp).restingGlass(shape), contentAlignment = Alignment.Center) { ProductArt(ProductShape.Shoe, Color(0xFF4DA8FF), Modifier.size(88.dp)) }
                Box(Modifier.size(130.dp, 100.dp).restingGlass(shape), contentAlignment = Alignment.Center) { ProductArt(ProductShape.Bottle, Color(0xFF39B5C9), Modifier.size(84.dp)) }
            }
        }
    }
}

@Composable
private fun AuthScreen(vm: WelcomeViewModel, onBack: () -> Unit) {
    val f by vm.form.collectAsStateWithLifecycle()
    BackHandler(onBack = onBack)
    FitScreen(Pillar.Home, if (f.creating) "Create account" else "Sign in", onBack = onBack) {
        item {
            Text(if (f.creating) "Let's set you up" else "Welcome back", Modifier.padding(top = 8.dp, bottom = 4.dp), style = Fit.type.headlineLarge, color = Fit.colors.text)
        }
        if (f.creating) {
            item {
                GlassField(
                    f.name, vm::name, "Your name", hint = "Full name", icon = FitIcons.User, error = f.nameError, onBlur = vm::checkName,
                    keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                )
            }
        }
        item {
            GlassField(
                f.email, vm::email, "Email", hint = "name@example.com", icon = FitIcons.Mail, error = f.emailError, onBlur = vm::checkEmail,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            )
        }
        item {
            GlassField(
                f.password, vm::password, "Password", hint = "At least ${AuthRules.MIN_PASSWORD} characters", icon = FitIcons.Lock, error = f.passwordError, secret = true,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                actions = KeyboardActions(onDone = { vm.submit() }),
            )
        }
        f.problem?.let { item { Text(it, style = Fit.type.bodyMedium, color = Fit.colors.danger) } }
        item {
            GlassButton(
                when { f.busy -> "One moment"; f.creating -> "Create account"; else -> "Sign in" },
                vm::submit, Modifier.fillMaxWidth().padding(top = Space.s), busy = f.busy,
            )
        }
        item {
            GlassButton(if (f.creating) "Sign in instead" else "Create an account instead", { vm.mode(!f.creating) }, Modifier.fillMaxWidth(), ButtonKind.Glass)
        }
        item { SampleNote("Accounts stay on this phone until the server is connected. Any valid email works, and passwords are not saved.") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetupScreen(vm: WelcomeViewModel) {
    val p by vm.profile.collectAsStateWithLifecycle()
    FitScreen(
        Pillar.Home,
        "Your plan",
        bottomAction = { GlassButton("Start with this plan", vm::finish, Modifier.weight(1f)) },
    ) {
        item { Text("Hi ${p.firstName}. A few quick answers set your daily targets.", style = Fit.type.bodyLarge, color = Fit.colors.textMuted) }
        item { SectionHeader("What do you want most?") }
        items(Goal.entries.size) { i ->
            val goal = Goal.entries[i]
            val on = p.goal == goal
            GlassCard(onClick = { vm.change(p.copy(goal = goal)) }, tint = if (on) Fit.accent.copy(alpha = 0.18f) else Color.Transparent, padding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)) {
                ListRow(goal.label, detail = goal.detail, trailing = { if (on) Icon(FitIcons.Check, "Selected", Modifier.size(22.dp), tint = Fit.accent) })
            }
        }
        item { SectionHeader("Your body") }
        item { BodyCard(p, vm::change, live = true) }
        item {
            GlassCard {
                Text("Your goal body at ${p.goalKg} kg", style = Fit.type.titleLarge, color = Fit.colors.text)
                BothSides(BodyProgress.goal(p))
            }
        }
        item { SectionHeader("How do you eat?") }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                Diet.entries.forEach { GlassChip(it.label, p.diet == it, { vm.change(p.copy(diet = it)) }) }
            }
        }
        item {
            val t = p.targets
            GlassCard(Modifier.padding(top = Space.m), tint = Fit.accent.copy(alpha = 0.10f)) {
                Text("Your daily targets", style = Fit.type.titleLarge, color = Fit.colors.text)
                Text("${t.calories} kcal, ${t.protein} g protein and ${t.moveCalories} kcal of movement. You can change your answers any time in your profile.", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
            }
        }
    }
}

/**
 * Each measurement shows only its value until Edit is tapped. The ruler then opens and the same button confirms.
 * With [live], values are also kept while the ruler moves, so moving on from sign-up without confirming loses nothing.
 */
@Composable
fun BodyCard(p: Profile, onChange: (Profile) -> Unit, live: Boolean = false) {
    GlassCard(spacing = Space.m) {
        Measure("Weight", p.weightKg, { "$it kg" }, live, { onChange(p.copy(weightKg = it)) }) { value, pick ->
            RulerPicker(value, 35..200, "Weight", { "$it kilograms" }, pick) { if (it % 5 == 0) "$it" else null }
        }
        Hairline()
        Measure(
            "Height",
            p.heightCm,
            { if (p.heightInFeet) feetInches(inchesOf(it)) else "$it cm" },
            live,
            { onChange(p.copy(heightCm = it)) },
            options = {
                GlassChip("ft", p.heightInFeet, { onChange(p.copy(heightInFeet = true)) })
                GlassChip("cm", !p.heightInFeet, { onChange(p.copy(heightInFeet = false)) })
            },
        ) { value, pick ->
            key(p.heightInFeet) {
                if (p.heightInFeet) {
                    RulerPicker(inchesOf(value), 51..87, "Height", ::feetInches, { pick(cmOf(it)) }, spacing = 18.dp) {
                        if (it % 12 == 0) "${it / 12} ft" else if (it % 3 == 0) "${it % 12}" else null
                    }
                } else {
                    RulerPicker(value, 130..221, "Height", { "$it centimetres" }, pick) { if (it % 5 == 0) "$it" else null }
                }
            }
        }
        Hairline()
        // Sign-up has no earlier weight to compare with. Later, a new target starts its progress from today.
        Measure("Target weight", p.goalKg, { "$it kg" }, live, { onChange(p.copy(targetKg = it, startKg = p.weightKg)) }) { value, pick ->
            key(p.lowestTargetKg) { RulerPicker(value, p.lowestTargetKg..200, "Target weight", { "$it kilograms" }, pick) { if (it % 5 == 0) "$it" else null } }
        }
        Hairline()
        Measure("Training days", p.trainingDays, { if (it == 1) "1 day a week" else "$it days a week" }, live, { onChange(p.copy(trainingDays = it)) }) { value, pick ->
            RulerPicker(value, 1..7, "Training days", { "$it a week" }, pick, spacing = 48.dp) { "$it" }
        }
    }
}

@Composable
private fun Measure(
    label: String,
    saved: Int,
    show: (Int) -> String,
    live: Boolean,
    onSave: (Int) -> Unit,
    options: @Composable RowScope.() -> Unit = {},
    ruler: @Composable (value: Int, pick: (Int) -> Unit) -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf(saved) }
    val value = if (editing) draft else saved
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            Column(Modifier.weight(1f)) {
                Text(label, style = Fit.type.labelMedium, color = Fit.colors.textMuted)
                Text(show(value), style = Fit.type.headlineMedium, color = Fit.colors.text)
            }
            if (editing) options()
            GlassIconButton(
                if (editing) FitIcons.Check else FitIcons.Pencil,
                if (editing) "Confirm ${label.lowercase()}" else "Edit ${label.lowercase()}",
                {
                    if (editing) onSave(draft) else draft = saved
                    editing = !editing
                },
                size = 44.dp,
                floating = false,
                tint = if (editing) Fit.colors.onAccent else Color.Unspecified,
                fill = if (editing) Fit.accent else Color.Transparent,
            )
        }
        AnimatedVisibility(editing) {
            Box(Modifier.padding(top = Space.m)) {
                ruler(value) {
                    draft = it
                    if (live) onSave(it)
                }
            }
        }
    }
}
