package com.fitstore.app.feature.run

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitstore.app.core.data.LocationAccess
import com.fitstore.app.core.data.LocationRepository
import com.fitstore.app.core.data.PlacesRepository
import com.fitstore.app.core.data.RunRepository
import com.fitstore.app.core.data.SettingsRepository
import com.fitstore.app.core.domain.coordinates
import com.fitstore.app.core.domain.metersBetween
import com.fitstore.app.core.model.Fix
import com.fitstore.app.core.model.Friend
import com.fitstore.app.core.model.GeoPoint
import com.fitstore.app.core.model.LiveRun
import com.fitstore.app.core.model.Place
import com.fitstore.app.core.model.RunPhase
import com.fitstore.app.core.model.RunPlan
import com.fitstore.app.core.model.RunRecord
import com.fitstore.app.core.model.Sport
import com.fitstore.app.core.model.WalkRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What is about to start: a saved [plan], or an open run when it is null. */
data class RunSetup(val plan: RunPlan? = null, val with: Set<String> = emptySet(), val share: Boolean = false, val sport: Sport = plan?.sport ?: Sport.Run)

@HiltViewModel
class RunViewModel @Inject constructor(private val repo: RunRepository, private val location: LocationRepository, private val settings: SettingsRepository) : ViewModel() {
    val friends: List<Friend> = repo.friends
    val history: StateFlow<List<RunRecord>> = repo.history
    val plans: StateFlow<List<RunPlan>> = repo.plans
    val live: StateFlow<LiveRun> = repo.live
    val here: StateFlow<Fix?> = location.here
    val access: StateFlow<LocationAccess> = location.access
    val setup = MutableStateFlow(RunSetup())
    val removed = MutableStateFlow<RunPlan?>(null)
    /** Run, walk or ride for a start without a plan. A plan brings its own. */
    val sport = MutableStateFlow(Sport.Run)
    fun pick(s: Sport) { sport.value = s }

    fun located() = location.refresh()
    fun prepare(plan: RunPlan?) { setup.value = RunSetup(plan, plan?.invited.orEmpty().filter { it.online }.map { it.id }.toSet(), settings.settings.value.shareRunsByDefault, plan?.sport ?: sport.value) }
    fun toggle(f: Friend) = setup.update { s -> s.copy(with = if (f.id in s.with) s.with - f.id else s.with + f.id) }
    fun share(on: Boolean) = setup.update { it.copy(share = on) }

    fun start() {
        val s = setup.value
        repo.start(s.plan, friends.filter { it.id in s.with }, s.share, s.sport)
    }

    fun delete(plan: RunPlan) {
        repo.delete(plan.id)
        removed.value = plan
    }

    fun undo() {
        removed.value?.let(repo::save)
        removed.value = null
    }
}

/** A spot of the plan: the start, the destination, or one of the stops between them. */
sealed interface PlanEnd {
    val label: String
    /** For the middle of a sentence. */
    val spoken: String

    data object Start : PlanEnd { override val label = "Start"; override val spoken = "the start" }
    data object Finish : PlanEnd { override val label = "Destination"; override val spoken = "the destination" }
    data class Stop(val index: Int) : PlanEnd { override val label = "Stop ${index + 1}"; override val spoken = "stop ${index + 1}" }
}

sealed interface RouteState {
    data object None : RouteState
    data object Loading : RouteState
    data class Ready(val route: WalkRoute) : RouteState
    /** No internet, or the route service is busy. */
    data object Failed : RouteState
}

sealed interface SearchState {
    data object Idle : SearchState
    data object Busy : SearchState
    data class Found(val places: List<Place>) : SearchState
    data object Failed : SearchState
}

