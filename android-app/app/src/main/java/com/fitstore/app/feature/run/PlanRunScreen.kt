package com.fitstore.app.feature.run

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitstore.app.core.data.LocationAccess
import com.fitstore.app.core.designsystem.ButtonKind
import com.fitstore.app.core.designsystem.ChipRow
import com.fitstore.app.core.designsystem.Fit
import com.fitstore.app.core.designsystem.FitIcons
import com.fitstore.app.core.designsystem.FitMap
import com.fitstore.app.core.designsystem.GlassButton
import com.fitstore.app.core.designsystem.GlassChip
import com.fitstore.app.core.designsystem.GlassField
import com.fitstore.app.core.designsystem.GlassIconButton
import com.fitstore.app.core.designsystem.GlassSheet
import com.fitstore.app.core.designsystem.GlassStage
import com.fitstore.app.core.designsystem.Hairline
import com.fitstore.app.core.designsystem.IconBadge
import com.fitstore.app.core.designsystem.ListRow
import com.fitstore.app.core.designsystem.Loading
import com.fitstore.app.core.designsystem.LoadingDots
import com.fitstore.app.core.designsystem.MapCredits
import com.fitstore.app.core.designsystem.MapFocus
import com.fitstore.app.core.designsystem.MapPin
import com.fitstore.app.core.designsystem.Pillar
import com.fitstore.app.core.designsystem.RulerPicker
import com.fitstore.app.core.designsystem.SampleNote
import com.fitstore.app.core.designsystem.SheetAction
import com.fitstore.app.core.designsystem.ToggleRow
import com.fitstore.app.core.designsystem.floatingGlass
import com.fitstore.app.core.designsystem.restingGlass
import com.fitstore.app.core.designsystem.springyClick
import com.fitstore.app.core.domain.dayOf
import com.fitstore.app.core.domain.distance
import com.fitstore.app.core.domain.timeOf
import com.fitstore.app.core.model.Place
import com.fitstore.app.navigation.Navigator
import com.fitstore.app.navigation.Routes
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

private val PinWhite = Color.White
private val PinTide = Color(0xFF5CC8F5)
internal val PinStop = Color(0xFFFFD166)

