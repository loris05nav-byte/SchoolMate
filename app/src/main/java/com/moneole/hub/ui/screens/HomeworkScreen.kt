package com.moneole.hub.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.Check
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import com.moneole.hub.ui.components.SubjectIcon
import com.moneole.hub.ui.theme.subjectColor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneole.hub.domain.Homework
import com.moneole.hub.ui.components.AppCard
import com.moneole.hub.ui.components.FilterChipsRow
import com.moneole.hub.ui.components.RefreshableList
import com.moneole.hub.ui.components.fullItem
import com.moneole.hub.ui.components.SearchField
import com.moneole.hub.ui.components.SectionHeader
import com.moneole.hub.ui.components.StatusBadge
import com.moneole.hub.ui.components.SyncLine
import com.moneole.hub.ui.theme.LocalStatusColors
import com.moneole.hub.utils.dayMonth
import com.moneole.hub.utils.relativeDayLabel
import com.moneole.hub.viewmodel.HomeworkStatus
import com.moneole.hub.viewmodel.HomeworkViewModel
import com.moneole.hub.viewmodel.syncedAt
import java.time.LocalDate

@Composable
fun HomeworkScreen(vm: HomeworkViewModel, snackbar: SnackbarHostState) {
    val s by vm.state.collectAsStateWithLifecycle()
    val msg by vm.message.collectAsStateWithLifecycle()
    val snack by vm.snack.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(msg, snack) {
        (snack ?: msg)?.let { snackbar.showSnackbar(it); vm.consumeMessage() }
    }
    LaunchedEffect(Unit) { vm.openFile.collect { openDownloadedFile(context, it) } }
    var expanded by rememberSaveable { mutableStateOf<Long?>(null) }

    RefreshableList(
        state = s.load,
        refreshing = s.refreshing,
        onRefresh = vm::refresh,
        emptyIcon = Icons.AutoMirrored.Outlined.Assignment,
        noResult = s.sections.isEmpty(),
        noResultText = when (s.status) {
            HomeworkStatus.TODO -> "Rien à faire pour le moment."
            HomeworkStatus.LATE -> "Aucun devoir en retard."
            HomeworkStatus.DONE -> "Aucun devoir marqué comme fait."
            HomeworkStatus.ALL -> "Aucun devoir pour ces filtres."
        },
        header = {
            fullItem(key = "sync") { SyncLine(s.load.syncedAt, s.refreshing, vm::refresh) }
            fullItem(key = "search") { SearchField(s.query, vm::setQuery, "Rechercher un devoir…") }
            fullItem(key = "status") { FilterChipsRow(HomeworkStatus.entries.map { it to it.label }, s.status, vm::setStatus) }
            if (s.subjects.size > 1) fullItem(key = "subjects") {
                FilterChipsRow(
                    listOf<Pair<String?, String>>(null to "Toutes") + s.subjects,
                    s.subjectCode,
                    vm::setSubject,
                    dotFor = { it },
                )
            }
        },
    ) { _ ->
        s.sections.forEach { section ->
            fullItem(key = "h_${section.title}") { SectionHeader("${section.title} (${section.items.size})") }
            items(section.items, key = { "${section.title}_${it.id}" }, contentType = { "HomeworkScreen_items" }) { h ->
                HomeworkCard(
                    h = h,
                    expanded = expanded == h.id,
                    syncing = h.id in s.pending,
                    downloading = s.downloading,
                    onClick = { expanded = if (expanded == h.id) null else h.id },
                    onToggle = { vm.toggleDone(h) },
                    onAttachment = vm::openAttachment,
                )
            }
        }
    }
}

@Composable
private fun HomeworkCard(
    h: Homework,
    expanded: Boolean,
    syncing: Boolean,
    downloading: Set<Long>,
    onClick: () -> Unit,
    onToggle: () -> Unit,
    onAttachment: (com.moneole.hub.domain.Attachment) -> Unit,
) {
    val status = LocalStatusColors.current
    val today = LocalDate.now()
    val color = subjectColor(h.subjectCode.ifBlank { h.subjectName })
    AppCard(Modifier.animateContentSize(), onClick = onClick, accent = color) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SubjectIcon(h.subjectCode, h.subjectName)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(h.subjectName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "Pour ${relativeDayLabel(h.dueDate).replaceFirstChar { it.lowercase() }}" +
                            (h.givenOn?.let { " · donné le ${it.dayMonth()}" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DoneCheck(h.done, syncing, onToggle)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                when {
                    h.done -> StatusBadge("Fait", status.success)
                    h.dueDate.isBefore(today) -> StatusBadge("En retard", status.error)
                    else -> StatusBadge("À faire", status.accent)
                }
                if (h.isTest) StatusBadge("Contrôle", status.warning)
                if (h.onlineSubmission) StatusBadge("À rendre en ligne", status.accent)
            }
            Text(
                h.content.ifBlank { "Contenu non disponible (actualise pour le charger)." },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = if (expanded) Int.MAX_VALUE else 4,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (h.done) TextDecoration.LineThrough else null,
                color = if (h.content.isBlank() || h.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            if (h.teacher.isNotBlank() && expanded) {
                Text(h.teacher, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            h.attachments.forEach { a ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.08f))
                        .clickable { onAttachment(a) }.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (a.id in downloading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = color)
                    else Icon(Icons.Outlined.AttachFile, null, Modifier.size(18.dp), tint = color)
                    Spacer(Modifier.width(8.dp))
                    Text(a.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Coche ronde animée : vide, puis remplie en vert avec un check. */
@Composable
private fun DoneCheck(done: Boolean, syncing: Boolean, onToggle: () -> Unit) {
    val success = LocalStatusColors.current.success
    val scale = animateFloatAsState(if (done) 1f else 0f, spring(dampingRatio = 0.5f), label = "check")
    Box(
        Modifier.size(34.dp).clip(CircleShape)
            .border(2.dp, if (done) success else MaterialTheme.colorScheme.outline, CircleShape)
            .clickable(enabled = !syncing, onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        if (syncing) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = success)
        } else {
            Box(Modifier.size(34.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value }.clip(CircleShape).background(success), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Check, "Fait", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
}
