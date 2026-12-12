package com.moneole.hub.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneole.hub.data.EdRepository
import com.moneole.hub.data.local.SecureStore
import com.moneole.hub.domain.GradesData
import com.moneole.hub.domain.HomeworkData
import com.moneole.hub.domain.Lesson
import com.moneole.hub.domain.UserProfile
import com.moneole.hub.domain.VieScolaireData
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import java.time.LocalDate

data class HomeUiState(
    val profile: UserProfile? = null,
    val grades: LoadState<GradesData> = LoadState.Loading,
    val homework: LoadState<HomeworkData> = LoadState.Loading,
    val lessons: LoadState<List<Lesson>> = LoadState.Loading,
    val vieScolaire: LoadState<VieScolaireData> = LoadState.Loading,
    val refreshing: Boolean = false,
) {
    private val all get() = listOf(grades, homework, lessons, vieScolaire)
    /** Synchronisation la plus ancienne parmi les blocs affichés. */
    val lastSync: Long? get() = all.mapNotNull { it.syncedAt }.minOrNull()
    val offline: Boolean get() = all.any { it.isOffline }
}

class HomeViewModel(private val repo: EdRepository, store: SecureStore) : ViewModel() {
    private val today = LocalDate.now()

    private val grades = Loader(this, "Aucune note pour le moment.", GradesData::isEmpty,
        repo::cachedGrades, repo::grades)
    private val homework = Loader(this, "Aucun devoir à venir.", HomeworkData::isEmpty,
        repo::cachedHomework, repo::homework)
    private val lessons = Loader(this, "Aucun cours prévu.", { l: List<Lesson> -> l.isEmpty() },
        { repo.cachedTimetable(today, today.plusDays(3)) }, { f -> repo.timetable(today, today.plusDays(3), f) })
    private val vie = Loader(this, "Rien à signaler.", { v: VieScolaireData -> v.absences.isEmpty() && v.sanctions.isEmpty() },
        repo::cachedVieScolaire, repo::vieScolaire)

    private val refreshing = combine(grades.refreshing, homework.refreshing, lessons.refreshing, vie.refreshing) { a, b, c, d ->
        a || b || c || d
    }

    val state: StateFlow<HomeUiState> = combine(
        combine(store.profileFlow, grades.state, homework.state) { p, g, h -> Triple(p, g, h) },
        lessons.state, vie.state, refreshing,
    ) { (p, g, h), l, v, r ->
        HomeUiState(p, g, h, l, v, r)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, HomeUiState(profile = store.profile))

    val message = grades.message

    init { load(force = false) }

    fun refresh() = load(force = true)

    private fun load(force: Boolean) {
        grades.load(force); homework.load(force); lessons.load(force); vie.load(force)
    }

    fun consumeMessage() = grades.consumeMessage()
}
