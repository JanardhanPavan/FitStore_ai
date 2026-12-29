package com.fitstore.app.feature.body

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitstore.app.core.data.AccountRepository
import com.fitstore.app.core.data.BodyRepository
import com.fitstore.app.core.domain.BodyNow
import com.fitstore.app.core.domain.BodyProgress
import com.fitstore.app.core.model.BodyRecord
import com.fitstore.app.core.model.Profile
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class BodyUi(val profile: Profile, val body: BodyNow)

@HiltViewModel
class BodyViewModel @Inject constructor(account: AccountRepository, bodies: BodyRepository) : ViewModel() {
    private fun ui(p: Profile, r: BodyRecord) = BodyUi(p, BodyProgress.now(p, r, LocalDate.now()))

    val ui: StateFlow<BodyUi> = combine(account.profile, bodies.record, ::ui)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(2_000), ui(account.profile.value, bodies.record.value))
}
