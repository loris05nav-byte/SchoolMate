package com.moneole.hub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneole.hub.domain.MessageSummary
import com.moneole.hub.domain.TimelineItem
import com.moneole.hub.ui.components.AppCard
import com.moneole.hub.ui.components.FilterChipsRow
import com.moneole.hub.ui.components.RefreshableList
import com.moneole.hub.ui.components.fullItem
import com.moneole.hub.ui.components.SearchField
import com.moneole.hub.ui.components.StatusBadge
import com.moneole.hub.ui.components.SyncLine
import com.moneole.hub.ui.theme.LocalStatusColors
import com.moneole.hub.ui.theme.subjectColor
import com.moneole.hub.utils.initialOf
import com.moneole.hub.utils.dayMonth
import com.moneole.hub.utils.hourMinute
import com.moneole.hub.utils.shortFr
import com.moneole.hub.viewmodel.MessageDetailViewModel
import com.moneole.hub.viewmodel.MessageFilter
import com.moneole.hub.viewmodel.MessagesViewModel
import com.moneole.hub.viewmodel.TimelineViewModel
import com.moneole.hub.viewmodel.syncedAt
import java.time.LocalDate

@Composable
fun MessagesScreen(vm: MessagesViewModel, snackbar: SnackbarHostState, onOpen: (Long) -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val msg by vm.message.collectAsStateWithLifecycle()
    LaunchedEffect(msg) { msg?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }

    RefreshableList(
        state = s.load,
        refreshing = s.refreshing,
        onRefresh = vm::refresh,
        emptyIcon = Icons.Outlined.Mail,
        noResult = s.items.isEmpty(),
        header = {
            fullItem(key = "sync") { SyncLine(s.load.syncedAt, s.refreshing, vm::refresh) }
            fullItem(key = "search") { SearchField(s.query, vm::setQuery, "Rechercher un expéditeur, un objet…") }
            fullItem(key = "filters") {
                FilterChipsRow(
                    MessageFilter.entries.map { it to if (it == MessageFilter.UNREAD) "${it.label} (${s.unread})" else it.label },
                    s.filter,
                    vm::setFilter,
                )
            }
        },
    ) { _ ->
        items(s.items, key = { "m_${it.id}" }, contentType = { "MessagesScreens_items" }) { m -> MessageRow(m) { onOpen(m.id) } }
    }
}

@Composable
private fun MessageRow(m: MessageSummary, onClick: () -> Unit) {
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.Top) {
            Box {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(subjectColor(m.from).copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(initialOf(m.from.split(' ').lastOrNull { it.length > 1 } ?: m.from),
                        style = MaterialTheme.typography.titleSmall, color = subjectColor(m.from))
                }
                if (!m.read) Box(
                    Modifier.align(Alignment.TopEnd).size(12.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface).padding(2.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        m.from,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (m.read) FontWeight.Medium else FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        m.date?.let { if (it.toLocalDate() == LocalDate.now()) it.hourMinute() else it.toLocalDate().dayMonth() } ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        m.subject,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (m.read) FontWeight.Normal else FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (m.hasAttachments) Icon(Icons.Outlined.AttachFile, "Pièce jointe", Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun MessageDetailScreen(vm: MessageDetailViewModel, snackbar: SnackbarHostState) {
    val state by vm.state.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val msg by vm.message.collectAsStateWithLifecycle()
    val snack by vm.snack.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(msg, snack) { (snack ?: msg)?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }
    LaunchedEffect(Unit) { vm.openFile.collect { openDownloadedFile(context, it) } }

    RefreshableList(state = state, refreshing = refreshing, onRefresh = vm::refresh, emptyIcon = Icons.Outlined.Mail, singleColumn = true) { m ->
        fullItem(key = "head") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(m.subject, style = MaterialTheme.typography.titleLarge)
                Text(m.from, style = MaterialTheme.typography.labelLarge)
                m.date?.let {
                    Text("${it.toLocalDate().shortFr()} à ${it.hourMinute()}", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        fullItem(key = "body") {
            AppCard {
                SelectionContainer {
                    Text(m.content.ifBlank { "(Message vide)" }, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (m.attachments.isNotEmpty()) fullItem(key = "files") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                m.attachments.forEach { a ->
                    AssistChip(
                        onClick = { vm.openAttachment(a) },
                        label = { Text(a.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Outlined.AttachFile, null, Modifier.size(18.dp)) },
                        shape = RoundedCornerShape(12.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun TimelineScreen(vm: TimelineViewModel, snackbar: SnackbarHostState) {
    val s by vm.state.collectAsStateWithLifecycle()
    val msg by vm.message.collectAsStateWithLifecycle()
    LaunchedEffect(msg) { msg?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }

    RefreshableList(
        state = s.load,
        refreshing = s.refreshing,
        onRefresh = vm::refresh,
        emptyIcon = Icons.Outlined.Timeline,
        noResult = s.items.isEmpty(),
        header = {
            fullItem(key = "sync") { SyncLine(s.load.syncedAt, s.refreshing, vm::refresh) }
            fullItem(key = "search") { SearchField(s.query, vm::setQuery, "Rechercher dans l'activité…") }
            if (s.types.size > 1) fullItem(key = "types") {
                FilterChipsRow(listOf<Pair<String?, String>>(null to "Tout") + s.types.map { it to it }, s.type, vm::setType)
            }
        },
    ) { _ ->
        items(s.items.size, key = { "t_$it" }, contentType = { "MessagesScreens_size" }) { i -> TimelineRow(s.items[i]) }
    }
}

@Composable
private fun TimelineRow(t: TimelineItem) {
    val accent = LocalStatusColors.current.accent
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (t.type.isNotBlank()) StatusBadge(t.type, accent)
                Spacer(Modifier.weight(1f))
                Text(t.date?.shortFr() ?: "", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (t.title.isNotBlank()) Text(t.title, style = MaterialTheme.typography.titleSmall)
            if (t.subtitle.isNotBlank()) Text(t.subtitle, style = MaterialTheme.typography.bodyMedium)
            if (t.content.isNotBlank()) Text(t.content, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
    }
}