data class PlanState(
    val start: Place? = null,
    val finish: Place? = null,
    /** Places to pass before the destination, in order. There are none without a destination. */
    val stops: List<Place> = emptyList(),
    /** Which end the next tap on the map sets. */
    val picking: PlanEnd = PlanEnd.Finish,
    val route: RouteState = RouteState.None,
    val roundTrip: Boolean = false,
    /** A distance the person set. Null follows the route. */
    val goalHalfKm: Int? = null,
    val name: String = "",
    /** Null means any time. */
    val date: LocalDate? = null,
    /** Start time in steps of five minutes from midnight. */
    val slot: Int = 6 * 12,
    val invited: Set<String> = emptySet(),
    val saved: Boolean = false,
    val sport: Sport = Sport.Run,
) {
    /** Every chosen spot in the order it is visited. */
    val spots: List<GeoPoint> get() = (listOf(start) + stops + finish).mapNotNull { it?.at }
    val path: List<GeoPoint> get() = (route as? RouteState.Ready)?.route?.path.orEmpty()
    private val oneWay: Int? get() = (route as? RouteState.Ready)?.route?.meters
    val routeMeters: Int? get() = oneWay?.let { if (roundTrip) it * 2 else it }
    val goalMeters: Int? get() = goalHalfKm?.let { it * 500 } ?: routeMeters
    val time: LocalTime get() = LocalTime.of(slot / 12, slot % 12 * 5)
    val startsAt: LocalDateTime? get() = date?.atTime(time)
    val title: String get() = name.trim().ifEmpty { finish?.let { "${sport.label} to ${it.name}" } ?: "${sport.label} from ${start?.name ?: "here"}" }
    fun isPast(now: LocalDateTime = LocalDateTime.now()) = startsAt?.isBefore(now) == true
    val ready: Boolean get() = start != null && goalMeters != null && goalMeters != 0 && (finish == null || route is RouteState.Ready)
}