@Composable
fun PlanRunScreen(go: Navigator, vm: PlanRunViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val here by vm.here.collectAsStateWithLifecycle()
    val access by vm.access.collectAsStateWithLifecycle()
    var searching by rememberSaveable { mutableStateOf(false) }
    var details by rememberSaveable { mutableStateOf(false) }
    var focus by remember { mutableStateOf<MapFocus?>(null) }
    var located by remember { mutableIntStateOf(0) }
    val askLocation = rememberLocationAsk(vm::located)
    val begin = rememberRunStart(vm::located) { if (vm.startNow()) go.replace(Routes.LIVE_RUN) }

    LaunchedEffect(here) { vm.at(here) }
    // The live location is what makes the start easy to find, so ask once, right when it is useful.
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!asked && access == LocationAccess.NotAllowed) askLocation()
        asked = true
    }
    LaunchedEffect(s.path, s.spots) {
        val points = s.path.ifEmpty { s.spots }
        if (points.isNotEmpty()) focus = MapFocus(points)
    }
    LaunchedEffect(s.saved) { if (s.saved) go.back() }

    // The row for a stop that is being chosen counts as well.
    val stopRows = maxOf(s.stops.size, (s.picking as? PlanEnd.Stop)?.let { it.index + 1 } ?: 0)
    val top = if (s.finish == null) 190.dp else (236 + 60 * stopRows).coerceAtMost(PANEL_DP + 70).dp
    val rows = rememberScrollState()
    GlassStage(
        Pillar.Run,
        behind = {
            val pins = remember(s.start, s.stops, s.finish) {
                listOfNotNull(s.start?.takeIf { it.name != PlanRunViewModel.HERE }?.let { MapPin(it.at, "A", PinWhite) }) + stopPins(s.stops) +
                    listOfNotNull(s.finish?.let { MapPin(it.at, "B", PinTide) })
            }
            FitMap("Map. Tap a spot to set ${s.picking.spoken}.", focus, route = s.path, pins = pins, me = here, covered = top to 300.dp, onTap = vm::tap)
        },
        overlay = {
            GlassSheet(searching, s.picking.label, { searching = false; vm.closeSearch() }) {
                SearchSheet(vm, s.picking, here != null, { searching = false }, access, askLocation)
            }
            GlassSheet(details, "Time and distance", { details = false }, SheetAction("Done") { details = false }) { DetailsSheet(vm, s) }
        },
    ) {
        Row(Modifier.align(Alignment.TopCenter).systemBarsPadding().padding(14.dp).widthIn(max = 640.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassIconButton(FitIcons.Back, "Go back", go::back)
            Column(Modifier.weight(1f).floatingGlass(RoundedCornerShape(26.dp), solidity = 0.8f).heightIn(max = PANEL_DP.dp).verticalScroll(rows).padding(6.dp)) {
                EndRow("A", PinWhite, PlanEnd.Start, s.start, s.picking == PlanEnd.Start, "Choose a start", { vm.pick(PlanEnd.Start); searching = true }, { vm.clear(PlanEnd.Start) })
                Hairline(Modifier.padding(start = 52.dp))
                val ends = List(stopRows) { PlanEnd.Stop(it) } + PlanEnd.Finish
                // A new list of spots means the last drag has been taken over, so its shifts are dropped with it.
                val order = remember(ends.size, s.stops.map { it.at }, s.finish?.at) { RowOrder(ends.size) }
                val movable = s.stops.isNotEmpty() && stopRows == s.stops.size
                Column(Modifier.onPlaced { order.top = it.positionInParent().y }) {
                    ends.forEachIndexed { i, end ->
                        val stop = end as? PlanEnd.Stop
                        val held = order.from == i
                        Column(
                            Modifier.zIndex(if (held) 1f else 0f).onSizeChanged { order.heights[i] = it.height.toFloat() }.graphicsLayer { translationY = order.shift(i) }
                                .then(if (held) Modifier.background(Fit.colors.inkRaised, RoundedCornerShape(20.dp)) else Modifier),
                        ) {
                            EndRow(
                                stop?.let { "${i + 1}" } ?: "B", if (stop != null) PinStop else PinTide, end, if (stop != null) s.stops.getOrNull(i) else s.finish, s.picking == end,
                                if (stop != null) "Choose a stop" else "Search a destination", { vm.pick(end); searching = true }, { vm.clear(end) },
                                handle = if (movable) ({ DragHandle(end, i, order, rows, vm::move) }) else null,
                            )
                            if (stop != null) Hairline(Modifier.padding(start = 52.dp))
                        }
                    }
                }
                if (s.finish != null && stopRows < PlanRunViewModel.MAX_STOPS) {
                    Hairline(Modifier.padding(start = 52.dp))
                    GlassButton("Add a stop", { vm.pick(PlanEnd.Stop(s.stops.size)); searching = true }, Modifier.padding(6.dp), ButtonKind.Glass, FitIcons.Plus)
                }
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(14.dp).widthIn(max = 640.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassIconButton(FitIcons.Locate, "Show where I am", {
                val fix = here
                if (access != LocationAccess.Ready) askLocation() else if (fix != null) focus = MapFocus(listOf(fix.at), request = ++located)
            }, Modifier.align(Alignment.End))
            Column(Modifier.fillMaxWidth().floatingGlass(RoundedCornerShape(34.dp), solidity = 0.8f).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SportChips(s.sport, vm::pick)
                RouteLine(s) { vm.route() }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice("Time", s.startsAt?.let { "${dayOf(it.toLocalDate())}, ${timeOf(it)}" } ?: "Any time") { details = true }
                    Choice("Distance", s.goalMeters?.let(::distance) ?: "Not set") { details = true }
                }
                if (s.isPast()) Text("That time has already passed. Pick a later one.", style = Fit.type.bodySmall, color = Fit.colors.danger)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassButton("Save plan", vm::save, Modifier.weight(1f), ButtonKind.Glass, enabled = s.ready && !s.isPast())
                    GlassButton("Start now", { begin {} }, Modifier.weight(1f), icon = FitIcons.Play, enabled = s.ready)
                }
                MapCredits()
            }
        }
    }
}

/** The two ends, about three stops and the button. More than that scrolls, so the map stays in view. */
private const val PANEL_DP = 330

internal fun stopPins(stops: List<Place>) = stops.mapIndexed { i, stop -> MapPin(stop.at, "${i + 1}", PinStop) }

internal fun stopCount(stops: Int) = if (stops == 1) "1 stop" else "$stops stops"

