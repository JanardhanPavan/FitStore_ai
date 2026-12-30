package com.fitstore.app.feature.coach

import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitstore.app.core.designsystem.Bar
import com.fitstore.app.core.designsystem.BarChart
import com.fitstore.app.core.designsystem.ButtonKind
import com.fitstore.app.core.designsystem.DarkFitColors
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.FitScreen
import com.fitstore.app.core.designsystem.GlassButton
import com.fitstore.app.core.designsystem.Tag
import com.fitstore.app.core.designsystem.GlassCard
import com.fitstore.app.core.designsystem.GlassIconButton
import com.fitstore.app.core.designsystem.GlassStage
import com.fitstore.app.core.designsystem.IconBadge
import com.fitstore.app.core.designsystem.LocalFitColors
import com.fitstore.app.core.designsystem.LocalPhysique
import com.fitstore.app.core.designsystem.ListRow
import com.fitstore.app.core.designsystem.MuscleKey
import com.fitstore.app.core.designsystem.PillShape
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.PoseFigure
import com.fitstore.app.core.designsystem.SampleNote
import com.fitstore.app.core.designsystem.SectionHeader
import com.fitstore.app.core.designsystem.Space
import com.fitstore.app.core.designsystem.Stat
import com.fitstore.app.core.designsystem.StatRow
import com.fitstore.app.core.designsystem.drawMannequin
import com.fitstore.app.core.designsystem.drawSkeleton
import com.fitstore.app.core.designsystem.floatingGlass
import com.fitstore.app.core.domain.CoachPhase
import com.fitstore.app.core.domain.clock
import com.fitstore.app.navigation.Navigator
import java.util.Locale

@Composable
fun CoachScreen(go: Navigator, vm: CoachViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    when (s.mode) {
        CoachMode.Intro -> CoachIntro(go, vm, s)
        // Always dark: the panels sit on a camera picture, whatever the app theme is.
        CoachMode.Camera, CoachMode.Demo -> CompositionLocalProvider(LocalFitColors provides DarkFitColors) { CoachLive(vm, s) }
        CoachMode.Summary -> CoachSummary(go, vm, s)
    }
}

@Composable
private fun CoachIntro(go: Navigator, vm: CoachViewModel, s: CoachState) {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) vm.begin(CoachMode.Camera) else vm.denied() }
    FitScreen(
        Pillar.Train,
        "Form coach",
        onBack = go::back,
        bottomAction = {
            GlassButton("Watch demo", { vm.begin(CoachMode.Demo) }, Modifier.weight(1f), ButtonKind.Glass)
            GlassButton("Start camera", {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) vm.begin(CoachMode.Camera) else ask.launch(Manifest.permission.CAMERA)
            }, Modifier.weight(1f))
        },
    ) {
        item { Text(vm.exercise.name, style = Fit.type.headlineLarge, color = Fit.colors.text) }
        item { GlassCard { PoseFigure(vm.exercise, Modifier.align(Alignment.CenterHorizontally).size(240.dp)); MuscleKey(vm.exercise) } }
        s.problem?.let { item { GlassCard(tint = Fit.colors.danger.copy(alpha = 0.12f)) { Text(it, style = Fit.type.bodyMedium, color = Fit.colors.text) } } }
        item { SectionHeader("Set up your phone") }
        item {
            GlassCard {
                ListRow("Stand side on", detail = "Turn your shoulder to the phone so it sees every bend", leading = { IconBadge(FitIcons.User, Fit.accent) })
                ListRow("Fit your whole body in", detail = "About two metres away, phone at knee to hip height", leading = { IconBadge(FitIcons.Scan, Fit.accent) })
                ListRow("Your video stays here", detail = "Pictures are read on this phone and never saved or sent", leading = { IconBadge(FitIcons.Shield, Fit.accent) })
            }
        }
        item { Text("This is coaching, not medical advice. Stop if something hurts.", style = Fit.type.bodySmall, color = Fit.colors.textMuted) }
    }
}

