package com.fitstore.app.core.data

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Reads everything that comes from outside the app again: the watch, Health Connect, the location and new versions.
 * [ticks] goes up each time, so screens that show "today" look at the date again, for example after midnight.
 */
@Singleton
class AppRefresher @Inject constructor(
    private val updates: UpdateRepository,
    private val health: HealthRepository,
    private val location: LocationRepository,
    private val watch: WearableRepository,
) {
    private val count = MutableStateFlow(0)
    val ticks: StateFlow<Int> = count

    fun refresh(byHand: Boolean = false) {
        updates.check(byHand)
        health.refresh()
        location.refresh()
        // The watch used last time starts sending its heart rate without a tap.
        watch.resume()
        count.value++
    }
}
