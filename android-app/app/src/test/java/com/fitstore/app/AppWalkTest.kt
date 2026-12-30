package com.fitstore.app

import android.content.Intent
import android.os.Looper
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.fitstore.app.core.data.LocalBodyRepository
import com.fitstore.app.core.data.LocationAccess
import com.fitstore.app.core.data.RunFile
import com.fitstore.app.core.data.SamplePlans
import com.fitstore.app.core.data.ThemeChoice
import com.fitstore.app.core.designsystem.GlassQuality
import com.fitstore.app.core.model.GeoPoint
import com.fitstore.app.core.model.Place
import com.fitstore.app.core.model.RunPlan
import com.fitstore.app.core.model.SessionExercise
import com.fitstore.app.core.model.SetEntry
import com.fitstore.app.core.model.WorkoutSession
import com.github.takahirom.roborazzi.captureRoboImage
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Uses the real app from sign up to every screen, the way a person would. */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = HiltTestApplication::class, sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class AppWalkTest {
    // Before the rules open the app, because it looks for updates straight away.
    init { FakeReleases.reset() }

    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()
    private var folder = "dark"

    private fun snap(name: String) {
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_200)
        rule.onAllNodes(isRoot()).onFirst().captureRoboImage("build/screens/$folder/$name.png")
    }

    private fun see(matcher: SemanticsMatcher) = rule.waitUntilAtLeastOneExists(matcher, 8_000)
    private fun see(text: String) = see(hasText(text))

    /** Finds a control by its text or description, scrolling the screen to it when needed. */
    private fun tap(label: String) = tap(hasText(label) or hasContentDescription(label))

    private fun tap(matcher: SemanticsMatcher) {
        val target = matcher and hasClickAction()
        if (rule.onAllNodes(target).fetchSemanticsNodes().isEmpty()) {
            rule.waitForIdle()
            val lists = rule.onAllNodes(hasScrollAction())
            for (i in lists.fetchSemanticsNodes().indices) {
                if (runCatching { lists[i].performScrollToNode(target) }.isSuccess) break
            }
        }
        see(target)
        runCatching { rule.onAllNodes(target).onFirst().performScrollTo() }
        rule.onAllNodes(target).onFirst().performClick()
        rule.waitForIdle()
    }

    private fun back() = tap("Go back")

    @Before
    fun signUp() {
        snap("01-welcome")
        tap("Next")
        rule.waitForIdle()
        tap("Next")
        rule.waitForIdle()
        tap("Create my account")
        tap("Create account")
        see("Use an email like name@example.com")
        val fields = rule.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("Test Runner")
        fields[1].performTextInput("test@example.com")
        fields[2].performTextInput("a-long-password")
        snap("02-sign-up")
        tap("Create account")
        see("Start with this plan")
        snap("03-plan")
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("How do you eat?"))
        see("Your goal body at 73 kg")
        snap("03b-goal-body")
        tap("Start with this plan")
        see("Today's workout")
    }

    /** Lets timers inside the app run on. */
    private fun pass(ms: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
        rule.waitForIdle()
    }

    @Test
    fun bodyRulers() {
        tap("Profile")
        see("Daily targets")
        val page = rule.onAllNodes(hasScrollAction()).onFirst()
        page.performScrollToNode(hasText("Training days"))
        see("70 kg")
        see("5 ft 8 in")
        for (what in listOf("Weight", "Height", "Target weight", "Training days")) rule.onAllNodes(hasContentDescription(what)).assertCountEquals(0)
        snap("36-body")

        fun swipe(what: String) {
            rule.onNodeWithContentDescription(what).performTouchInput { swipeLeft(startX = centerX + 100f, endX = centerX - 100f, durationMillis = 400) }
            rule.waitForIdle()
        }
        // Edit opens only its own ruler, and switching units keeps the same height.
        tap("Edit height")
        rule.onAllNodes(hasContentDescription("Weight")).assertCountEquals(0)
        snap("37-body-edit")
        tap("cm")
        see("172 cm")
        tap("ft")
        see("5 ft 8 in")
        swipe("Height")
        rule.onAllNodes(hasText("5 ft 8 in")).assertCountEquals(0)
        tap("Confirm height")
        rule.onAllNodes(hasContentDescription("Height")).assertCountEquals(0)
        rule.onAllNodes(hasText("5 ft 8 in")).assertCountEquals(0)

        // Nothing is saved until it is confirmed.
        tap("Edit weight")
        swipe("Weight")
        rule.onAllNodes(hasText("70 kg")).assertCountEquals(0)
        back()
        tap("Profile")
        see("70 kg")

        tap("Edit weight")
        rule.onNodeWithContentDescription("Weight").performSemanticsAction(SemanticsActions.SetProgress) { it(82f) }
        see("82 kg")
        // Dragging up and down over a ruler scrolls the page and leaves the value alone.
        rule.onNodeWithContentDescription("Weight").performTouchInput { swipeUp(startY = centerY, endY = centerY - 150f) }
        rule.waitForIdle()
        see("82 kg")
        tap("Confirm weight")
        back()
        tap("Profile")
        see("82 kg")
        snap("38-body-changed")
    }

    @Test
    fun updates() {
        // Nothing new yet: no card on Home, and Settings says so.
        rule.onAllNodes(hasText("is out", substring = true)).assertCountEquals(0)
        tap("Profile")
        tap("Settings")
        see("You have the newest version")
        FakeReleases.offline = true
        tap("Check")
        see(hasText("Couldn't reach GitHub", substring = true))

        FakeReleases.reset()
        FakeReleases.list = "[${release("FitStore-9.0.0")}]"
        tap("Check")
        see("FitStore 9.0.0 is out")
        snap("39-settings-update")
        back()
        back()
        see("FitStore 9.0.0 is out")
        snap("40-home-update")

        tap("FitStore 9.0.0 is out")
        see("What's new")
        rule.onAllNodes(hasText("Install")).assertCountEquals(0)
        snap("41-update-sheet")
        // A damaged file is refused and explained.
        FakeReleases.file = sampleApk.copyOf(5_000)
        tap(hasText("Download update", substring = true))
        see(hasText("damaged", substring = true))
        FakeReleases.file = sampleApk
        tap(hasText("Download update", substring = true))
        see("Install now")
        snap("42-update-ready")
        tap("Install now")
        val sent = shadowOf(rule.activity).nextStartedActivity
        assertEquals("application/vnd.android.package-archive", sent.type)
        assertEquals("content://com.fitstore.app.updates/updates/FitStore-9.0.0.apk", sent.dataString)
        assertTrue(sent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test
    fun updateLater() {
        FakeReleases.list = "[${release("FitStore-9.0.0")}]"
        tap("Profile")
        tap("Settings")
        tap("Check")
        tap("Update")
        tap("Later")
        back()
        back()
        see("Today's workout")
        rule.onAllNodes(hasText("FitStore 9.0.0 is out")).assertCountEquals(0)
    }

    @Test
    fun workouts() {
        snap("04-home")
        see("Plan your week")
        tap("Train")
        see("Your week")
        snap("05-train")
        // Today becomes chest and triceps, and Home shows it.
        val today = java.time.LocalDate.now().dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)
        // The week is one small block. Its button opens all seven days.
        rule.onAllNodes(hasText("Monday") and hasClickAction()).assertCountEquals(0)
        tap("Set workout")
        see("Sunday")
        snap("05a-week-sheet")
        tap(today)
        tap("Chest and triceps")
        snap("05b-day-sheet")
        tap("Done")
        see("Sunday")
        tap("Done")
        rule.onAllNodes(hasText("Sunday")).assertCountEquals(0)
        see(hasText("1 training day", substring = true))
        snap("05c-week-block")
        see("See today's workout")
        tap("Home")
        see("Chest and triceps")
        tap("Train")
        tap("Lower body strength")
        snap("06-plan-sheet")
        tap("Start lower body strength")
        see("0/17")
        snap("07-session")
        tap("Mark set 1 done")
        see("1/17")
        see("Rest")
        snap("08-rest")
        tap("Skip rest")
        tap("Finish")
        tap("Finish and see report")
        see("Session report")
        snap("09-session-report")
        tap("Done")
        tap("Find an exercise")
        see("Exercise library")
        snap("10-library")
        tap("Goblet squat")
        snap("11-exercise")
    }

    /** Steps through an animation and saves some of its frames. */
    private fun film(name: String, frames: Int, step: Long = 50, start: () -> Unit) {
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        start()
        for (i in 0 until frames) {
            rule.mainClock.advanceTimeBy(step)
            rule.onAllNodes(isRoot()).onFirst().captureRoboImage("build/screens/film/$name-${"%02d".format(i)}.png")
        }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
    }

    @Test
    fun glassOpenings() {
        tap("Train")
        see("Set workout")
        fun press(label: String) = rule.onAllNodes((hasText(label) or hasContentDescription(label)) and hasClickAction()).onFirst().performClick()
        film("week-open", 16) { press("Set workout") }
        see("Sunday")
        film("week-close", 14) { press("Done") }
        rule.onAllNodes(hasText("Sunday")).assertCountEquals(0)
        film("tab", 14) { press("Food") }
        tap("Home")
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Calories burned in workouts", substring = true))
        film("screen-open", 12) { rule.onAllNodes(hasText("Calories burned in workouts", substring = true) and hasClickAction()).onFirst().performClick() }
        see(hasContentDescription("Go back"))
        film("screen-close", 12) { press("Go back") }
        see("Today's workout")
    }

    @Test
    fun glassOnOlderPhones() {
        for (glass in listOf(GlassQuality.Plain, GlassQuality.Blur)) {
            rule.activity.settings.update { it.copy(glass = glass) }
            rule.waitForIdle()
            tap("Train")
            tap("Set workout")
            see("Sunday")
            snap("54-week-${glass.name.lowercase()}")
            tap("Done")
            rule.onAllNodes(hasText("Sunday")).assertCountEquals(0)
            snap("55-train-${glass.name.lowercase()}")
        }
        rule.activity.settings.update { it.copy(glass = GlassQuality.Auto, theme = ThemeChoice.Light) }
        rule.waitForIdle()
        tap("Set workout")
        see("Sunday")
        snap("54-week-light")
    }

    @Test
    fun pauseSplits() {
        allowLocation()
        tap("Run")
        rule.onAllNodes(hasText("Start run") and hasClickAction()).onFirst().performClick()
        see("Open run")
        rule.onAllNodes(hasText("Start run") and hasClickAction()).onLast().performClick()
        see("Pace now")
        film("pause", 14) { rule.onNode(hasText("Pause") and hasClickAction()).performClick() }
        see("Finish")
        film("resume", 14) { rule.onNode(hasText("Resume") and hasClickAction()).performClick() }
        see("Pause")
    }

    @Test
    fun myBody() {
        tap("Train")
        tap("My body")
        see(hasText("made from your height and weight", substring = true))
        see(hasText("3 kg to go", substring = true))
        see(hasText("Finish a workout", substring = true))
        snap("43-body-start")
        back()
        tap("Push day")
        tap("Start push day")
        for (set in 1..4) tap("Mark set $set done")
        tap("Finish")
        tap("Finish and see report")
        tap("Done")
        tap("My body")
        see("4 sets")

        // Ten weeks of training, as they would be read back after a restart.
        val today = LocalDate.now()
        val session = WorkoutSession(900, "Push day", LocalDateTime.now(), 60, SamplePlans[1].exercises.map { p -> SessionExercise(p.exercise, List(p.sets) { SetEntry(p.reps, p.weightKg, true) }) }, 70)
        for (day in 0L..69L step 2) rule.activity.body.trained(session.copy(startedAt = today.minusDays(day).atTime(8, 0)))
        assertEquals(rule.activity.body.record.value, LocalBodyRepository(rule.activity).record.value)
        snap("44-body-progress")
        rule.onAllNodes(hasText("Scan", substring = true, ignoreCase = true)).assertCountEquals(0)
        tap("Watch my transformation")
        see("The body you are training for")
        snap("45-transformation")
        tap("Let's go")
        see("Watch my transformation")
    }

    @Test
    fun targetWeight() {
        tap("Profile")
        see("Daily targets")
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Training days"))
        see("73 kg")
        tap("Edit target weight")
        val ruler = rule.onNodeWithContentDescription("Target weight")
        // The ruler does not go below a healthy weight.
        ruler.performSemanticsAction(SemanticsActions.SetProgress) { it(30f) }
        see("55 kg")
        ruler.performSemanticsAction(SemanticsActions.SetProgress) { it(78f) }
        snap("46-target")
        tap("Confirm target weight")
        see("78 kg")
        back()
        tap("Train")
        tap("My body")
        see(hasText("8 kg to go", substring = true))
    }

    @Test
    fun watchAndHealth() {
        shadowOf(rule.activity.application).grantPermissions(android.Manifest.permission.BLUETOOTH_SCAN, android.Manifest.permission.BLUETOOTH_CONNECT)
        tap("Profile")
        tap("Watch and health")
        see(hasText("Many watch apps can share", substring = true))
        snap("47-watch-start")
        tap("Which watches work?")
        see("Apple Watch")
        snap("48-watch-guide")
        tap("Got it")
        tap("Find my device")
        see(hasText("Looking for devices near you"))
        snap("53-searching")
        pass(1_500)
        see("Forerunner 265")
        snap("34-devices")
        rule.onAllNodes(hasText("Connect") and hasClickAction()).onFirst().performClick()
        pass(40_000)
        see("Connected, battery 82%")
        (rule.activity.health as FakeHealth).share()
        see("7,412")
        snap("49-watch-connected")
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Change what is shared"))
        snap("50-health-connect")
        back()
        back()
        see("7,412")
        snap("51-home-health")
        // The live heart rate shows in a workout.
        tap("Train")
        tap("Push day")
        tap("Start push day")
        see(hasText("bpm", substring = true))
        snap("52-workout-heart")
    }

    @Test
    fun formCoach() {
        tap("Train")
        // Clear of the tab bar, which floats over the end of the list.
        rule.onAllNodes(hasScrollAction()).onFirst().performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.4f, durationMillis = 400) }
        rule.waitForIdle()
        tap("Bodyweight squat")
        see("Watch demo")
        snap("12-coach-intro")
        tap("Watch demo")
        pass(1_500)
        snap("13-coach")
        pass(9_000)
        tap("Finish")
        see("Nice work")
        snap("14-coach-summary")
    }

    private fun allowLocation() {
        shadowOf(rule.activity.application).grantPermissions(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION, android.Manifest.permission.POST_NOTIFICATIONS)
        (rule.activity.location as FakeLocation).access.value = LocationAccess.Ready
    }

    private val saveIsReady = hasText("Save plan") and hasClickAction() and isEnabled()

    @Test
    fun planRunOnMap() {
        allowLocation()
        tap("Run")
        see("Your plans")
        for (old in listOf("Lake loop", "Park sprint", "Hill climb", "Easy evening", "Sunrise at the lake")) rule.onAllNodes(hasText(old, substring = true)).assertCountEquals(0)
        pass(2_000)
        snap("15-run")
        tap(hasText("Plan a route"))
        // The start is the live location, without doing anything.
        see("Your location")
        snap("16-plan-empty")
        rule.onAllNodes(saveIsReady).assertCountEquals(0)

        tap("Search a destination")
        see("Choose on the map")
        snap("16b-search")
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("zzzz")
        pass(1_000)
        see(hasText("Nothing found", substring = true))
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("hussain")
        pass(1_000)
        see("Hussain Sagar")
        snap("16c-results")
        tap("Hussain Sagar")
        pass(1_000)
        see(hasText("on foot", substring = true))
        see(saveIsReady)
        snap("16d-route")

        tap("Time")
        see("Day")
        tap("Tomorrow")
        rule.onNodeWithContentDescription("Start time").performSemanticsAction(SemanticsActions.SetProgress) { it(18 * 12 + 6f) }
        see("6:30 PM")
        rule.onNodeWithContentDescription("Distance").performSemanticsAction(SemanticsActions.SetProgress) { it(24f) }
        see("12.0 km")
        snap("16e-details")
        tap("Done")
        see(hasText("keep going until you reach 12.0 km", substring = true))
        tap("Save plan")
        see("Run to Hussain Sagar")
        see("Tomorrow, 6:30 PM")
        snap("16f-saved")

        // It is still there after the app was closed.
        shadowOf(Looper.getMainLooper()).idle()
        val file = java.io.File(rule.activity.filesDir, "runs.json")
        rule.waitUntil(5_000) { pass(50); file.exists() }
        assertEquals("Run to Hussain Sagar", RunFile.read(file.readText()).first.single().title)

        tap("Delete Run to Hussain Sagar")
        see("Run to Hussain Sagar deleted")
        tap("Undo")
        see("Tomorrow, 6:30 PM")
        tap("Delete Run to Hussain Sagar")
        rule.onAllNodes(hasText("Tomorrow, 6:30 PM")).assertCountEquals(0)
        snap("16g-deleted")
        rule.waitUntil(5_000) { pass(50); RunFile.read(file.readText()).first.isEmpty() }
    }

    @Test
    fun tapTheMapForBothEnds() {
        allowLocation()
        tap("Run")
        tap(hasText("Plan a route"))
        see("Your location")
        val map = rule.onNode(hasContentDescription("Map. Tap a spot", substring = true))
        map.performTouchInput { click(Offset(width * 0.7f, height * 0.42f)) }
        pass(1_500)
        see("Laad Bazaar")
        see(hasText("on foot", substring = true))
        tap("Clear start")
        rule.onNode(hasContentDescription("Map. Tap a spot", substring = true)).performTouchInput { click(Offset(width * 0.3f, height * 0.5f)) }
        pass(1_500)
        rule.onAllNodes(hasText("Laad Bazaar")).assertCountEquals(2)
        see(saveIsReady)
        snap("16h-tapped")
        // A past time can't be saved.
        tap("Time")
        tap("Today")
        rule.onNodeWithContentDescription("Start time").performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        see("That time has already passed.")
        tap("Done")
        rule.onAllNodes(saveIsReady).assertCountEquals(0)
    }

    private fun tapMap(x: Float, y: Float) {
        rule.onNode(hasContentDescription("Map. Tap a spot", substring = true)).performTouchInput { click(Offset(width * x, height * y)) }
        pass(1_500)
    }

    @Test
    fun planWithStops() {
        allowLocation()
        tap("Run")
        tap(hasText("Plan a route"))
        see("Your location")
        // Stops come after the destination is known.
        rule.onAllNodes(hasText("Add a stop")).assertCountEquals(0)
        tap("Search a destination")
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("hussain")
        pass(1_000)
        tap("Hussain Sagar")
        pass(1_000)
        val direct = shownKm()

        // One stop by search, one by a tap on the map.
        tap("Add a stop")
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("kbr")
        pass(1_000)
        tap("KBR National Park")
        pass(1_000)
        see(hasText("with 1 stop.", substring = true))
        assertTrue(shownKm() > direct)
        tap("Add a stop")
        tap("Choose on the map")
        see("Choose a stop")
        tapMap(0.5f, 0.55f)
        see("Laad Bazaar")
        see(hasText("with 2 stops.", substring = true))
        snap("16j-stops")

        // Removing the destination ends the run at the last stop.
        tap("Clear destination")
        pass(1_000)
        see(hasText("with 1 stop.", substring = true))
        tap("Clear stop 1")
        pass(1_000)
        rule.onAllNodes(hasText("with", substring = true) and hasText("stop", substring = true)).assertCountEquals(0)
        tap("Add a stop")
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("kbr")
        pass(1_000)
        tap("KBR National Park")
        pass(1_000)
        tap("Save plan")
        see("Run to Laad Bazaar")
        see(hasText("with 1 stop", substring = true))
        snap("16k-stops-saved")
    }

    @Test
    fun reorderStops() {
        allowLocation()
        tap("Run")
        tap(hasText("Plan a route"))
        see("Your location")
        fun search(text: String, place: String) {
            rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput(text)
            pass(1_000)
            tap(place)
            pass(1_000)
        }
        fun top(text: String) = rule.onAllNodes(hasText(text)).fetchSemanticsNodes().first().boundsInRoot.top
        tap("Search a destination")
        search("hussain", "Hussain Sagar")
        // With only a destination there is nothing to reorder.
        rule.onAllNodes(hasContentDescription("Move the destination")).assertCountEquals(0)
        tap("Add a stop")
        search("kbr", "KBR National Park")
        tap("Add a stop")
        tap("Choose on the map")
        tapMap(0.5f, 0.55f)
        see("Laad Bazaar")
        assertTrue(top("KBR National Park") < top("Laad Bazaar"))
        val before = shownKm()

        // Halfway through the drag the other row has made room.
        val handle = rule.onNodeWithContentDescription("Move stop 1")
        handle.performTouchInput { down(center); repeat(12) { moveBy(Offset(0f, 8.dp.toPx())) } }
        rule.waitForIdle()
        snap("16l-dragging")
        handle.performTouchInput { up() }
        pass(1_000)
        assertTrue(top("Laad Bazaar") < top("KBR National Park"))
        assertTrue(top("KBR National Park") < top("Hussain Sagar"))
        assertTrue(shownKm() != before)
        snap("16m-reordered")

        // A small nudge changes nothing.
        rule.onNodeWithContentDescription("Move stop 1").performTouchInput { down(center); repeat(4) { moveBy(Offset(0f, 6.dp.toPx())) }; up() }
        pass(1_000)
        assertTrue(top("Laad Bazaar") < top("KBR National Park"))

        // Dragging the destination up makes the last stop the new destination.
        rule.onNodeWithContentDescription("Move the destination").performTouchInput { down(center); repeat(20) { moveBy(Offset(0f, -10.dp.toPx())) }; up() }
        pass(1_000)
        assertTrue(top("Hussain Sagar") < top("Laad Bazaar"))
        tap("Save plan")
        see("Run to KBR National Park")
        assertEquals(listOf("Hussain Sagar", "Laad Bazaar"), rule.activity.runs.plans.value.single().stops.map { it.name })
    }

    private fun shownKm(): Float {
        val line = rule.onAllNodes(hasText("on foot", substring = true)).fetchSemanticsNodes().first().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text
        return line.substringBefore(" km").toFloat()
    }

    @Test
    fun runPastAStop() {
        allowLocation()
        val from = FakeLocation.CHARMINAR
        fun north(m: Int) = GeoPoint(from.lat + m / 111_195.0, from.lon)
        val plan = RunPlan(1, "Run to the lake", Place("Charminar", "", from), Place("Lake", "", north(2_000)), listOf(from, north(150), north(700), north(2_000)), 2_000, null,
            stops = listOf(Place("Tea stall", "", north(150)), Place("Park gate", "", north(700))))
        rule.activity.runs.save(plan)
        tap("Run")
        see("Run to the lake")
        rule.onAllNodes(hasText("Start run") and hasClickAction()).onLast().performClick()
        rule.waitForIdle()
        see(hasText("with 2 stops.", substring = true))
        rule.onAllNodes(hasText("Start run") and hasClickAction()).onLast().performClick()
        see("Next stop: Tea stall")
        pass(60_000)
        see("Next stop: Park gate")
        see(hasText("Stop 2 of 2", substring = true))
        snap("18b-live-stops")
        pass(200_000)
        see("You reached all 2 stops")
    }

    @Test
    fun runWithGps() {
        allowLocation()
        tap("Run")
        rule.onAllNodes(hasText("Start run") and hasClickAction()).onFirst().performClick()
        see("Open run")
        snap("17-who")
        rule.onAllNodes(hasText("Start run") and hasClickAction()).onLast().performClick()
        see("Pace now")
        pass(60_000)
        see(hasText("GPS on", substring = true))
        snap("18-live-run")
        val live = rule.activity.runs.live.value
        assertEquals(60f, live.seconds.toFloat(), 2f)
        assertEquals(180f, live.meters, 12f)
        assertEquals(333f, live.currentPace.toFloat(), 15f)
        tap("Pause")
        pass(30_000)
        assertEquals(live.meters, rule.activity.runs.live.value.meters, 8f)
        tap("Finish")
        tap("Save run")
        see("Run summary")
        snap("19-run-summary")
        tap("Done")
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Open run"))
        snap("19b-history")
    }

    @Test
    fun runWithoutLocation() {
        tap("Run")
        tap("Plan a route")
        see("Choose a start")
        snap("16i-no-location")
        back()
        rule.onAllNodes(hasText("Start run") and hasClickAction()).onFirst().performClick()
        see("Allow location")
        snap("17b-no-location")
    }

    @Test
    fun food() {
        tap("Food")
        see("Nothing logged yet")
        snap("20-food")
        tap("Add food")
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("dal")
        see("Dal tadka")
        snap("21-add-food")
        tap("Dal tadka")
        see("Servings")
        snap("22-portion")
        tap("Close")
        back()
        tap("Scan a meal")
        tap("Scan sample plate")
        pass(3_000)
        see("Is this right?")
        snap("23-scan")
    }

    @Test
    fun shopping() {
        tap("Store")
        see("Everything")
        snap("24-store")
        tap("Whey Protein 1kg")
        see("24 g protein per scoop")
        snap("25-product")
        tap("Add to cart")
        tap("Go to cart")
        see("Total")
        snap("26-cart")
        tap("Check out")
        see("Place order")
        snap("27-checkout")
        tap("Place order")
        pass(1_500)
        see("Order placed")
        snap("28-order-placed")
        pass(45_000)
        snap("29-courier")
        pass(30_000)
        see("Delivered")
        snap("30-delivered")
    }

    @Test
    fun accountAndLightTheme() {
        tap("Profile")
        see("Daily targets")
        snap("31-profile")
        tap("Settings")
        see("Glass effect")
        snap("32-settings")
        folder = "light"
        tap(ThemeChoice.Light.label)
        snap("32-settings")
        back()
        tap("Watch and health")
        snap("33-health")
        back()
        tap("Weekly report")
        see("What stood out")
        snap("35-report")
        back()
        back()
        see("Today's workout")
        snap("04-home")
        for ((tab, look) in listOf("Train" to "Your week", "Run" to "Your plans", "Food" to "Nothing logged yet", "Store" to "Everything")) {
            tap(tab)
            see(look)
            snap("tab-${tab.lowercase()}")
        }
        tap("Train")
        // Clear of the tab bar, which floats over the end of the list.
        rule.onAllNodes(hasScrollAction()).onFirst().performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.4f, durationMillis = 400) }
        rule.waitForIdle()
        tap("Bodyweight squat")
        tap("Watch demo")
        pass(1_500)
        snap("13-coach")
    }
}
