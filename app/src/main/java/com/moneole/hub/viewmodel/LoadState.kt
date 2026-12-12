package com.moneole.hub.viewmodel

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.ui.platform.LocalContext
import com.moneole.hub.MonEcoleApp
import com.moneole.hub.di.AppContainer
import com.moneole.hub.domain.AppError
import com.moneole.hub.domain.Synced
import com.moneole.hub.domain.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Etats communs à tous les écrans. */
sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Success<T>(val data: T, val syncedAt: Long, val offline: Boolean) : LoadState<T>
    data class Empty(val message: String, val syncedAt: Long? = null, val offline: Boolean = false) : LoadState<Nothing>
    data class Error(val message: String) : LoadState<Nothing>
}

val LoadState<*>.syncedAt: Long?
    get() = when (this) {
        is LoadState.Success -> syncedAt
        is LoadState.Empty -> syncedAt
        else -> null
    }

val LoadState<*>.isOffline: Boolean
    get() = when (this) {
        is LoadState.Success -> offline
        is LoadState.Empty -> offline
        else -> false
    }

/**
 * Charge une ressource : affiche d'abord le cache (s'il existe) puis rafraîchit depuis l'API.
 * En cas d'échec réseau sans cache : état Error avec bouton Réessayer. Jamais de donnée inventée.
 */
class Loader<T>(
    private val owner: ViewModel,
    private val emptyMessage: String,
    private val isEmpty: (T) -> Boolean,
    private val cached: suspend () -> Synced<T>?,
    private val remote: suspend (force: Boolean) -> Synced<T>,
) {
    private val _state = MutableStateFlow<LoadState<T>>(LoadState.Loading)
    val state: StateFlow<LoadState<T>> = _state.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    /** Message ponctuel (erreur pendant un rafraîchissement alors que des données sont affichées). */
    val message: StateFlow<String?> = _message.asStateFlow()

    fun consumeMessage() { _message.value = null }

    private var job: Job? = null

    /**
     * [force] = true : appel réseau obligatoire (pull-to-refresh, bouton Actualiser).
     * Sinon la donnée synchronisée il y a moins de 90 s est réutilisée sans requête.
     */
    fun load(force: Boolean = false, showCacheFirst: Boolean = true) {
        if (!force && job?.isActive == true) return
        job?.cancel()
        job = owner.viewModelScope.launch {
            _refreshing.value = true
            if (showCacheFirst && _state.value is LoadState.Loading) {
                runCatching { cached() }.getOrNull()?.let { _state.value = toState(it) }
            }
            try {
                _state.value = toState(remote(force))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                val current = _state.value
                if (e is AppError.Unsupported) {
                    _state.value = LoadState.Empty(e.userMessage())
                } else if (current is LoadState.Success || current is LoadState.Empty) {
                    _message.value = e.userMessage()
                    _state.update { s ->
                        when (s) {
                            is LoadState.Success -> s.copy(offline = true)
                            is LoadState.Empty -> s.copy(offline = true)
                            else -> s
                        }
                    }
                } else {
                    _state.value = LoadState.Error(e.userMessage())
                }
            } finally {
                _refreshing.value = false
            }
        }
    }

    fun set(state: LoadState<T>) { _state.value = state }

    private fun toState(s: Synced<T>): LoadState<T> =
        if (isEmpty(s.data)) LoadState.Empty(emptyMessage, s.syncedAt, s.offline)
        else LoadState.Success(s.data, s.syncedAt, s.offline)
}

/** Fabrique de ViewModel à partir du conteneur de dépendances. */
@Composable
inline fun <reified VM : ViewModel> appViewModel(
    key: String? = null,
    crossinline create: (AppContainer) -> VM,
): VM {
    val container = (LocalContext.current.applicationContext as MonEcoleApp).container
    return viewModel(key = key, factory = viewModelFactory { initializer { create(container) } })
}
