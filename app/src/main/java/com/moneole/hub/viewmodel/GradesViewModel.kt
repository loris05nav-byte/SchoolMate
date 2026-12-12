package com.moneole.hub.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneole.hub.data.EdRepository
import com.moneole.hub.domain.Grade
import com.moneole.hub.domain.GradesData
import com.moneole.hub.domain.Period
import com.moneole.hub.utils.matchesQuery
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update

enum class GradeSort(val label: String) { DATE("Par date"), VALUE("Par note") }
enum class GradesTab(val label: String) { GRADES("Notes"), AVERAGES("Moyennes") }

data class GradesFilters(
    val query: String = "",
    val periodCode: String? = null,
    val subjectCode: String? = null,
    val sort: GradeSort = GradeSort.DATE,
    val tab: GradesTab = GradesTab.GRADES,
)

data class GradesUiState(
    val load: LoadState<GradesData> = LoadState.Loading,
    val refreshing: Boolean = false,
    val filters: GradesFilters = GradesFilters(),
    val periods: List<Period> = emptyList(),
    val selectedPeriod: Period? = null,
    val subjects: List<Pair<String, String>> = emptyList(),
    val grades: List<Grade> = emptyList(),
)

class GradesViewModel(repo: EdRepository) : ViewModel() {
    private val loader = Loader(this, "Aucune note publiée pour le moment.", GradesData::isEmpty,
        repo::cachedGrades, repo::grades)
    private val filters = MutableStateFlow(GradesFilters())
    val message = loader.message

    val state: StateFlow<GradesUiState> = combine(loader.state, loader.refreshing, filters) { load, refreshing, f ->
        val data = (load as? LoadState.Success)?.data
        val periods = data?.periods.orEmpty()
        val period = periods.firstOrNull { it.code == f.periodCode } ?: data?.currentPeriod()
        val inPeriod = data?.grades.orEmpty().filter { period == null || it.periodCode == period.code || period.isAnnual }
        val subjects = inPeriod.map { it.subjectCode to it.subjectName }.distinctBy { it.first }.sortedBy { it.second }
        val grades = inPeriod
            .filter { f.subjectCode == null || it.subjectCode == f.subjectCode }
            .filter { matchesQuery(f.query, it.title, it.subjectName, it.comment, it.type) }
            .let { list ->
                when (f.sort) {
                    GradeSort.DATE -> list.sortedByDescending { it.date }
                    GradeSort.VALUE -> list.sortedByDescending { it.on20 ?: -1.0 }
                }
            }
        GradesUiState(load, refreshing, f.copy(periodCode = period?.code), periods, period, subjects, grades)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, GradesUiState())

    init { loader.load() }

    fun refresh() = loader.load(force = true)
    fun consumeMessage() = loader.consumeMessage()
    fun setQuery(q: String) = filters.update { it.copy(query = q) }
    fun setPeriod(code: String) = filters.update { it.copy(periodCode = code, subjectCode = null) }
    fun setSubject(code: String?) = filters.update { it.copy(subjectCode = code) }
    fun setSort(s: GradeSort) = filters.update { it.copy(sort = s) }
    fun setTab(t: GradesTab) = filters.update { it.copy(tab = t) }
}
