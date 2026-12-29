package com.fitstore.app

import com.fitstore.app.core.model.Motion
import com.fitstore.app.core.designsystem.spread
import com.fitstore.app.core.designsystem.turns
import com.fitstore.app.core.domain.Motions
import com.fitstore.app.core.domain.Joint
import com.fitstore.app.core.data.SampleProducts
import com.fitstore.app.core.designsystem.GlassQuality
import com.fitstore.app.core.designsystem.GlassTier
import com.fitstore.app.core.domain.CatalogIds
import com.fitstore.app.core.domain.WeeklyReportBuilder
import com.fitstore.app.core.domain.clock
import com.fitstore.app.core.domain.cmOf
import com.fitstore.app.core.domain.feetInches
import com.fitstore.app.core.domain.greeting
import com.fitstore.app.core.domain.inchesOf
import com.fitstore.app.core.domain.rupees
import com.fitstore.app.core.model.Cart
import com.fitstore.app.core.model.CartLine
import com.fitstore.app.core.model.FoodDay
import com.fitstore.app.core.model.FoodEntry
import com.fitstore.app.core.model.FoodItem
import com.fitstore.app.core.model.Goal
import com.fitstore.app.core.model.Meal
import com.fitstore.app.core.model.Profile
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainTest {
    @Test
    fun `rupees use Indian grouping`() {
        assertEquals("₹0", rupees(0))
        assertEquals("₹999", rupees(999))
        assertEquals("₹2,499", rupees(2499))
        assertEquals("₹1,25,999", rupees(125_999))
        assertEquals("₹1,23,45,678", rupees(12_345_678))
        assertEquals("-₹800", rupees(-800))
    }

    @Test
    fun `height keeps its inch when stored in centimetres`() {
        assertEquals("5 ft 8 in", feetInches(inchesOf(172)))
        assertEquals("6 ft 0 in", feetInches(72))
        (51..87).forEach { assertEquals(it, inchesOf(cmOf(it))) }
    }

    @Test
    fun `clock adds hours only when needed`() {
        assertEquals("0:05", clock(5))
        assertEquals("10:42", clock(642))
        assertEquals("1:01:01", clock(3661))
    }

    @Test
    fun `greeting follows the time of day`() {
        assertEquals("Good evening", greeting(LocalTime.of(3, 59)))
        assertEquals("Good morning", greeting(LocalTime.of(4, 0)))
        assertEquals("Good afternoon", greeting(LocalTime.NOON))
        assertEquals("Good evening", greeting(LocalTime.of(17, 0)))
    }

    @Test
    fun `delivery is free from 999 rupees`() {
        val bands = SampleProducts.first { it.id == CatalogIds.BANDS }
        val one = Cart(listOf(CartLine(bands, null, 1)))
        assertEquals(bands.price + Cart.DELIVERY_FEE, one.total)
        val two = Cart(listOf(CartLine(bands, null, 2)))
        assertEquals(bands.price * 2, two.total)
        assertEquals(0, Cart().total)
    }

    @Test
    fun `targets change with the goal and macros add up`() {
        val gain = Profile(goal = Goal.BuildMuscle).targets
        val lose = Profile(goal = Goal.LoseFat).targets
        assertTrue(gain.calories > lose.calories)
        Goal.entries.map { Profile(goal = it).targets }.forEach {
            assertEquals(it.calories.toFloat(), (it.protein * 4 + it.carbs * 4 + it.fat * 9).toFloat(), 8f)
        }
    }

    @Test
    fun `initials cope with odd names`() {
        assertEquals("JP", Profile(name = " Janardhan  Pavan ").initials)
        assertEquals("A", Profile(name = "ananya").initials)
        assertEquals("FS", Profile(name = "  ").initials)
    }

    @Test
    fun `glass falls back on older or saving phones`() {
        assertEquals(GlassTier.Plain, GlassTier.forSdk(26))
        assertEquals(GlassTier.Frost, GlassTier.forSdk(31))
        assertEquals(GlassTier.Refract, GlassTier.forSdk(33))
        assertEquals(GlassTier.Plain, GlassTier.resolve(GlassQuality.Auto, 35, lowRam = true, powerSave = false))
        assertEquals(GlassTier.Plain, GlassTier.resolve(GlassQuality.Auto, 35, lowRam = false, powerSave = true))
        assertEquals(GlassTier.Plain, GlassTier.resolve(GlassQuality.Full, 28, lowRam = false, powerSave = false))
    }

    private val today = LocalDate.of(2026, 3, 15)
    private fun food(day: Long, protein: Float, water: Int) =
        FoodDay(today.minusDays(day), listOf(FoodEntry(day, FoodItem("x", "Meal", "1", 2000, protein, 200f, 60f), 1f, Meal.Lunch)), water)

    private fun report(food: List<FoodDay>) = WeeklyReportBuilder.build(today, Profile(), emptyList(), emptyList(), food, SampleProducts)

    @Test
    fun `an empty week suggests nothing`() {
        val r = report(emptyList())
        assertEquals(7, r.days.size)
        assertEquals("Your week starts with one session", r.headline)
        assertTrue(r.suggestions.isEmpty())
    }

    @Test
    fun `a protein gap suggests whey and says why`() {
        val r = report((1L..4L).map { food(it, 80f, 2400) })
        assertEquals(listOf(CatalogIds.WHEY), r.suggestions.map { it.product.id })
        assertTrue(r.suggestions.single().evidence.startsWith("80 g a day"))
    }

    @Test
    fun `meeting targets suggests nothing and today is left out of averages`() {
        val r = report((1L..4L).map { food(it, 130f, 2400) } + food(0, 5f, 100))
        assertEquals(130, r.avgProtein)
        assertTrue(r.suggestions.isEmpty())
    }

    @Test
    fun `plank forearms reach past the shoulders towards the head`() {
        for (t in listOf(0f, 1f)) {
            val p = Motions.frame(Motion.Plank, t)
            val elbow = p[Joint.ElbowL]!!
            val wrist = p[Joint.WristL]!!
            assertTrue(p[Joint.Head]!!.x < p[Joint.ShoulderL]!!.x && wrist.x < elbow.x - 0.08f)
            assertEquals(elbow.y, wrist.y, 0.03f)
        }
    }

    @Test
    fun `the loading dots meet in the middle and each round joins the next`() {
        assertEquals(0f, spread(0f), 0f)
        assertEquals(1f, spread(0.4f), 0f)
        assertEquals(0f, spread(0.8f), 0f)
        assertEquals(0f, spread(1f), 0f)
        val whole = turns(1f) - turns(0f)
        assertEquals(whole.toInt().toFloat(), whole, 0.0001f)
    }
}
