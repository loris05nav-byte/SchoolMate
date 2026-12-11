package com.moneole.hub.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneole.hub.ui.components.FilterChipsRow
import com.moneole.hub.ui.components.RefreshableList
import com.moneole.hub.ui.components.SearchField
import com.moneole.hub.ui.components.SectionHeader
import com.moneole.hub.ui.components.SyncLine
import com.moneole.hub.utils.dayMonth
import com.moneole.hub.utils.endOfWeek
import com.moneole.hub.utils.longFr
import com.moneole.hub.utils.startOfWeek
import com.moneole.hub.viewmodel.TimetableMode
import com.moneole.hub.viewmodel.TimetableViewModel
import com.moneole.hub.viewmodel.syncedAt
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableScreen(vm: TimetableViewModel, snackbar: SnackbarHostState) {
    val s by vm.state.collectAsStateWithLifecycle()
    val msg by vm.message.collectAsStateWithLifecycle(initialValue = null)
    LaunchedEffect(msg) { msg?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }
    val today = LocalDate.now()

    RefreshableList(
        state = s.load,
        refreshing = s.refreshing,
        onRefresh = vm::refresh,
        emptyIcon = Icons.Outlined.CalendarMonth,
        noResult = s.days.all { it.second.isEmpty() },
        noResultText = if (s.mode == TimetableMode.DAY) "Pas de cours ce jour-là." else "Aucun cours pour ces filtres.",
        header = {
            item(key = "sync") { SyncLine(s.load.syncedAt, s.refreshing, vm::refresh) }
            item(key = "mode") {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    TimetableMode.entries.forEachIndexed { i, m ->
                        SegmentedButton(
                            selected = s.mode == m,
                            onClick = { vm.setMode(m) },
                            shape = SegmentedButtonDefaults.itemShape(i, TimetableMode.entries.size),
                        ) { Text(m.label) }
                    }
                }
            }
            item(key = "nav") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    IconButton(onClick = vm::previous) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                            if (s.mode == TimetableMode.DAY) "Jour précédent" else "Semaine précédente")
                    }
                    Text(
                        if (s.mode == TimetableMode.DAY) s.date.longFr()
                        else "Du ${s.date.startOfWeek().dayMonth()} au ${s.date.endOfWeek().dayMonth()}",
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = vm::next) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            if (s.mode == TimetableMode.DAY) "Jour suivant" else "Semaine suivante")
                    }
                }
            }
            if (s.date != today) item(key = "today") {
                OutlinedButton(onClick = vm::today, modifier = Modifier.fillMaxWidth()) { Text("Aujourd'hui") }
            }
            item(key = "search") { SearchField(s.query, vm::setQuery, "Matière, professeur, salle…") }
            if (s.subjects.size > 1) item(key = "subjects") {
                FilterChipsRow(
                    listOf<Pair<String?, String>>(null to "Toutes") + s.subjects,
                    s.subjectCode,
                    vm::setSubject,
                    dotFor = { it },
                )
            }
        },
    ) { _ ->
        s.days.forEach { (day, lessons) ->
            if (s.mode == TimetableMode.WEEK) item(key = "d_$day") {
                SectionHeader(if (day == today) "Aujourd'hui · ${day.longFr()}" else day.longFr())
            }
            items(lessons, key = { "l_${day}_${it.id}_${it.start}" }) { l -> LessonRow(l) }
        }
    }
}
