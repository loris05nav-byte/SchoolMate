package com.moneole.hub.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneole.hub.data.DoubleAuthChoice
import com.moneole.hub.data.EdAuthRepository
import com.moneole.hub.data.LoginOutcome
import com.moneole.hub.data.local.SecureStore
import com.moneole.hub.data.remote.pronote.PronoteClient
import com.moneole.hub.data.remote.pronote.PronoteException
import com.moneole.hub.domain.SchoolSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DoubleAuthUi(val question: String, val choices: List<DoubleAuthChoice>)

data class LoginUiState(
    val source: SchoolSource = SchoolSource.ECOLEDIRECTE,
    val pronoteEnabled: Boolean = true,
    val identifiant: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val remember: Boolean = true,
    val pronoteUrl: String = "",
    val pronoteUser: String = "",
    val pronotePassword: String = "",
    val loading: Boolean = false,
    val error: String? = null,
    val info: String? = null,
    val doubleAuth: DoubleAuthUi? = null,
    val loggedIn: Boolean = false,
) {
    val canSubmit: Boolean
        get() = !loading && when (source) {
            SchoolSource.ECOLEDIRECTE -> identifiant.isNotBlank() && password.isNotEmpty()
            SchoolSource.PRONOTE -> pronoteUrl.isNotBlank() && pronoteUser.isNotBlank() && pronotePassword.isNotEmpty()
        }
}

class LoginViewModel(
    private val auth: EdAuthRepository,
    private val pronote: PronoteClient,
    private val store: SecureStore,
    initialMessage: String?,
) : ViewModel() {

    private val form = MutableStateFlow(
        LoginUiState(
            identifiant = store.lastIdentifiant.orEmpty(),
            pronoteUrl = store.pronoteUrl.orEmpty(),
            pronoteUser = store.pronoteUser.orEmpty(),
            error = initialMessage,
        ),
    )

    val state: StateFlow<LoginUiState> = combine(form, store.pronoteEnabled) { f, enabled ->
        f.copy(pronoteEnabled = enabled, source = if (enabled) f.source else SchoolSource.ECOLEDIRECTE)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, form.value)

    fun setSource(s: SchoolSource) = form.update { it.copy(source = s, error = null, info = null) }
    fun setIdentifiant(v: String) = form.update { it.copy(identifiant = v, error = null) }
    fun setPassword(v: String) = form.update { it.copy(password = v, error = null) }
    fun togglePasswordVisible() = form.update { it.copy(passwordVisible = !it.passwordVisible) }
    fun setRemember(v: Boolean) = form.update { it.copy(remember = v) }
    fun setPronoteUrl(v: String) = form.update { it.copy(pronoteUrl = v, error = null, info = null) }
    fun setPronoteUser(v: String) = form.update { it.copy(pronoteUser = v, error = null, info = null) }
    fun setPronotePassword(v: String) = form.update { it.copy(pronotePassword = v, error = null, info = null) }
    fun dismissDoubleAuth() = form.update { it.copy(doubleAuth = null) }

    fun submit() {
        val s = state.value
        if (!s.canSubmit) return
        when (s.source) {
            SchoolSource.ECOLEDIRECTE -> run {
                form.update { it.copy(loading = true, error = null) }
                handle { auth.login(s.identifiant, s.password, s.remember) }
            }
            SchoolSource.PRONOTE -> pronoteLogin(save = true)
        }
    }

    fun answerDoubleAuth(choice: DoubleAuthChoice) {
        form.update { it.copy(loading = true, doubleAuth = null, error = null) }
        handle { auth.submitDoubleAuth(choice) }
    }

    fun testPronote() = pronoteLogin(save = false)

    private fun pronoteLogin(save: Boolean) {
        val s = state.value
        if (s.pronoteUrl.isBlank() || s.pronoteUser.isBlank() || s.pronotePassword.isEmpty()) {
            form.update { it.copy(error = "Renseigne l'URL, l'identifiant et le mot de passe Pronote.") }
            return
        }
        form.update { it.copy(loading = true, error = null, info = null) }
        viewModelScope.launch {
            try {
                val profile = pronote.login(s.pronoteUrl, s.pronoteUser, s.pronotePassword)
                store.pronoteUrl = s.pronoteUrl.trim()
                store.pronoteUser = s.pronoteUser.trim()
                if (save) {
                    store.saveProfile(profile)
                    form.update { it.copy(loading = false, loggedIn = true, pronotePassword = "") }
                } else {
                    form.update { it.copy(loading = false, info = "Connexion Pronote réussie : ${profile.fullName}") }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: PronoteException) {
                form.update { it.copy(loading = false, error = e.message) }
            } catch (e: Exception) {
                form.update { it.copy(loading = false, error = "Connexion Pronote impossible (${e.javaClass.simpleName}).") }
            }
        }
    }

    private fun handle(block: suspend () -> LoginOutcome) {
        viewModelScope.launch {
            val outcome = try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LoginOutcome.Failure("Connexion impossible, réessaie.")
            }
            when (outcome) {
                is LoginOutcome.Success -> form.update { it.copy(loading = false, loggedIn = true, password = "") }
                is LoginOutcome.DoubleAuth -> form.update {
                    it.copy(loading = false, doubleAuth = DoubleAuthUi(outcome.question, outcome.choices))
                }
                is LoginOutcome.Failure -> form.update { it.copy(loading = false, error = outcome.message) }
            }
        }
    }
}