@Composable
private fun CoachLive(vm: CoachViewModel, s: CoachState) {
    val voice by vm.voice.collectAsStateWithLifecycle(true)
    val r = s.reading
    val c = Fit.colors
    BackHandler { vm.finish() }
    KeepScreenOn()
    LightStatusIcons()
    Voice(voice, r.cue, if (vm.exercise.timed) r.holdSeconds / 10 * 10 else r.reps, r.phase)
    val haptics = LocalHapticFeedback.current
    // A buzz when a set ticks itself off in the workout.
    LaunchedEffect(s.setsTicked) { if (s.setsTicked > 0) haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
    GlassStage(
        Pillar.Train,
        behind = {
            if (s.mode == CoachMode.Camera) {
                PoseCamera(s.frontCamera, vm::onPose, vm::cameraFailed, Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.45f), 0.25f to Color.Transparent, 0.65f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f))))
            }
            val measurer = rememberTextMeasurer()
            val degrees = Fit.type.titleLarge.copy(color = Color.White)
            val demo = s.mode == CoachMode.Demo
            val physique = LocalPhysique.current
            Canvas(Modifier.fillMaxSize().semantics { contentDescription = if (demo) "Demo figure with tracked joints" else "Your tracked joints" }) {
                val side = size.minDimension * 1.08f
                val area = if (demo) Rect(Offset((size.width - side) / 2, (size.height - side) / 2 - size.height * 0.115f), Size(side, side)) else Rect(Offset.Zero, size)
                if (demo) drawRoom()
                s.pose?.let { pose ->
                    if (demo) drawMannequin(pose, vm.exercise, physique, c.ember, dark = true, area.topLeft, side)
                    drawSkeleton(
                        if (demo) pose.copy(joints = pose.joints.filterKeys { !it.name.endsWith("R") }) else pose,
                        line = c.ember, good = c.positive, warn = c.danger, flagged = r.flagged,
                        mirrored = !demo && s.frontCamera, angleAt = vm.watched, text = measurer, textStyle = degrees, area = area,
                    )
                }
            }
        },
    ) {
        Row(Modifier.align(Alignment.TopCenter).systemBarsPadding().padding(14.dp).widthIn(max = 640.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            GlassIconButton(FitIcons.Close, "End session", vm::finish)
            Column(Modifier.weight(1f).floatingGlass(RoundedCornerShape(24.dp)).padding(horizontal = 18.dp, vertical = 10.dp)) {
                Text(vm.exercise.name, style = Fit.type.titleMedium, color = c.text, maxLines = 1)
                Text(if (s.mode == CoachMode.Demo) "Demo, ${clock(s.seconds)}" else clock(s.seconds), style = Fit.type.labelMedium, color = c.textMuted)
            }
            GlassIconButton(if (voice) FitIcons.Volume else FitIcons.Mute, if (voice) "Turn voice off" else "Turn voice on", vm::toggleVoice)
            if (s.mode == CoachMode.Camera) GlassIconButton(FitIcons.Flip, "Switch camera", vm::flip)
        }
        if (!vm.exercise.timed && r.phase != CoachPhase.FindingYou) DepthGauge(r.depth, Modifier.align(Alignment.CenterEnd).padding(end = 18.dp))
        Column(
            Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(14.dp).widthIn(max = 640.dp).fillMaxWidth().floatingGlass(RoundedCornerShape(34.dp)).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            s.set?.let { Tag(it, icon = FitIcons.Check) }
            val cueColor by animateColorAsState(if (r.good) c.positive else c.warning, label = "cue")
            Text(r.cue, Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, style = Fit.type.headlineSmall, color = cueColor)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Column {
                    Text(if (vm.exercise.timed) clock(r.holdSeconds) else "${r.reps}", style = Fit.type.displayLarge, color = c.text)
                    Text(if (vm.exercise.timed) "Good hold" else "Reps", style = Fit.type.labelMedium, color = c.textMuted)
                }
                Stat(r.lastScore?.toString() ?: "--", "Form score", Modifier.weight(1f), unit = "/ 100")
                GlassButton("Finish", vm::finish)
            }
        }
    }
}

/** A dim room behind the demo figure, where the camera picture would be. */
private fun DrawScope.drawRoom() {
    val floor = size.height * 0.628f
    drawRect(Brush.verticalGradient(listOf(Color(0xFF17151C), Color(0xFF3A322F)), endY = floor), size = Size(size.width, floor))
    drawRect(Brush.verticalGradient(listOf(Color(0xFF2B2525), Color(0xFF110F14)), startY = floor, endY = size.height), Offset(0f, floor), Size(size.width, size.height - floor))
    val window = Color(0x1AFFD6AA)
    drawRect(window, Offset(size.width * 0.08f, size.height * 0.15f), Size(size.width * 0.26f, size.height * 0.24f))
    drawRect(window, Offset(size.width * 0.70f, size.height * 0.20f), Size(size.width * 0.18f, size.height * 0.34f))
}

