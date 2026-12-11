package com.moneole.hub.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneole.hub.di.AppContainer
import com.moneole.hub.domain.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Paramètres, profil et déconnexion. */
class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    val profile: StateFlow<UserProfile?> = container.store.profileFlow
    val darkMode: StateFlow<Boolean> = container.store.darkMode
    val pronoteEnabled: StateFlow<Boolean> = container.store.pronoteEnabled

    private val _loggedOut = MutableStateFlow(false)
    val loggedOut: StateFlow<Boolean> = _loggedOut.asStateFlow()

    fun setDarkMode(v: Boolean) = container.store.setDarkMode(v)
    fun setPronoteEnabled(v: Boolean) = container.store.setPronoteEnabled(v)

    fun logout() {
        viewModelScope.launch {
            container.logout()
            _loggedOut.value = true
        }
    }
}
