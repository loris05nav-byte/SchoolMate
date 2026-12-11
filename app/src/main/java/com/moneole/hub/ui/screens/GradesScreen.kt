package com.moneole.hub.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneole.hub.domain.Period
import com.moneole.hub.ui.components.AppCard
import com.moneole.hub.ui.components.FilterChipsRow
import com.moneole.hub.ui.components.RefreshableList
import com.moneole.hub.ui.components.SearchField
import com.moneole.hub.ui.components.SubjectBadge
import com.moneole.hub.ui.components.SyncLine
import com.moneole.hub.utils.formatNumber
import com.moneole.hub.viewmodel.GradeSort
import com.moneole.hub.viewmodel.GradesTab
import com.moneole.hub.viewmodel.GradesViewModel
import com.moneole.hub.viewmodel.syncedAt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradesScreen(vm: GradesViewModel, snackbar: SnackbarHostState) {
    val s by vm.state.collectAsStateWithLifecycle()
    val msg by vm.message.collectAsStateWithLifecycle()
    LaunchedEffect(msg) { msg?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    val f = s.filters

    RefreshableList(
        state = s.load,
        refreshing = s.refreshing,
        onRefresh = vm::refresh,
        emptyIcon = Icons.Outlined.Grade,
        noResult = f.tab == GradesTab.GRADES && s.grades.isEmpty(),
        header = {
            item(key = "sync") { SyncLine(s.load.syncedAt, s.refreshing, vm::refresh) }
            item(key = "search") { SearchField(f.query, vm::setQuery, "Rechercher une note, une matière…") }
            if (s.periods.isNotEmpty()) item(key = "periods") {
                FilterChipsRow(s.periods.map { it.code to it.name }, f.periodCode ?: "", vm::setPeriod)
            }
            item(key = "tab") {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    GradesTab.entries.forEachIndexed { i, t ->
                        SegmentedButton(
                            selected = f.tab == t,
                            onClick = { vm.setTab(t) },
                            shape = SegmentedButtonDefaults.itemShape(i, GradesTab.entries.size),
                        ) { Text(t.label) }
                    }
                }
            }
        },
    ) { _ ->
        s.selectedPeriod?.let { p -> item(key = "avg") { GeneralAverageCard(p) } }
        when (f.tab) {
            GradesTab.GRADES -> {
                item(key = "subjects") {
                    FilterChipsRow(
                        listOf<Pair<String?, String>>(null to "Toutes") + s.subjects.map { it.first to it.second },
                        f.subjectCode,
                        vm::setSubject,
                        dotFor = { it },
                    )
                }
                item(key = "sort") {
                    FilterChipsRow(GradeSort.entries.map { it to it.label }, f.sort, vm::setSort)
                }
                items(s.grades, key = { "grade_${it.id}_${it.subjectCode}" }) { g ->
                    GradeRow(
                        g,
                        expanded = expandedId == g.id,
                        onClick = { expandedId = if (expandedId == g.id) null else g.id },
                    )
                }
            }
            GradesTab.AVERAGES -> {
                val subjects = s.selectedPeriod?.subjects.orEmpty()
                if (subjects.isEmpty()) item(key = "noAvg") { InfoText("Aucune moyenne par matière publiée pour cette période.") }
                else item(key = "avgList") {
                    AppCard {
                        Column {
                            subjects.forEachIndexed { i, sa ->
                                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        SubjectBadge(sa.code, sa.name)
                                        if (sa.teachers.isNotBlank()) {
                                            Text(sa.teachers, style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(start = 18.dp))
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(formatNumber(sa.average), style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            buildString {
                                                sa.classAverage?.let { append("classe ${formatNumber(it)}") }
                                                if (sa.computed) { if (isNotEmpty()) append(" · "); append("calculée") }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneralAverageCard(p: Period) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Moyenne générale", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(p.name, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                p.classAverage?.let {
                    Text("Moyenne de la classe : ${formatNumber(it)}", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (p.generalAverageComputed) {
                    Text("Calculée à partir des moyennes par matière", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(
                if (p.generalAverage != null) formatNumber(p.generalAverage) else "–",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}
