package com.fitstore.app.core.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Rupees with Indian digit grouping: 1,25,999. */
fun rupees(amount: Int): String {
    val digits = kotlin.math.abs(amount).toString()
    val grouped = if (digits.length <= 3) digits else {
        val head = digits.dropLast(3)
        head.reversed().chunked(2).joinToString(",").reversed() + "," + digits.takeLast(3)
    }
    return (if (amount < 0) "-₹" else "₹") + grouped
}

fun grouped(n: Int): String = String.format(Locale.US, "%,d", n)

fun clock(seconds: Int): String {
    val h = seconds / 3600
    val m = seconds % 3600 / 60
    val s = seconds % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%d:%02d", m, s)
}

fun pace(secPerKm: Int): String = if (secPerKm <= 0) "--:--" else clock(secPerKm)

fun km(meters: Int): String = String.format(Locale.US, "%.2f", meters / 1000f)

fun kg(value: Float): String = if (value % 1f == 0f) value.toInt().toString() else String.format(Locale.US, "%.1f", value)

fun inchesOf(cm: Int): Int = (cm / 2.54).roundToInt()

fun cmOf(inches: Int): Int = (inches * 2.54).roundToInt()

fun feetInches(inches: Int): String = "${inches / 12} ft ${inches % 12} in"

fun hoursMinutes(minutes: Int): String = "${minutes / 60} h ${minutes % 60} min"

fun servings(value: Float): String = if (value % 1f == 0f) value.roundToInt().toString() else value.toString()

private val timeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val dayFormat = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)

fun timeOf(time: LocalDateTime): String = time.format(timeFormat)

fun dayOf(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    today.plusDays(1) -> "Tomorrow"
    else -> date.format(dayFormat)
}

fun greeting(now: LocalTime = LocalTime.now()): String = when (now.hour) {
    in 4..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    else -> "Good evening"
}

/** Pace for runs and walks ("5:42 /km"), speed for rides ("22.7 km/h"), as a value and a unit. */
fun paceOrSpeed(sport: com.fitstore.app.core.model.Sport, secPerKm: Int): Pair<String, String> =
    if (sport.showsSpeed) (if (secPerKm <= 0) "--" else String.format(Locale.US, "%.1f", 3600f / secPerKm)) to "km/h" else pace(secPerKm) to "/km"