@HiltViewModel
class PlanRunViewModel @Inject constructor(
    private val repo: RunRepository,
    private val places: PlacesRepository,
    private val location: LocationRepository,
) : ViewModel() {
    val friends: List<Friend> = repo.friends
    val here: StateFlow<Fix?> = location.here
    val access: StateFlow<LocationAccess> = location.access
    val state = MutableStateFlow(PlanState())
    val query = MutableStateFlow("")
    val search = MutableStateFlow<SearchState>(SearchState.Idle)
    private var searching: Job? = null
    private var routing: Job? = null
    private val naming = mutableMapOf<PlanEnd, Job>()
    private var startChosen = false

    /** The start is where the person stands, until they choose another one. */
    fun at(fix: Fix?) {
        val start = state.value.start
        if (fix == null || startChosen || (start != null && metersBetween(start.at, fix.at) < 40)) return
        put(PlanEnd.Start, Place(HERE, "Live location", fix.at), advance = false)
    }

    fun located() = location.refresh()
    fun pick(end: PlanEnd) = state.update { it.copy(picking = end) }
    fun change(edit: (PlanState) -> PlanState) = state.update(edit)

    fun query(text: String) {
        query.value = text
        searching?.cancel()
        if (text.trim().length < 3) {
            search.value = SearchState.Idle
            return
        }
        searching = viewModelScope.launch {
            // Wait until the typing stops, so each letter is not a request.
            delay(450)
            search.value = SearchState.Busy
            search.value = quietly { places.search(text.trim(), here.value?.at ?: state.value.start?.at) }?.let { SearchState.Found(it) } ?: SearchState.Failed
        }
    }

    fun choose(place: Place) {
        put(state.value.picking, place)
        closeSearch()
    }

    fun closeSearch() {
        searching?.cancel()
        query.value = ""
        search.value = SearchState.Idle
    }

    fun useHere() {
        val fix = here.value ?: return
        put(state.value.picking, Place(HERE, "Live location", fix.at))
        closeSearch()
    }

    /** A tap on the map. The spot counts at once, and gets its name when the search service answers. */
    fun tap(at: GeoPoint) {
        val end = state.value.picking
        put(end, Place("Pinned spot", coordinates(at), at))
        naming[end]?.cancel()
        naming[end] = viewModelScope.launch {
            val named = quietly { places.nameOf(at) } ?: return@launch
            state.update { s ->
                fun Place?.withName() = if (this?.at == at) copy(name = named.name, detail = named.detail) else this
                s.copy(start = s.start.withName(), finish = s.finish.withName(), stops = s.stops.mapNotNull { it.withName() })
            }
        }
    }

    fun clear(end: PlanEnd) {
        if (end == PlanEnd.Start) startChosen = true
        state.update { s ->
            when (end) {
                PlanEnd.Start -> s.copy(start = null, picking = end)
                // Without its destination the run ends at the last stop.
                PlanEnd.Finish -> s.copy(finish = s.stops.lastOrNull(), stops = s.stops.dropLast(1), picking = end)
                is PlanEnd.Stop -> s.copy(stops = s.stops.filterIndexed { i, _ -> i != end.index }, picking = PlanEnd.Finish)
            }
        }
        route()
    }

    /** Moves a spot to another place in the order. Counts the stops and then the destination, so the last one is where the run ends. */
    fun move(from: Int, to: Int) {
        val s = state.value
        val order = (s.stops + listOfNotNull(s.finish)).toMutableList()
        if (from == to || from !in order.indices || to !in order.indices) return
        order.add(to, order.removeAt(from))
        state.update { it.copy(stops = order.dropLast(1), finish = order.last(), picking = PlanEnd.Finish) }
        route()
    }

    private fun put(end: PlanEnd, place: Place, advance: Boolean = true) {
        if (end == PlanEnd.Start) startChosen = place.name != HERE
        state.update { s ->
            val next = when (end) {
                PlanEnd.Start -> s.copy(start = place)
                PlanEnd.Finish -> s.copy(finish = place)
                is PlanEnd.Stop -> s.copy(stops = if (end.index < s.stops.size) s.stops.mapIndexed { i, old -> if (i == end.index) place else old } else s.stops + place)
            }
            if (!advance) next else next.copy(picking = if (next.finish == null) PlanEnd.Finish else if (next.start == null) PlanEnd.Start else end)
        }
        route(quiet = !advance)
    }

    /** [quiet] keeps the old route in view until the new one is there, for a start that only follows the person's steps. */
    fun route(quiet: Boolean = false) {
        routing?.cancel()
        val spots = state.value.spots
        if (state.value.start == null || state.value.finish == null) {
            state.update { it.copy(route = RouteState.None) }
            return
        }
        if (!quiet || state.value.route !is RouteState.Ready) state.update { it.copy(route = RouteState.Loading) }
        routing = viewModelScope.launch {
            val found = quietly { places.route(spots, state.value.sport) }
            state.update { it.copy(route = if (found == null) RouteState.Failed else RouteState.Ready(found)) }
        }
    }

    private suspend fun <T> quietly(ask: suspend () -> T): T? = try {
        ask()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private fun plan(): RunPlan? {
        val s = state.value
        val start = s.start ?: return null
        val goal = s.goalMeters ?: return null
        val path = if (s.roundTrip) s.path + s.path.reversed().drop(1) else s.path
        // "Your location" would mean somewhere else next week.
        fun Place.fixed() = if (name == HERE) Place("where you planned it", coordinates(at), at) else this
        return RunPlan(System.currentTimeMillis(), s.title.replace(HERE, "here"), start.fixed(), s.finish?.fixed(), path, goal, s.startsAt, friends.filter { it.id in s.invited }, s.sport, s.stops.map { it.fixed() })
    }

    /** Walks and runs follow footpaths; rides follow roads and cycle paths, so the route is asked for again. */
    fun pick(sport: Sport) {
        if (state.value.sport == sport) return
        state.update { it.copy(sport = sport, saved = false) }
        route()
    }

    fun save() {
        if (state.value.saved) return
        repo.save(plan() ?: return)
        state.update { it.copy(saved = true) }
    }

    fun startNow(): Boolean {
        if (repo.live.value.phase != RunPhase.Idle) return true
        val plan = plan() ?: return false
        repo.start(plan, plan.invited, false)
        return true
    }

    companion object {
        const val HERE = "Your location"
        const val MAX_STOPS = 8
    }
}

@HiltViewModel
class LiveRunViewModel @Inject constructor(private val repo: RunRepository, private val location: LocationRepository) : ViewModel() {
    val run: StateFlow<LiveRun> = repo.live
    val access: StateFlow<LocationAccess> = location.access
    fun pause() = repo.pause()
    fun resume() = repo.resume()
    fun share(on: Boolean) = repo.setSharing(on)
    fun finish(): Long? = repo.finish()?.id
}

@HiltViewModel
class RunSummaryViewModel @Inject constructor(handle: SavedStateHandle, repo: RunRepository) : ViewModel() {
    val run: RunRecord? = repo.history.value.find { it.id == handle.get<String>("id")?.toLongOrNull() }
}
