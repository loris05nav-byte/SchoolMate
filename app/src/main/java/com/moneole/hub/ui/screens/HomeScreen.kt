package com.moneole.hub.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Brush
import com.moneole.hub.ui.components.GlassTile
import com.moneole.hub.ui.components.GradientSurface
import com.moneole.hub.ui.components.RefreshIcon
import com.moneole.hub.ui.components.syncText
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
    val grades = (s.grades as? LoadState.Success)?.data
    val period = grades?.currentPeriod()
    val homework = (s.homework as? LoadState.Success)?.data?.items.orEmpty()
    val todo = homework.filter { !it.done && !it.dueDate.isBefore(today) }
    val lessons = (s.lessons as? LoadState.Success)?.data.orEmpty()
    val nextLesson = lessons.firstOrNull { !it.isCancelled && it.end.isAfter(now) }
    val unjustified = (s.vieScolaire as? LoadState.Success)?.data?.absences?.count { !it.justified }

    LightStatusBarIcons()
    PullToRefreshBox(
        isRefreshing = s.refreshing,
        onRefresh = vm::refresh,
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxHeight().widthIn(max = 720.dp).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "hero") {
                GradientSurface(
                    Modifier.bleed(16.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp, topStart = 0.dp, topEnd = 0.dp),
                ) {
                    Column(
                        Modifier.statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(
                                s.profile?.firstName, s.profile?.photoUrl, 56.dp,
                                ring = Brush.linearGradient(listOf(Color.White, Color.White.copy(alpha = 0.4f))),
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Bonjour 👋", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.8f))
                                Text(
                                    s.profile?.firstName?.ifBlank { null } ?: "",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Box(
                                Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f))
                                    .clickable(enabled = !s.refreshing, onClick = vm::refresh),
                                contentAlignment = Alignment.Center,
                            ) { RefreshIcon(s.refreshing, Color.White, Modifier.size(22.dp)) }
                        }
                        val info = listOfNotNull(
                            s.profile?.className?.takeIf { it.isNotBlank() },
                            s.profile?.school?.takeIf { it.isNotBlank() },
                        )
                        if (info.isNotEmpty()) {
                            Text(
                                info.joinToString("  ·  "),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(today.longFr(), style = MaterialTheme.typography.titleSmall, color = Color.White, modifier = Modifier.weight(1f))
                            Text(
                                syncText(s.lastSync, s.refreshing),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.75f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile(
                                Modifier.weight(1f), Icons.Outlined.Grade, "Moyenne",
                                when {
                                    s.grades is LoadState.Loading -> null
                                    period?.generalAverage != null -> formatNumber(period.generalAverage)
                                    else -> "–"
                                },
                                if (period?.generalAverageComputed == true) "calculée" else period?.name,
                            ) { onNavigate(Routes.GRADES) }
                            StatTile(
                                Modifier.weight(1f), Icons.AutoMirrored.Outlined.Assignment, "Devoirs à faire",
                                if (s.homework is LoadState.Loading) null else if (s.homework is LoadState.Error) "–" else todo.size.toString(),
                                todo.count { it.dueDate == today.plusDays(1) }.takeIf { it > 0 }?.let { "$it pour demain" },
                            ) { onNavigate(Routes.HOMEWORK) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile(
                                Modifier.weight(1f), Icons.Outlined.Schedule, "Prochain cours",
                                when {
                                    s.lessons is LoadState.Loading -> null
                                    nextLesson != null -> nextLesson.start.hourMinute()
                                    else -> "–"
                                },
                                nextLesson?.subjectName,
                            ) { onNavigate(Routes.TIMETABLE) }
                            StatTile(
                                Modifier.weight(1f), Icons.Outlined.EventBusy, "Abs. non justifiées",
                                if (s.vieScolaire is LoadState.Loading) null else unjustified?.toString() ?: "–",
                                null,
                            ) { onNavigate(Routes.ABSENCES) }
                        }
                    }
                }
            }
            if (s.offline) item(key = "offline") { OfflineBanner(s.lastSync) }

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
private fun StatTile(
    modifier: Modifier,
    icon: ImageVector,
    label: String,
    value: String?,
    caption: String?,
    onClick: () -> Unit,
) {
    GlassTile(modifier, onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (value == null) {
                Box(Modifier.padding(vertical = 4.dp).fillMaxWidth(0.5f).height(24.dp).clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.2f)))
            } else {
                Text(value, style = MaterialTheme.typography.headlineSmall, color = Color.White, maxLines = 1)
            }
            Text(caption ?: " ", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f),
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

/** Fait déborder un élément de [h] de chaque côté (hero pleine largeur dans une liste avec marges). */
private fun Modifier.bleed(h: androidx.compose.ui.unit.Dp) = this.layout { measurable, constraints ->
    val extra = h.roundToPx() * 2
    val placeable = measurable.measure(
        constraints.copy(minWidth = constraints.minWidth + extra, maxWidth = constraints.maxWidth + extra),
    )
    layout(constraints.maxWidth, placeable.height) { placeable.place(-h.roundToPx(), 0) }
}

/** Icônes de barre d'état claires tant que l'accueil (fond en dégradé) est affiché. */
@Composable
fun LightStatusBarIcons() {
    val view = androidx.compose.ui.platform.LocalView.current
    val dark = com.moneole.hub.ui.theme.LocalBrand.current.isDark
    androidx.compose.runtime.DisposableEffect(view, dark) {
        val window = (view.context as? android.app.Activity)?.window
        val controller = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = false
        onDispose { controller?.isAppearanceLightStatusBars = !dark }
    }
}
