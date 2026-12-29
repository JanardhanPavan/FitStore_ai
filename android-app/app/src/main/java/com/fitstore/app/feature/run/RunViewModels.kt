package com.fitstore.app.feature.run

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.fitstore.app.core.data.RunRepository
import com.fitstore.app.core.data.SettingsRepository
import com.fitstore.app.core.model.Friend
import com.fitstore.app.core.model.LiveRun
import com.fitstore.app.core.model.RunRecord
import com.fitstore.app.core.model.RunRoute
import com.fitstore.app.core.model.SharedRun
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

data class RunSetup(val route: RunRoute, val with: Set<String> = emptySet(), val share: Boolean = false)

data class PlanDraft(val title: String = "", val route: RunRoute, val daysAhead: Int = 1, val hour: Int = 6, val invited: Set<String> = emptySet())

@HiltViewModel
class RunViewModel @Inject constructor(private val repo: RunRepository, settings: SettingsRepository) : ViewModel() {
    val routes: List<RunRoute> = repo.routes
    val friends: List<Friend> = repo.friends
    val history: StateFlow<List<RunRecord>> = repo.history
    val shared: StateFlow<List<SharedRun>> = repo.sharedRuns
    val live: StateFlow<LiveRun> = repo.live
    val setup = MutableStateFlow(RunSetup(routes.first(), share = settings.settings.value.shareRunsByDefault))
    val draft = MutableStateFlow(PlanDraft(route = routes.first()))

    fun route(r: RunRoute) = setup.update { it.copy(route = r) }
    fun toggle(f: Friend) = setup.update { s -> s.copy(with = if (f.id in s.with) s.with - f.id else s.with + f.id) }
    fun share(on: Boolean) = setup.update { it.copy(share = on) }

    fun start() {
        val s = setup.value
        repo.start(s.route, friends.filter { it.id in s.with }, s.share)
    }

    fun join(run: SharedRun) = repo.setJoined(run.id, !run.joined)
    fun draft(change: (PlanDraft) -> PlanDraft) = draft.update(change)

    fun savePlan() {
        val d = draft.value
        repo.plan(d.title.trim().ifEmpty { d.route.name }, d.route, LocalDate.now().plusDays(d.daysAhead.toLong()).atTime(LocalTime.of(d.hour, 0)), friends.filter { it.id in d.invited })
        draft.value = PlanDraft(route = routes.first())
    }
}

@HiltViewModel
class LiveRunViewModel @Inject constructor(private val repo: RunRepository) : ViewModel() {
    val run: StateFlow<LiveRun> = repo.live
    fun pause() = repo.pause()
    fun resume() = repo.resume()
    fun share(on: Boolean) = repo.setSharing(on)
    fun finish(): Long? = repo.finish()?.id
}

@HiltViewModel
class RunSummaryViewModel @Inject constructor(handle: SavedStateHandle, repo: RunRepository) : ViewModel() {
    val run: RunRecord? = repo.history.value.find { it.id == handle.get<String>("id")?.toLongOrNull() }
}
