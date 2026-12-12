package com.moneole.hub.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.moneole.hub.ui.components.GradientSurface
import com.moneole.hub.ui.components.SegmentedPill
import com.moneole.hub.utils.FR
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.moneole.hub.ui.components.fullItem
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
        singleColumn = true,
        noResult = s.days.all { it.second.isEmpty() },
        noResultText = if (s.mode == TimetableMode.DAY) "Pas de cours ce jour-là." else "Aucun cours pour ces filtres.",
        header = {
            fullItem(key = "sync") { SyncLine(s.load.syncedAt, s.refreshing, vm::refresh) }
            fullItem(key = "mode") { SegmentedPill(TimetableMode.entries.map { it to it.label }, s.mode, vm::setMode) }
            fullItem(key = "nav") {
                GradientSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            NavCircle(Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                                if (s.mode == TimetableMode.DAY) "Jour précédent" else "Semaine précédente", vm::previous)
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    if (s.mode == TimetableMode.DAY) relativeOrLong(s.date, today)
                                    else "Du ${s.date.startOfWeek().dayMonth()} au ${s.date.endOfWeek().dayMonth()}",
                                    style = MaterialTheme.typography.titleSmall, color = Color.White, textAlign = TextAlign.Center,
                                )
                                if (s.date != today) {
                                    Text(
                                        "Revenir à aujourd'hui",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.85f),
                                        modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = vm::today)
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            NavCircle(Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                if (s.mode == TimetableMode.DAY) "Jour suivant" else "Semaine suivante", vm::next)
                        }
                        WeekStrip(s.date, today) { d -> vm.goToDate(d) }
                    }
                }
            }
            fullItem(key = "search") { SearchField(s.query, vm::setQuery, "Matière, professeur, salle…") }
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
        s.days.forEach { (day, lessons) ->
            if (s.mode == TimetableMode.WEEK) fullItem(key = "d_$day") {
                SectionHeader(if (day == today) "Aujourd'hui · ${day.longFr()}" else day.longFr())
            }
            items(lessons, key = { "l_${day}_${it.id}_${it.start}" }, contentType = { "TimetableScreen_lessons" }) { l -> LessonRow(l) }
        }
    }
}

private fun relativeOrLong(d: LocalDate, today: LocalDate) = when (d) {
    today -> "Aujourd'hui · " + d.longFr()
    today.plusDays(1) -> "Demain · " + d.longFr()
    else -> d.longFr()
}

@Composable
private fun NavCircle(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = Color.White) }
}

/** Bandeau des 7 jours de la semaine : le jour choisi est en blanc plein. */
@Composable
private fun WeekStrip(selected: LocalDate, today: LocalDate, onSelect: (LocalDate) -> Unit) {
    val start = selected.startOfWeek()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        (0..6).forEach { i ->
            val d = start.plusDays(i.toLong())
            val isSel = d == selected
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                    .background(if (isSel) Color.White else Color.White.copy(alpha = 0.10f))
                    .clickable { onSelect(d) }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    d.format(DateTimeFormatter.ofPattern("EEE", FR)).take(3).replaceFirstChar { it.titlecase(FR) },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSel) MaterialTheme.colorScheme.secondary else Color.White.copy(alpha = 0.8f),
                )
                Text(
                    d.dayOfMonth.toString(),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isSel) MaterialTheme.colorScheme.secondary else Color.White,
                )
                Box(
                    Modifier.padding(top = 2.dp).size(4.dp).clip(CircleShape)
                        .background(if (d == today) (if (isSel) MaterialTheme.colorScheme.secondary else Color.White) else Color.Transparent),
                )
            }
        }
    }
}