/** Fills as you go down. The mark is the depth a rep needs. */
@Composable
private fun DepthGauge(depth: Float, modifier: Modifier) {
    val level by animateFloatAsState(depth, label = "depth")
    val color = if (level >= 0.98f) Fit.colors.positive else Fit.accent
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.width(18.dp).height(190.dp).floatingGlass(PillShape).padding(4.dp), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(level.coerceIn(0.05f, 1f)).clip(PillShape).background(color))
        }
        Text("Depth", style = Fit.type.labelSmall, color = Fit.colors.text)
    }
}

@Composable
private fun CoachSummary(go: Navigator, vm: CoachViewModel, s: CoachState) {
    val r = s.reading
    val count = if (vm.exercise.timed) r.holdSeconds else r.reps
    FitScreen(
        Pillar.Train,
        "Coaching summary",
        onBack = go::back,
        bottomAction = {
            GlassButton("Go again", { vm.begin(if (vm.isDemo) CoachMode.Demo else CoachMode.Camera) }, Modifier.weight(1f), ButtonKind.Glass)
            GlassButton("Done", go::back, Modifier.weight(1f))
        },
    ) {
        item { Text(if (count == 0) "No full reps this time" else "Nice work", style = Fit.type.headlineLarge, color = Fit.colors.text) }
        item {
            GlassCard(tint = Fit.accent.copy(alpha = 0.12f)) {
                Text(vm.exercise.name, style = Fit.type.titleMedium, color = Fit.colors.textMuted)
                StatRow {
                    Stat(if (vm.exercise.timed) clock(count) else "$count", if (vm.exercise.timed) "Good hold" else "Reps", Modifier.weight(1f), large = true)
                    Stat("${r.averageScore}", "Average form", Modifier.weight(1f), unit = "/ 100", large = true)
                    Stat(clock(s.seconds), "Time", Modifier.weight(1f))
                }
            }
        }
        if (r.scores.isNotEmpty() && !vm.exercise.timed) {
            item { SectionHeader("Rep by rep") }
            item {
                GlassCard {
                    val last = r.scores.takeLast(10)
                    BarChart(last.mapIndexed { i, v -> Bar("${r.scores.size - last.size + i + 1}", v.toFloat(), "$v") }, "Form score for each rep", height = 120.dp)
                }
            }
        }
        item {
            when {
                count == 0 -> Text("Go a little deeper and straighten up fully, so each rep counts.", style = Fit.type.bodyLarge, color = Fit.colors.textMuted)
                r.averageScore < 80 -> Text("Slow each rep down and follow the cues. Form first, then more reps.", style = Fit.type.bodyLarge, color = Fit.colors.textMuted)
                else -> Text("Your form held up well. Add a rep or two next time.", style = Fit.type.bodyLarge, color = Fit.colors.textMuted)
            }
        }
        item { SampleNote(if (vm.isDemo) "This was the demo figure, so nothing was added to your history." else if (count > 0 && vm.inWorkout) "Your sets were filled in and ticked in your workout." else if (count > 0) "Saved to your recent sessions." else "Nothing was saved.") }
    }
}

@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

/** White clock and battery over the dark picture, back to the theme's own on leaving. */
@Composable
private fun LightStatusIcons() {
    val view = LocalView.current
    val activity = LocalActivity.current
    DisposableEffect(activity, view) {
        val bars = activity?.window?.let { WindowCompat.getInsetsController(it, view) }
        val before = bars?.isAppearanceLightStatusBars ?: false
        bars?.isAppearanceLightStatusBars = false
        onDispose { bars?.isAppearanceLightStatusBars = before }
    }
}

private class Speaker(context: Context) {
    private var ready = false
    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { ready = it == TextToSpeech.SUCCESS }
    fun say(text: String, interrupt: Boolean) {
        if (!ready) return
        tts.language = Locale.getDefault()
        tts.speak(text, if (interrupt) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, text)
    }
    fun close() = tts.shutdown()
}

/** Says each new count at once, and a new cue at most every few seconds. */
@Composable
private fun Voice(on: Boolean, cue: String, count: Int, phase: CoachPhase) {
    val context = LocalContext.current
    val speaker = remember { Speaker(context) }
    val lastCue = remember { longArrayOf(0L) }
    DisposableEffect(speaker) { onDispose { speaker.close() } }
    LaunchedEffect(count) { if (on && count > 0) speaker.say("$count", true) }
    LaunchedEffect(cue, phase) {
        val now = System.currentTimeMillis()
        if (on && now - lastCue[0] > 3500) {
            lastCue[0] = now
            speaker.say(cue, false)
        }
    }
}
