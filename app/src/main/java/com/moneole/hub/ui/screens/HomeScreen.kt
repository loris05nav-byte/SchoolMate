package com.moneole.hub.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneole.hub.domain.HomeworkData
import com.moneole.hub.domain.Lesson
import com.moneole.hub.ui.components.AppCard
import com.moneole.hub.ui.components.Avatar
import com.moneole.hub.ui.components.OfflineBanner
import com.moneole.hub.ui.components.SectionHeader
import com.moneole.hub.ui.components.ShimmerBlock
import com.moneole.hub.ui.components.ShimmerCard
import com.moneole.hub.ui.components.SyncLine
import com.moneole.hub.ui.navigation.Routes
import com.moneole.hub.ui.theme.LocalStatusColors
import com.moneole.hub.utils.formatNumber
import com.moneole.hub.utils.hourMinute
import com.moneole.hub.utils.longFr
import com.moneole.hub.viewmodel.HomeViewModel
import com.moneole.hub.viewmodel.LoadState
import java.time.LocalDate
import java.time.LocalDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: HomeViewModel, snackbar: SnackbarHostState, onNavigate: (String) -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val msg by vm.message.collectAsStateWithLifecycle()
    LaunchedEffect(msg) { msg?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }

    val today = LocalDate.now()
    val now = LocalDateTime.now()
    val status = LocalStatusColors.current

    val grades = (s.grades as? LoadState.Success)?.data
    val period = grades?.currentPeriod()
    val homework = (s.homework as? LoadState.Success)?.data?.items.orEmpty()
    val todo = homework.filter { !it.done && !it.dueDate.isBefore(today) }
    val lessons = (s.lessons as? LoadState.Success)?.data.orEmpty()
    val nextLesson = lessons.firstOrNull { !it.isCancelled && it.end.isAfter(now) }
    val unjustified = (s.vieScolaire as? LoadState.Success)?.data?.absences?.count { !it.justified }

    PullToRefreshBox(
        isRefreshing = s.refreshing,
        onRefresh = vm::refresh,
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxHeight().widthIn(max = 720.dp).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(s.profile?.firstName, s.profile?.photoUrl, 52.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Bonjour ${s.profile?.firstName?.ifBlank { null } ?: ""}".trim(),
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                listOfNotNull(
                                    s.profile?.className?.takeIf { it.isNotBlank() },
                                    s.profile?.school?.takeIf { it.isNotBlank() },
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(today.longFr(), style = MaterialTheme.typography.titleSmall)
                    SyncLine(s.lastSync, s.refreshing, vm::refresh)
                }
            }
            if (s.offline) item(key = "offline") { OfflineBanner(s.lastSync) }

            item(key = "stats") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatCard(
                            Modifier.weight(1f), Icons.Outlined.Grade, "Moyenne générale",
                            when {
                                s.grades is LoadState.Loading -> null
                                period?.generalAverage != null -> formatNumber(period.generalAverage) + "/20"
                                else -> "–"
                            },
                            if (period?.generalAverageComputed == true) "calculée" else period?.name,
                            MaterialTheme.colorScheme.secondary,
                        ) { onNavigate(Routes.GRADES) }
                        StatCard(
                            Modifier.weight(1f), Icons.AutoMirrored.Outlined.Assignment, "Devoirs à faire",
                            if (s.homework is LoadState.Loading) null else if (s.homework is LoadState.Error) "–" else todo.size.toString(),
                            todo.count { it.dueDate == today.plusDays(1) }.takeIf { it > 0 }?.let { "$it pour demain" },
                            status.warning,
                        ) { onNavigate(Routes.HOMEWORK) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatCard(
                            Modifier.weight(1f), Icons.Outlined.Schedule, "Prochain cours",
                            when {
                                s.lessons is LoadState.Loading -> null
                                nextLesson != null -> nextLesson.start.hourMinute()
                                else -> "–"
                            },
                            nextLesson?.subjectName,
                            status.success,
                        ) { onNavigate(Routes.TIMETABLE) }
                        StatCard(
                            Modifier.weight(1f), Icons.Outlined.EventBusy, "Absences non justifiées",
                            if (s.vieScolaire is LoadState.Loading) null else unjustified?.toString() ?: "–",
                            null,
                            status.error,
                        ) { onNavigate(Routes.ABSENCES) }
                    }
                }
            }

            // ----- Aujourd'hui -----
            item(key = "todayHeader") { SectionHeader("Aujourd'hui", onSeeAll = { onNavigate(Routes.TIMETABLE) }) }
            section(s.lessons, vm::refresh) { _ ->
                if (nextLesson != null) {
                    item(key = "next") { LessonRow(nextLesson, onClick = { onNavigate(Routes.TIMETABLE) }) }
                } else {
                    item(key = "noNext") { InfoText("Plus de cours prévu aujourd'hui.") }
                }
            }
            section(s.homework, vm::refresh, showLoading = false) { _: HomeworkData ->
                val forToday = homework.filter { it.dueDate == today && !it.done }
                if (forToday.isEmpty()) item(key = "noTodayHw") { InfoText("Aucun devoir pour aujourd'hui.") }
                else items(forToday, key = { "today_${it.id}" }) { h -> HomeworkCompact(h) { onNavigate(Routes.HOMEWORK) } }
            }

            // ----- Prochains devoirs -----
            item(key = "hwHeader") { SectionHeader("Prochains devoirs", onSeeAll = { onNavigate(Routes.HOMEWORK) }) }
            section(s.homework, vm::refresh) { _ ->
                val next = todo.filter { it.dueDate.isAfter(today) }.take(3)
                if (next.isEmpty()) item(key = "noHw") { InfoText("Aucun devoir à venir.") }
                else items(next, key = { "hw_${it.id}" }) { h -> HomeworkCompact(h) { onNavigate(Routes.HOMEWORK) } }
            }

            // ----- Dernières notes -----
            item(key = "gradesHeader") { SectionHeader("Dernières notes", onSeeAll = { onNavigate(Routes.GRADES) }) }
            section(s.grades, vm::refresh) { data ->
                val last = data.grades.sortedWith(compareByDescending<com.moneole.hub.domain.Grade> { it.enteredOn ?: it.date }.thenByDescending { it.date }).take(5)
                if (last.isEmpty()) item(key = "noGrades") { InfoText("Aucune note pour le moment.") }
                else items(last, key = { "g_${it.id}" }) { g -> GradeRow(g, onClick = { onNavigate(Routes.GRADES) }) }
            }

            // ----- Demain -----
            item(key = "tomorrowHeader") { SectionHeader("Emploi du temps de demain", onSeeAll = { onNavigate(Routes.TIMETABLE) }) }
            section(s.lessons, vm::refresh) { all: List<Lesson> ->
                val tomorrow = all.filter { it.date == today.plusDays(1) }
                if (tomorrow.isEmpty()) item(key = "noTomorrow") { InfoText("Pas de cours demain.") }
                else item(key = "tomorrow") { TomorrowSummary(tomorrow) { onNavigate(Routes.TIMETABLE) } }
            }
        }
    }
}