@Composable
private fun EndRow(letter: String, color: Color, end: PlanEnd, place: Place?, active: Boolean, hint: String, onClick: () -> Unit, onClear: () -> Unit, handle: (@Composable () -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ListRow(
            place?.name ?: hint,
            Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(if (active) Fit.accent.copy(alpha = 0.12f) else Color.Transparent).padding(horizontal = 8.dp),
            detail = place?.detail?.takeIf { it.isNotEmpty() } ?: end.label,
            onClick = onClick,
            leading = {
                Box(Modifier.size(30.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) { Text(letter, style = Fit.type.titleSmall, color = Color(0xFF14110F)) }
            },
        )
        if (place != null) GlassIconButton(FitIcons.Close, "Clear ${end.label.lowercase()}", onClear, size = 40.dp, floating = false)
        handle?.invoke()
    }
}

/** Which row is being dragged and how far. The rows keep their places until the drop, and only look moved. */
@Stable
private class RowOrder(private val count: Int) {
    var from by mutableIntStateOf(-1)
    var dy by mutableFloatStateOf(0f)
    val heights = FloatArray(count)
    /** Where the first of these rows starts in the scrolling panel. */
    var top = 0f

    fun topOf(row: Int): Float = (0 until row).sumOf { heights[it].toDouble() }.toFloat()

    /** Where the dragged row would land. A row gives way once the dragged one covers half of it. */
    val to: Int get() {
        if (from < 0) return -1
        val start = topOf(from) + dy
        val end = start + heights[from]
        fun middle(row: Int) = topOf(row) + heights[row] / 2
        return from + (from + 1 until count).count { end > middle(it) } - (0 until from).count { start < middle(it) }
    }

    fun shift(row: Int): Float {
        val target = to
        return when {
            from < 0 -> 0f
            row == from -> dy
            row in (from + 1)..target -> -heights[from]
            row in target until from -> heights[from]
            else -> 0f
        }
    }

    fun letGo() { from = -1; dy = 0f }
}

@Composable
private fun DragHandle(end: PlanEnd, row: Int, order: RowOrder, rows: ScrollState, onMove: (Int, Int) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val last = order.heights.lastIndex
    Box(
        Modifier.size(width = 36.dp, height = 48.dp)
            .semantics {
                contentDescription = "Move ${end.spoken}"
                customActions = listOfNotNull(
                    if (row > 0) CustomAccessibilityAction("Move up") { onMove(row, row - 1); true } else null,
                    if (row < last) CustomAccessibilityAction("Move down") { onMove(row, row + 1); true } else null,
                )
            }
            .pointerInput(order, row) {
                detectVerticalDragGestures(
                    onDragStart = { order.dy = 0f; order.from = row; haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                    onDragCancel = order::letGo,
                    onDragEnd = {
                        val to = order.to
                        // A real move brings new rows, which end the drag. Letting go here would flash the old order.
                        if (to == row) order.letGo() else onMove(row, to)
                    },
                ) { change, by ->
                    change.consume()
                    val before = order.to
                    order.dy += by
                    // At the edge of a long list the list moves along.
                    val seen = order.top + order.topOf(row) + order.dy - rows.value
                    if ((by < 0 && seen < 0) || (by > 0 && seen + order.heights[row] > rows.viewportSize)) order.dy += rows.dispatchRawDelta(by * 3)
                    if (order.to != before) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            },
        contentAlignment = Alignment.Center,
    ) { Icon(FitIcons.Grip, null, Modifier.size(20.dp), tint = Fit.colors.textMuted) }
}

/** One line on how far it is, or on what is still missing. */
@Composable
private fun RouteLine(s: PlanState, onRetry: () -> Unit) {
    val c = Fit.colors
    when (val route = s.route) {
        RouteState.Loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LoadingDots(size = 26.dp)
            Text("Finding a way on foot", style = Fit.type.bodyMedium, color = c.textMuted)
        }
        RouteState.Failed -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("The route didn't load. Check your internet.", Modifier.weight(1f), style = Fit.type.bodyMedium, color = c.text)
            GlassButton("Try again", onRetry, kind = ButtonKind.Glass)
        }
        is RouteState.Ready -> Text(
            (if (route.route.direct) "No footpath found, so this is a straight line. " else "") + explain(s),
            style = Fit.type.bodyMedium, color = c.text,
        )
        RouteState.None -> Text(
            when {
                s.start == null -> "Tap the map to set the start, or search for it above."
                s.goalHalfKm != null -> "Run ${distance(s.goalHalfKm * 500)} from here, or tap the map to add a destination."
                else -> "Tap the map to set the destination, or search for it above."
            },
            style = Fit.type.bodyMedium, color = c.text,
        )
    }
}

private fun explain(s: PlanState): String {
    val route = s.routeMeters ?: return ""
    val goal = s.goalMeters ?: route
    val way = (if (s.roundTrip) "there and back" else "on foot") + if (s.stops.isEmpty()) "" else ", with ${stopCount(s.stops.size)}"
    return when {
        goal > route + 50 -> "${distance(route)} $way. Then keep going until you reach ${distance(goal)}."
        goal < route - 50 -> "${distance(route)} $way. You reach your ${distance(goal)} before the end."
        else -> "${distance(route)} $way."
    }
}

@Composable
private fun RowScope.Choice(label: String, value: String, onClick: () -> Unit) {
    Column(Modifier.weight(1f).springyClick("Change") { onClick() }.restingGlass(RoundedCornerShape(20.dp)).padding(horizontal = 14.dp, vertical = 10.dp)) {
        Text(label, style = Fit.type.labelMedium, color = Fit.colors.textMuted)
        Text(value, style = Fit.type.titleMedium, color = Fit.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SearchSheet(vm: PlanRunViewModel, end: PlanEnd, located: Boolean, onDone: () -> Unit, access: LocationAccess, onAsk: () -> Unit) {
    val query by vm.query.collectAsStateWithLifecycle()
    val search by vm.search.collectAsStateWithLifecycle()
    val box = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { box.requestFocus() } }
    GlassField(query, vm::query, "Search a place", Modifier.focusRequester(box), hint = "Park, street or area", icon = FitIcons.Search, showLabel = false, keyboard = KeyboardOptions(imeAction = ImeAction.Search))
    when (val found = search) {
        SearchState.Idle -> {
            ListRow(
                "Use my live location",
                detail = when { access == LocationAccess.Off -> "Location is off. Tap to turn it on."; access == LocationAccess.NotAllowed -> "Tap to allow it"; located -> "Where you are now"; else -> "Looking for GPS" },
                onClick = { if (access != LocationAccess.Ready) onAsk() else if (located) { vm.useHere(); onDone() } },
                leading = { IconBadge(FitIcons.Locate, Fit.accent) },
            )
            ListRow("Choose on the map", detail = "Tap the spot for ${end.spoken}", onClick = onDone, leading = { IconBadge(FitIcons.MapPin, Fit.accent) })
        }
        SearchState.Busy -> Loading("Searching", size = 44.dp)
        SearchState.Failed -> {
            Text("Search needs internet. Check your connection and try again.", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
            GlassButton("Try again", { vm.query(query) }, Modifier.fillMaxWidth(), ButtonKind.Glass)
        }
        is SearchState.Found -> {
            if (found.places.isEmpty()) Text("Nothing found for \"$query\". Try a shorter name, or tap the spot on the map.", style = Fit.type.bodyMedium, color = Fit.colors.textMuted)
            found.places.forEach { place -> ListRow(place.name, detail = place.detail, onClick = { vm.choose(place); onDone() }, leading = { IconBadge(FitIcons.MapPin, Fit.accent) }) }
        }
    }
}

@Composable
private fun DetailsSheet(vm: PlanRunViewModel, s: PlanState) {
    val muted = Fit.colors.textMuted
    val today = remember { LocalDate.now() }
    Text("Day", style = Fit.type.titleSmall, color = muted)
    ChipRow {
        GlassChip("Any time", s.date == null, { vm.change { it.copy(date = null) } })
        for (ahead in 0L..13L) {
            val day = today.plusDays(ahead)
            GlassChip(dayOf(day, today), s.date == day, { vm.change { it.copy(date = day) } })
        }
    }
    if (s.date != null) {
        Reading("Start time", timeOf(s.date.atTime(s.time)))
        RulerPicker(s.slot, 0..287, "Start time", { timeOf(today.atTime(LocalTime.of(it / 12, it % 12 * 5))) }, { v -> vm.change { it.copy(slot = v) } }) { if (it % 12 == 0) hour(it / 12) else null }
        if (s.isPast()) Text("That time has already passed.", style = Fit.type.bodySmall, color = Fit.colors.danger)
    }
    Hairline()
    val shown = s.goalHalfKm ?: ((s.routeMeters ?: 3_000) / 500f).roundToInt().coerceIn(1, 84)
    Reading("Distance", s.goalMeters?.let(::distance) ?: "Not set")
    RulerPicker(shown, 1..84, "Distance", { "${it / 2f} kilometres" }, { v -> vm.change { it.copy(goalHalfKm = v) } }, spacing = 16.dp) { if (it % 2 == 0) "${it / 2}" else null }
    if (s.finish != null) {
        if (s.goalHalfKm != null) GlassChip("Same as the route", false, { vm.change { it.copy(goalHalfKm = null) } }, icon = FitIcons.Route)
        ToggleRow("Run back to the start", "Doubles the route", s.roundTrip, { on -> vm.change { it.copy(roundTrip = on) } })
    }
    Hairline()
    GlassField(s.name, { t -> vm.change { it.copy(name = t.take(60)) } }, "Name", hint = s.copy(name = "").title)
    Text("Run with", style = Fit.type.titleSmall, color = muted)
    vm.friends.forEach { f ->
        ToggleRow(f.name, null, f.id in s.invited, { vm.change { d -> d.copy(invited = if (f.id in d.invited) d.invited - f.id else d.invited + f.id) } }, leading = { Avatar(f, 36.dp) })
    }
    SampleNote("These friends are examples. Nobody is invited yet.")
}

@Composable
private fun Reading(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = Fit.type.titleSmall, color = Fit.colors.textMuted)
        Text(value, style = Fit.type.headlineSmall, color = Fit.colors.text)
    }
}

private fun hour(h: Int): String = when { h == 0 -> "12 am"; h < 12 -> "$h am"; h == 12 -> "12 pm"; else -> "${h - 12} pm" }
