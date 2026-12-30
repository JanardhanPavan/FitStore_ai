package com.fitstore.app

import com.fitstore.app.core.domain.today
import com.fitstore.app.core.domain.untilNextLook
import com.fitstore.app.core.model.DayHealth
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TodayTest {
    private val evening = LocalDateTime.of(2027, 1, 4, 23, 58, 50)
    private val monday = evening.toLocalDate()

    @Test
    fun `the date moves on at midnight while the app stays open`() = runTest {
        val days = today { evening.plus(currentTime, ChronoUnit.MILLIS) }.take(2).toList()
        assertEquals(listOf(monday, monday.plusDays(1)), days)
        assertEquals(70_000L, currentTime)
        assertEquals(30_000L, untilNextLook(evening))
    }

    @Test
    fun `steps start at zero on a new day`() {
        val old = DayHealth(6_840, 61, 432, 80, evening, date = monday)
        assertEquals(old, old.on(monday))
        val fresh = old.on(monday.plusDays(1))
        assertEquals(0, fresh.steps)
        assertNull(fresh.sleepMinutes)
        assertEquals(61, fresh.restingHeartRate)
        // Not shared stays unknown.
        assertNull(DayHealth(date = monday).on(LocalDate.of(2027, 1, 5)).steps)
    }
}
