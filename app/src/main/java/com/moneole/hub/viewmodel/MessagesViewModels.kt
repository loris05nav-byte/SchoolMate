package com.moneole.hub.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneole.hub.data.EdRepository
import com.moneole.hub.domain.Attachment
import com.moneole.hub.domain.MessageDetail
import com.moneole.hub.domain.MessageSummary
import com.moneole.hub.domain.TimelineItem
import com.moneole.hub.domain.userMessage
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
import kotlinx.coroutines.launch
import java.io.File

enum class MessageFilter(val label: String) { ALL("Tous"), UNREAD("Non lus"), FILES("Avec pièce jointe") }

data class MessagesUiState(
    val load: LoadState<List<MessageSummary>> = LoadState.Loading,
    val refreshing: Boolean = false,
    val query: String = "",
    val filter: MessageFilter = MessageFilter.ALL,
    val items: List<MessageSummary> = emptyList(),
    val unread: Int = 0,
)

class MessagesViewModel(repo: EdRepository) : ViewModel() {
    private val loader = Loader(this, "Aucun message reçu.", { l: List<MessageSummary> -> l.isEmpty() },
        repo::cachedMessages, repo::messages)
    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(MessageFilter.ALL)
    val message = loader.message

    val state: StateFlow<MessagesUiState> = combine(loader.state, loader.refreshing, query, filter) { load, r, q, f ->
        val all = (load as? LoadState.Success)?.data.orEmpty()
        val items = all.filter {
            when (f) {
                MessageFilter.ALL -> true
                MessageFilter.UNREAD -> !it.read
                MessageFilter.FILES -> it.hasAttachments
            }
        }.filter { matchesQuery(q, it.subject, it.from) }
        MessagesUiState(load, r, q, f, items, all.count { !it.read })
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, MessagesUiState())

    init { loader.load() }
    fun refresh() = loader.load(force = true)
    fun consumeMessage() = loader.consumeMessage()
    fun setQuery(q: String) { query.value = q }
    fun setFilter(f: MessageFilter) { filter.value = f }
}

class MessageDetailViewModel(
    private val repo: EdRepository,
    private val appContext: Context,
    messageId: Long,
) : ViewModel() {
    private val loader = Loader(this, "Message vide.", { _: MessageDetail -> false },
        { repo.cachedMessage(messageId) }, { f -> repo.message(messageId, f) })
    val state = loader.state
    val refreshing = loader.refreshing
    val message = loader.message

    private val _openFile = MutableSharedFlow<File>(extraBufferCapacity = 1)
    val openFile: SharedFlow<File> = _openFile
    private val _snack = MutableStateFlow<String?>(null)
    val snack: StateFlow<String?> = _snack

    init { loader.load() }
    fun refresh() = loader.load(force = true)
    fun consumeMessage() { loader.consumeMessage(); _snack.value = null }

    fun openAttachment(a: Attachment) {
        viewModelScope.launch {
            try {
                _openFile.emit(repo.download(a, appContext.cacheDir))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snack.value = "Téléchargement impossible : ${e.userMessage()}"
            }
        }
    }
}

data class TimelineUiState(
    val load: LoadState<List<TimelineItem>> = LoadState.Loading,
    val refreshing: Boolean = false,
    val query: String = "",
    val type: String? = null,
    val types: List<String> = emptyList(),
    val items: List<TimelineItem> = emptyList(),
)

class TimelineViewModel(repo: EdRepository) : ViewModel() {
    private val loader = Loader(this, "Aucune activité récente.", { l: List<TimelineItem> -> l.isEmpty() },
        repo::cachedTimeline, repo::timeline)
    private val query = MutableStateFlow("")
    private val type = MutableStateFlow<String?>(null)
    val message = loader.message

    val state: StateFlow<TimelineUiState> = combine(loader.state, loader.refreshing, query, type) { load, r, q, t ->
        val all = (load as? LoadState.Success)?.data.orEmpty()
        val items = all.filter { t == null || it.type == t }.filter { matchesQuery(q, it.title, it.subtitle, it.content, it.type) }
        TimelineUiState(load, r, q, t, all.map { it.type }.filter { it.isNotBlank() }.distinct().sorted(), items)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, TimelineUiState())

    init { loader.load() }
    fun refresh() = loader.load(force = true)
    fun consumeMessage() = loader.consumeMessage()
    fun setQuery(q: String) { query.value = q }
    fun setType(t: String?) { type.value = t }
}
