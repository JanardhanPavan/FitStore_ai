package com.fitstore.app.feature.welcome

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitstore.app.core.data.AccountRepository
import com.fitstore.app.core.model.Profile
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthForm(
    val creating: Boolean = true,
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val nameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val busy: Boolean = false,
    val problem: String? = null,
)

object AuthRules {
    private val email = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$")
    const val MIN_PASSWORD = 8

    fun name(value: String) = if (value.isBlank()) "Add your name so we know what to call you" else null
    fun email(value: String) = if (email.matches(value.trim())) null else "Use an email like name@example.com"
    fun password(value: String) = if (value.length >= MIN_PASSWORD) null else "Use at least $MIN_PASSWORD characters"
}

@HiltViewModel
class WelcomeViewModel @Inject constructor(private val account: AccountRepository) : ViewModel() {
    private val _form = MutableStateFlow(AuthForm())
    val form: StateFlow<AuthForm> = _form.asStateFlow()
    val profile: StateFlow<Profile> = account.profile

    fun mode(creating: Boolean) = _form.update { AuthForm(creating, it.name, it.email, it.password) }
    fun name(v: String) = _form.update { it.copy(name = v, nameError = null) }
    fun email(v: String) = _form.update { it.copy(email = v, emailError = null) }
    fun password(v: String) = _form.update { it.copy(password = v, passwordError = null) }
    fun checkName() = _form.update { it.copy(nameError = if (it.name.isEmpty()) null else AuthRules.name(it.name)) }
    fun checkEmail() = _form.update { it.copy(emailError = if (it.email.isEmpty()) null else AuthRules.email(it.email)) }

    fun submit() {
        val f = _form.value
        if (f.busy) return
        val checked = f.copy(
            nameError = if (f.creating) AuthRules.name(f.name) else null,
            emailError = AuthRules.email(f.email),
            passwordError = AuthRules.password(f.password),
            problem = null,
        )
        _form.value = checked
        if (listOfNotNull(checked.nameError, checked.emailError, checked.passwordError).isNotEmpty()) return
        _form.value = checked.copy(busy = true)
        viewModelScope.launch {
            val email = f.email.trim()
            val result = if (f.creating) account.register(f.name, email, f.password) else account.signIn(email, f.password)
            _form.update { it.copy(busy = false, password = "", problem = if (result.isFailure) "We could not sign you in. Check your connection and try again." else null) }
        }
    }

    fun change(profile: Profile) = account.saveProfile(profile)
    fun finish() = account.finishSetup()
}
