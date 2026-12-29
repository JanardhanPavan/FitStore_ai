package com.fitstore.app

import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.semantics.SemanticsActions
import android.os.Looper
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.fitstore.app.core.data.ThemeChoice
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.Duration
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
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class AppWalkTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private var folder = "dark"

    private fun snap(name: String) {
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_200)
        rule.onAllNodes(isRoot()).onFirst().captureRoboImage("build/screens/$folder/$name.png")
    }

    private fun see(matcher: SemanticsMatcher) = rule.waitUntilAtLeastOneExists(matcher, 8_000)
    private fun see(text: String) = see(hasText(text))

    /** Finds a control by its text or description, scrolling the screen to it when needed. */
    private fun tap(label: String) {
        val target = (hasText(label) or hasContentDescription(label)) and hasClickAction()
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
        tap("Start with this plan")
        see("Next workout")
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
        for (what in listOf("Weight", "Height", "Training days")) rule.onAllNodes(hasContentDescription(what)).assertCountEquals(0)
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
    fun workouts() {
        snap("04-home")
        tap("Train")
        see("Workouts")
        snap("05-train")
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

    @Test
    fun formCoach() {
        tap("Train")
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

    @Test
    fun runs() {
        tap("Run")
        see("Run together")
        snap("15-run")
        tap("Plan one")
        see("Plan this run")
        snap("16-plan-run")
        tap("Close")
        tap("Start run")
        see("Ananya R")
        tap("Ananya R")
        see("Share my live location")
        snap("17-who")
        rule.onAllNodes(hasText("Start run") and hasClickAction()).onLast().performClick()
        see("Pace now")
        pass(20_000)
        snap("18-live-run")
        tap("Pause")
        tap("Finish")
        tap("Save run")
        see("Run summary")
        snap("19-run-summary")
    }

    @Test
    fun food() {
        tap("Food")
        see("Breakfast")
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
        see("Picked from your week")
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
        tap("Find my device")
        pass(2_500)
        see("Connect")
        snap("34-devices")
        back()
        tap("Weekly report")
        see("What stood out")
        snap("35-report")
        back()
        back()
        see("Next workout")
        snap("04-home")
        for ((tab, look) in listOf("Train" to "Workouts", "Run" to "Run together", "Food" to "Breakfast", "Store" to "Everything")) {
            tap(tab)
            see(look)
            snap("tab-${tab.lowercase()}")
        }
        tap("Train")
        tap("Bodyweight squat")
        tap("Watch demo")
        pass(1_500)
        snap("13-coach")
    }
}
