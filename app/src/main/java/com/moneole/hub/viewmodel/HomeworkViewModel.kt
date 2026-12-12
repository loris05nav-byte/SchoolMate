package com.moneole.hub.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneole.hub.data.EdRepository
import com.moneole.hub.domain.Attachment
import com.moneole.hub.domain.Homework
import com.moneole.hub.domain.HomeworkData
import com.moneole.hub.domain.userMessage
import com.moneole.hub.utils.endOfWeek
import com.moneole.hub.utils.matchesQuery
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

enum class HomeworkStatus(val label: String) { TODO("À faire"), LATE("En retard"), DONE("Faits"), ALL("Tous") }

data class HomeworkSection(val title: String, val items: List<Homework>)

data class HomeworkUiState(
    val load: LoadState<HomeworkData> = LoadState.Loading,
    val refreshing: Boolean = false,
    val query: String = "",
    val status: HomeworkStatus = HomeworkStatus.TODO,
    val subjectCode: String? = null,
    val subjects: List<Pair<String, String>> = emptyList(),
    val sections: List<HomeworkSection> = emptyList(),
    val pending: Set<Long> = emptySet(),
    val downloading: Set<Long> = emptySet(),
)

class HomeworkViewModel(private val repo: EdRepository, private val appContext: Context) : ViewModel() {
    private val loader = Loader(this, "Aucun devoir dans le cahier de textes.", HomeworkData::isEmpty,
        repo::cachedHomework, repo::homework)
    private val query = MutableStateFlow("")
    private val status = MutableStateFlow(HomeworkStatus.TODO)
    private val subject = MutableStateFlow<String?>(null)
    private val pending = MutableStateFlow<Set<Long>>(emptySet())
    private val downloading = MutableStateFlow<Set<Long>>(emptySet())
    private val localDone = MutableStateFlow<Map<Long, Boolean>>(emptyMap())

    private val _openFile = MutableSharedFlow<File>(extraBufferCapacity = 1)
    val openFile: SharedFlow<File> = _openFile
    private val _snack = MutableStateFlow<String?>(null)
    val snack: StateFlow<String?> = _snack

    val state: StateFlow<HomeworkUiState> = combine(
        combine(loader.state, loader.refreshing, localDone) { l, r, d -> Triple(l, r, d) },
        combine(query, status, subject) { q, s, sub -> Triple(q, s, sub) },
        pending, downloading,
    ) { (load, refreshing, done), (q, st, sub), pend, dl ->
        val today = LocalDate.now()
        val items = (load as? LoadState.Success)?.data?.items.orEmpty().map { h -> done[h.id]?.let { h.copy(done = it) } ?: h }
        val subjects = items.map { it.subjectCode to it.subjectName }.distinctBy { it.first }.sortedBy { it.second }
        val filtered = items
            .filter { sub == null || it.subjectCode == sub }
            .filter { matchesQuery(q, it.subjectName, it.content, it.teacher) }
        HomeworkUiState(load, refreshing, q, st, sub, subjects, sections(filtered, st, today), pend, dl)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, HomeworkUiState())

    init { loader.load() }

    fun refresh() {
        localDone.value = emptyMap()
        loader.load(force = true)
    }
    fun consumeMessage() { loader.consumeMessage(); _snack.value = null }
    val message = loader.message
    fun setQuery(q: String) { query.value = q }
    fun setStatus(s: HomeworkStatus) { status.value = s }
    fun setSubject(code: String?) { subject.value = code }

    fun toggleDone(h: Homework) {
        if (h.id in pending.value) return
        val target = !h.done
        localDone.update { it + (h.id to target) }
        pending.update { it + h.id }
        viewModelScope.launch {
            try {
                repo.setHomeworkDone(h.id, target)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                localDone.update { it + (h.id to h.done) }
                _snack.value = "Synchronisation impossible : ${e.userMessage()}"
            } finally {
                pending.update { it - h.id }
            }
        }
    }

    fun openAttachment(a: Attachment) {
        if (a.id in downloading.value) return
        downloading.update { it + a.id }
        viewModelScope.launch {
            try {
                _openFile.emit(repo.download(a, appContext.cacheDir))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snack.value = "Téléchargement impossible : ${e.userMessage()}"
            } finally {
                downloading.update { it - a.id }
            }
        }
    }

    private fun sections(items: List<Homework>, status: HomeworkStatus, today: LocalDate): List<HomeworkSection> {
        val late = items.filter { !it.done && it.dueDate.isBefore(today) }.sortedByDescending { it.dueDate }
        val upcomingTodo = items.filter { !it.done && !it.dueDate.isBefore(today) }
        val endWeek = today.endOfWeek()
        fun todoSections(list: List<Homework>) = listOf(
            HomeworkSection("Aujourd'hui", list.filter { it.dueDate == today }),
            HomeworkSection("Cette semaine", list.filter { it.dueDate.isAfter(today) && !it.dueDate.isAfter(endWeek) }),
            HomeworkSection("Plus tard", list.filter { it.dueDate.isAfter(endWeek) }),
        )
        val result = when (status) {
            HomeworkStatus.TODO -> listOf(HomeworkSection("En retard", late)) + todoSections(upcomingTodo)
            HomeworkStatus.LATE -> listOf(HomeworkSection("En retard", late))
            HomeworkStatus.DONE -> listOf(HomeworkSection("Faits", items.filter { it.done }.sortedByDescending { it.dueDate }))
            HomeworkStatus.ALL -> listOf(HomeworkSection("En retard", late)) +
                todoSections(items.filter { !it.dueDate.isBefore(today) }) +
                listOf(HomeworkSection("Faits (passés)", items.filter { it.done && it.dueDate.isBefore(today) }.sortedByDescending { it.dueDate }))
        }
        return result.filter { it.items.isNotEmpty() }
    }
}
