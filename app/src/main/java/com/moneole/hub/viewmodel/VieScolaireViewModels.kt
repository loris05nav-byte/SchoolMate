package com.moneole.hub.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneole.hub.data.EdRepository
import com.moneole.hub.domain.AbsenceItem
import com.moneole.hub.domain.SanctionItem
import com.moneole.hub.domain.VieScolaireData
import com.moneole.hub.utils.matchesQuery
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers

enum class AbsenceFilter(val label: String) { ALL("Tout"), ABSENCES("Absences"), DELAYS("Retards"), UNJUSTIFIED("Non justifiées") }

data class AbsencesUiState(
    val load: LoadState<VieScolaireData> = LoadState.Loading,
    val refreshing: Boolean = false,
    val query: String = "",
    val filter: AbsenceFilter = AbsenceFilter.ALL,
    val items: List<AbsenceItem> = emptyList(),
    val totalAbsences: Int = 0,
    val totalDelays: Int = 0,
    val unjustified: Int = 0,
)

class AbsencesViewModel(repo: EdRepository) : ViewModel() {
    private val loader = Loader(this, "Aucune absence ni retard. Bravo !", { v: VieScolaireData -> v.absences.isEmpty() },
        repo::cachedVieScolaire, repo::vieScolaire)
    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(AbsenceFilter.ALL)
    val message = loader.message

    val state: StateFlow<AbsencesUiState> = combine(loader.state, loader.refreshing, query, filter) { load, r, q, f ->
        val all = (load as? LoadState.Success)?.data?.absences.orEmpty()
        val items = all.filter {
            when (f) {
                AbsenceFilter.ALL -> true
                AbsenceFilter.ABSENCES -> !it.isDelay
                AbsenceFilter.DELAYS -> it.isDelay
                AbsenceFilter.UNJUSTIFIED -> !it.justified
            }
        }.filter { matchesQuery(q, it.label, it.reason, it.displayDate, it.comment) }
        AbsencesUiState(load, r, q, f, items, all.count { !it.isDelay }, all.count { it.isDelay }, all.count { !it.justified })
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, AbsencesUiState())

    init { loader.load() }
    fun refresh() = loader.load(force = true)
    fun consumeMessage() = loader.consumeMessage()
    fun setQuery(q: String) { query.value = q }
    fun setFilter(f: AbsenceFilter) { filter.value = f }
}

enum class SanctionFilter(val label: String) { ALL("Tout"), SANCTIONS("Sanctions"), PUNISHMENTS("Punitions"), ENCOURAGEMENTS("Encouragements") }

data class VieScolaireUiState(
    val load: LoadState<VieScolaireData> = LoadState.Loading,
    val refreshing: Boolean = false,
    val query: String = "",
    val filter: SanctionFilter = SanctionFilter.ALL,
    val items: List<SanctionItem> = emptyList(),
)

class VieScolaireViewModel(repo: EdRepository) : ViewModel() {
    private val loader = Loader(this, "Aucune sanction, punition ou encouragement.", { v: VieScolaireData -> v.sanctions.isEmpty() },
        repo::cachedVieScolaire, repo::vieScolaire)
    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(SanctionFilter.ALL)
    val message = loader.message

    val state: StateFlow<VieScolaireUiState> = combine(loader.state, loader.refreshing, query, filter) { load, r, q, f ->
        val items = (load as? LoadState.Success)?.data?.sanctions.orEmpty().filter {
            when (f) {
                SanctionFilter.ALL -> true
                SanctionFilter.SANCTIONS -> !it.isEncouragement && !it.isPunishment
                SanctionFilter.PUNISHMENTS -> it.isPunishment
                SanctionFilter.ENCOURAGEMENTS -> it.isEncouragement
            }
        }.filter { matchesQuery(q, it.label, it.reason, it.by, it.type, it.comment) }
        VieScolaireUiState(load, r, q, f, items)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, VieScolaireUiState())

    init { loader.load() }
    fun refresh() = loader.load(force = true)
    fun consumeMessage() = loader.consumeMessage()
    fun setQuery(q: String) { query.value = q }
    fun setFilter(f: SanctionFilter) { filter.value = f }
}
