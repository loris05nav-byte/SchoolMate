package com.moneole.hub.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneole.hub.data.EdRepository
import com.moneole.hub.domain.Lesson
import com.moneole.hub.utils.endOfWeek
import com.moneole.hub.utils.matchesQuery
import com.moneole.hub.utils.startOfWeek
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import java.time.LocalDate

enum class TimetableMode(val label: String) { DAY("Jour"), WEEK("Semaine") }

data class TimetableUiState(
    val load: LoadState<List<Lesson>> = LoadState.Loading,
    val refreshing: Boolean = false,
    val date: LocalDate = LocalDate.now(),
    val mode: TimetableMode = TimetableMode.DAY,
    val query: String = "",
    val subjectCode: String? = null,
    val subjects: List<Pair<String, String>> = emptyList(),
    /** Cours groupés par jour (un seul jour en vue Jour). */
    val days: List<Pair<LocalDate, List<Lesson>>> = emptyList(),
)

class TimetableViewModel(private val repo: EdRepository) : ViewModel() {
    private val date = MutableStateFlow(LocalDate.now())
    private val mode = MutableStateFlow(TimetableMode.DAY)
    private val query = MutableStateFlow("")
    private val subject = MutableStateFlow<String?>(null)
    private var weekStart: LocalDate = date.value.startOfWeek()

    private val loaders = HashMap<LocalDate, Loader<List<Lesson>>>()
    private val current = MutableStateFlow(loaderFor(weekStart))

    private fun loaderFor(start: LocalDate): Loader<List<Lesson>> = loaders.getOrPut(start) {
        Loader(this, "Aucun cours cette semaine.", { l: List<Lesson> -> l.isEmpty() },
            { repo.cachedTimetable(start, start.endOfWeek()) }, { f -> repo.timetable(start, start.endOfWeek(), f) })
            .also { it.load() }
    }

    private val loadFlow = current.flatMapLatestState { it.state }
    private val refreshingFlow = current.flatMapLatestState { it.refreshing }

    val state: StateFlow<TimetableUiState> = combine(
        combine(loadFlow, refreshingFlow, date, mode) { l, r, d, m -> Quad(l, r, d, m) },
        query, subject,
    ) { (load, refreshing, d, m), q, sub ->
        val lessons = (load as? LoadState.Success)?.data.orEmpty()
        val subjects = lessons.filter { it.subjectCode.isNotBlank() }
            .map { it.subjectCode to it.subjectName }.distinctBy { it.first }.sortedBy { it.second }
        val filtered = lessons
            .filter { sub == null || it.subjectCode == sub }
            .filter { matchesQuery(q, it.subjectName, it.teacher, it.room) }
        val days = when (m) {
            TimetableMode.DAY -> listOf(d to filtered.filter { it.date == d })
            TimetableMode.WEEK -> filtered.groupBy { it.date }.toSortedMap().map { it.key to it.value }
        }
        TimetableUiState(load, refreshing, d, m, q, sub, subjects, days)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, TimetableUiState())

    val message: kotlinx.coroutines.flow.Flow<String?> = current.flatMapLatestState { it.message }

    fun refresh() = current.value.load(force = true, showCacheFirst = false)
    fun consumeMessage() = current.value.consumeMessage()
    fun setMode(m: TimetableMode) { mode.value = m }
    fun setQuery(q: String) { query.value = q }
    fun setSubject(code: String?) { subject.value = code }
    fun today() = goTo(LocalDate.now())
    fun goToDate(d: LocalDate) { mode.value = TimetableMode.DAY; goTo(d) }
    fun previous() = goTo(if (mode.value == TimetableMode.DAY) date.value.minusDays(1) else date.value.minusWeeks(1))
    fun next() = goTo(if (mode.value == TimetableMode.DAY) date.value.plusDays(1) else date.value.plusWeeks(1))

    private fun goTo(d: LocalDate) {
        date.update { d }
        val start = d.startOfWeek()
        if (start != weekStart) {
            weekStart = start
            current.value = loaderFor(start)
        }
    }
}

data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
