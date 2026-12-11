package com.moneole.hub.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneole.hub.domain.AbsenceItem
import com.moneole.hub.domain.SanctionItem
import com.moneole.hub.ui.components.AppCard
import com.moneole.hub.ui.components.FilterChipsRow
import com.moneole.hub.ui.components.RefreshableList
import com.moneole.hub.ui.components.SearchField
import com.moneole.hub.ui.components.StatusBadge
import com.moneole.hub.ui.components.SyncLine
import com.moneole.hub.ui.theme.LocalStatusColors
import com.moneole.hub.utils.shortFr
import com.moneole.hub.viewmodel.AbsenceFilter
import com.moneole.hub.viewmodel.AbsencesViewModel
import com.moneole.hub.viewmodel.SanctionFilter
import com.moneole.hub.viewmodel.VieScolaireViewModel
import com.moneole.hub.viewmodel.syncedAt

@Composable
fun AbsencesScreen(vm: AbsencesViewModel, snackbar: SnackbarHostState) {
    val s by vm.state.collectAsStateWithLifecycle()
    val msg by vm.message.collectAsStateWithLifecycle()
    LaunchedEffect(msg) { msg?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }
    val status = LocalStatusColors.current

    RefreshableList(
        state = s.load,
        refreshing = s.refreshing,
        onRefresh = vm::refresh,
        emptyIcon = Icons.Outlined.EventBusy,
        noResult = s.items.isEmpty(),
        header = {
            item(key = "sync") { SyncLine(s.load.syncedAt, s.refreshing, vm::refresh) }
            item(key = "counters") {
                AppCard {
                    Row {
                        Counter("Absences", s.totalAbsences, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        Counter("Retards", s.totalDelays, status.warning, Modifier.weight(1f))
                        Counter("Non justifiées", s.unjustified, status.error, Modifier.weight(1f))
                    }
                }
            }
            item(key = "search") { SearchField(s.query, vm::setQuery, "Rechercher un motif, une date…") }
            item(key = "filters") { FilterChipsRow(AbsenceFilter.entries.map { it to it.label }, s.filter, vm::setFilter) }
        },
    ) { _ ->
        items(s.items, key = { "a_${it.id}_${it.displayDate}" }) { a -> AbsenceCard(a) }
    }
}

@Composable
private fun Counter(label: String, value: Int, color: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), style = MaterialTheme.typography.headlineSmall, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AbsenceCard(a: AbsenceItem) {
    val status = LocalStatusColors.current
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusBadge(if (a.isDelay) "Retard" else "Absence", if (a.isDelay) status.warning else MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    a.date?.shortFr() ?: a.displayDate,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f),
                )
                StatusBadge(if (a.justified) "Justifiée" else "Non justifiée", if (a.justified) status.success else status.error)
            }
            if (a.displayDate.isNotBlank()) {
                Text(a.displayDate, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (a.label.isNotBlank()) Text("Durée : ${a.label}", style = MaterialTheme.typography.bodyMedium)
            Text(
                "Motif : ${a.reason.ifBlank { "non renseigné" }}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (a.comment.isNotBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(a.comment, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun VieScolaireScreen(vm: VieScolaireViewModel, snackbar: SnackbarHostState) {
    val s by vm.state.collectAsStateWithLifecycle()
    val msg by vm.message.collectAsStateWithLifecycle()
    LaunchedEffect(msg) { msg?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }

    RefreshableList(
        state = s.load,
        refreshing = s.refreshing,
        onRefresh = vm::refresh,
        emptyIcon = Icons.Outlined.Gavel,
        noResult = s.items.isEmpty(),
        header = {
            item(key = "sync") { SyncLine(s.load.syncedAt, s.refreshing, vm::refresh) }
            item(key = "search") { SearchField(s.query, vm::setQuery, "Rechercher un motif…") }
            item(key = "filters") { FilterChipsRow(SanctionFilter.entries.map { it to it.label }, s.filter, vm::setFilter) }
        },
    ) { _ ->
        items(s.items, key = { "s_${it.id}_${it.displayDate}_${it.type}" }) { item -> SanctionCard(item) }
    }
}

@Composable
private fun SanctionCard(s: SanctionItem) {
    val status = LocalStatusColors.current
    val color = when {
        s.isEncouragement -> status.success
        s.isPunishment -> status.warning
        else -> status.error
    }
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (s.isEncouragement) {
                    androidx.compose.material3.Icon(Icons.Outlined.EmojiEvents, null, tint = color)
                    Spacer(Modifier.width(8.dp))
                }
                StatusBadge(s.type, color)
                Spacer(Modifier.width(8.dp))
                Text(s.date?.shortFr() ?: s.displayDate, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            }
            if (s.label.isNotBlank()) Text(s.label, style = MaterialTheme.typography.titleSmall)
            if (s.reason.isNotBlank()) Text("Motif : ${s.reason}", style = MaterialTheme.typography.bodyMedium)
            if (s.todo.isNotBlank()) Text("À faire : ${s.todo}", style = MaterialTheme.typography.bodyMedium)
            if (s.by.isNotBlank()) {
                Text("Par ${s.by}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (s.comment.isNotBlank()) {
                Text(s.comment, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