/** Affiche un bloc de l'accueil selon son état (shimmer, erreur, vide, contenu). */
private fun <T> LazyListScope.section(
    state: LoadState<T>,
    onRetry: () -> Unit,
    showLoading: Boolean = true,
    content: LazyListScope.(T) -> Unit,
) {
    when (state) {
        LoadState.Loading -> if (showLoading) item { ShimmerCard() }
        is LoadState.Error -> item {
            AppCard {
                Column {
                    Text(state.message, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = onRetry) { Text("Réessayer") }
                }
            }
        }
        is LoadState.Empty -> if (showLoading) item { InfoText(state.message) }
        is LoadState.Success -> content(state.data)
    }
}

@Composable
private fun StatCard(
    modifier: Modifier,
    icon: ImageVector,
    label: String,
    value: String?,
    caption: String?,
    tint: Color,
    onClick: () -> Unit,
) {
    AppCard(modifier, onClick = onClick, contentPadding = PaddingValues(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
            if (value == null) ShimmerBlock(Modifier.fillMaxWidth(0.5f), 22.dp)
            else Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(caption ?: " ", style = MaterialTheme.typography.labelSmall, color = tint,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun TomorrowSummary(lessons: List<Lesson>, onClick: () -> Unit) {
    val status = LocalStatusColors.current
    AppCard(onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "${lessons.first().start.hourMinute()} – ${lessons.last().end.hourMinute()} · ${lessons.size} cours",
                style = MaterialTheme.typography.labelLarge,
            )
            lessons.forEach { l ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(l.start.hourMinute(), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(48.dp))
                    com.moneole.hub.ui.components.SubjectDot(l.subjectCode.ifBlank { l.subjectName })
                    Spacer(Modifier.width(8.dp))
                    Text(
                        l.subjectName.ifBlank { "Cours" },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (l.isCancelled) status.error else MaterialTheme.colorScheme.onSurface,
                    )
                    if (l.isCancelled) Text("Annulé", style = MaterialTheme.typography.labelSmall, color = status.error)
                    else if (l.isModified) Text("Modifié", style = MaterialTheme.typography.labelSmall, color = status.warning)
                    else if (l.room.isNotBlank()) Text(l.room, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
