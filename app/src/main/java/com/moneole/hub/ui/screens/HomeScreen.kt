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
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import com.moneole.hub.ui.adaptive.LocalWindowInfo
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

    val today = remember { LocalDate.now() }
    // Calculs dérivés mémorisés : refaits seulement quand la donnée correspondante change.
    val period = remember(s.grades) { (s.grades as? LoadState.Success)?.data?.currentPeriod() }
    val homework = remember(s.homework) { (s.homework as? LoadState.Success)?.data?.items.orEmpty() }
    val todo = remember(homework) { homework.filter { !it.done && !it.dueDate.isBefore(today) } }
    val forToday = remember(homework) { homework.filter { it.dueDate == today && !it.done } }
    val nextHomework = remember(todo) { todo.filter { it.dueDate.isAfter(today) }.take(3) }
    val lessons = remember(s.lessons) { (s.lessons as? LoadState.Success)?.data.orEmpty() }
    val nextLesson = remember(lessons) { val now = LocalDateTime.now(); lessons.firstOrNull { !it.isCancelled && it.end.isAfter(now) } }
    val tomorrow = remember(lessons) { lessons.filter { it.date == today.plusDays(1) } }
    val lastGrades = remember(s.grades) {
        (s.grades as? LoadState.Success)?.data?.grades.orEmpty()
            .sortedWith(compareByDescending<com.moneole.hub.domain.Grade> { it.enteredOn ?: it.date }.thenByDescending { it.date })
            .take(5)
    }
    val unjustified = remember(s.vieScolaire) { (s.vieScolaire as? LoadState.Success)?.data?.absences?.count { !it.justified } }

    val window = LocalWindowInfo.current
    val wide = window.listColumns >= 2
    val hPad = window.horizontalPadding

    val todayBlock: @Composable () -> Unit = {
        Block {
            SectionHeader("Aujourd'hui", onSeeAll = { onNavigate(Routes.TIMETABLE) })
            SectionBody(s.lessons, vm::refresh) { _ ->
                if (nextLesson != null) LessonRow(nextLesson, onClick = { onNavigate(Routes.TIMETABLE) })
                else InfoText("Plus de cours prévu aujourd'hui.")
            }
            SectionBody(s.homework, vm::refresh, showLoading = false) { _: HomeworkData ->
                if (forToday.isEmpty()) InfoText("Aucun devoir pour aujourd'hui.")
                else forToday.forEach { h -> key(h.id) { HomeworkCompact(h) { onNavigate(Routes.HOMEWORK) } } }
            }
        }
    }
    val homeworkBlock: @Composable () -> Unit = {
        Block {
            SectionHeader("Prochains devoirs", onSeeAll = { onNavigate(Routes.HOMEWORK) })
            SectionBody(s.homework, vm::refresh) { _ ->
                if (nextHomework.isEmpty()) InfoText("Aucun devoir à venir.")
                else nextHomework.forEach { h -> key(h.id) { HomeworkCompact(h) { onNavigate(Routes.HOMEWORK) } } }
            }
        }
    }
    val gradesBlock: @Composable () -> Unit = {
        Block {
            SectionHeader("Dernières notes", onSeeAll = { onNavigate(Routes.GRADES) })
            SectionBody(s.grades, vm::refresh) { _ ->
                if (lastGrades.isEmpty()) InfoText("Aucune note pour le moment.")
                else lastGrades.forEach { g -> key(g.id) { GradeRow(g, onClick = { onNavigate(Routes.GRADES) }) } }
            }
        }
    }
    val tomorrowBlock: @Composable () -> Unit = {
        Block {
            SectionHeader("Emploi du temps de demain", onSeeAll = { onNavigate(Routes.TIMETABLE) })
            SectionBody(s.lessons, vm::refresh) { _: List<Lesson> ->
                if (tomorrow.isEmpty()) InfoText("Pas de cours demain.")
                else TomorrowSummary(tomorrow) { onNavigate(Routes.TIMETABLE) }
            }
        }
    }

    LightStatusBarIcons()
    PullToRefreshBox(
        isRefreshing = s.refreshing,
        onRefresh = vm::refresh,
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxHeight().widthIn(max = if (wide) 1240.dp else 720.dp).fillMaxWidth(),
            contentPadding = PaddingValues(start = hPad, end = hPad, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "hero") {
                GradientSurface(
                    Modifier.bleed(hPad).fillMaxWidth(),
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
                        // Tablette / paysage : les 4 tuiles sur une ligne ; téléphone : 2 x 2.
                        val tiles: List<@Composable (Modifier) -> Unit> = listOf(
                            { m -> StatTile(
                                m, Icons.Outlined.Grade, "Moyenne",
                                when {
                                    s.grades is LoadState.Loading -> null
                                    period?.generalAverage != null -> formatNumber(period.generalAverage)
                                    else -> "–"
                                },
                                if (period?.generalAverageComputed == true) "calculée" else period?.name,
                            ) { onNavigate(Routes.GRADES) } },
                            { m -> StatTile(
                                m, Icons.AutoMirrored.Outlined.Assignment, "Devoirs à faire",
                                if (s.homework is LoadState.Loading) null else if (s.homework is LoadState.Error) "–" else todo.size.toString(),
                                todo.count { it.dueDate == today.plusDays(1) }.takeIf { it > 0 }?.let { "$it pour demain" },
                            ) { onNavigate(Routes.HOMEWORK) } },
                            { m -> StatTile(
                                m, Icons.Outlined.Schedule, "Prochain cours",
                                when {
                                    s.lessons is LoadState.Loading -> null
                                    nextLesson != null -> nextLesson.start.hourMinute()
                                    else -> "–"
                                },
                                nextLesson?.subjectName,
                            ) { onNavigate(Routes.TIMETABLE) } },
                            { m -> StatTile(
                                m, Icons.Outlined.EventBusy, "Abs. non justifiées",
                                if (s.vieScolaire is LoadState.Loading) null else unjustified?.toString() ?: "–",
                                null,
                            ) { onNavigate(Routes.ABSENCES) } },
                        )
                        tiles.chunked(if (window.widthDp >= 600) 4 else 2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                row.forEach { tile -> tile(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
            if (s.offline) item(key = "offline") { OfflineBanner(s.lastSync) }

            if (wide) {
                // Grand écran : deux colonnes (Aujourd'hui + devoirs | notes + demain).
                item(key = "columns", contentType = "columns") {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            todayBlock(); homeworkBlock()
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            gradesBlock(); tomorrowBlock()
                        }
                    }
                }
            } else {
                item(key = "today", contentType = "block") { todayBlock() }
                item(key = "hw", contentType = "block") { homeworkBlock() }
                item(key = "grades", contentType = "block") { gradesBlock() }
                item(key = "tomorrow", contentType = "block") { tomorrowBlock() }
            }
        }
    }
}

/** Affiche un bloc de l'accueil selon son état (shimmer, erreur, vide, contenu). */
@Composable
private fun <T> SectionBody(
    state: LoadState<T>,
    onRetry: () -> Unit,
    showLoading: Boolean = true,
    content: @Composable (T) -> Unit,
) {
    when (state) {
        LoadState.Loading -> if (showLoading) ShimmerCard()
        is LoadState.Error -> AppCard {
            Column {
                Text(state.message, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onRetry) { Text("Réessayer") }
            }
        }
        is LoadState.Empty -> if (showLoading) InfoText(state.message)
        is LoadState.Success -> content(state.data)
    }
}

@Composable
private fun Block(content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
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
