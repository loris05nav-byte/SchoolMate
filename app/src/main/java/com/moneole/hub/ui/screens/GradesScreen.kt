package com.moneole.hub.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.moneole.hub.domain.SubjectAverage
import com.moneole.hub.ui.components.GradientSurface
import com.moneole.hub.ui.components.SegmentedPill
import com.moneole.hub.ui.components.SubjectIcon
import com.moneole.hub.ui.theme.subjectColor
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneole.hub.domain.Period
import com.moneole.hub.ui.components.AppCard
import com.moneole.hub.ui.components.FilterChipsRow
import com.moneole.hub.ui.components.RefreshableList
import com.moneole.hub.ui.components.fullItem
import com.moneole.hub.ui.components.SearchField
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
            fullItem(key = "sync") { SyncLine(s.load.syncedAt, s.refreshing, vm::refresh) }
            fullItem(key = "search") { SearchField(f.query, vm::setQuery, "Rechercher une note, une matière…") }
            if (s.periods.isNotEmpty()) fullItem(key = "periods") {
                FilterChipsRow(s.periods.map { it.code to it.name }, f.periodCode ?: "", vm::setPeriod)
            }
            fullItem(key = "tab") { SegmentedPill(GradesTab.entries.map { it to it.label }, f.tab, vm::setTab) }
        },
    ) { _ ->
        s.selectedPeriod?.let { p -> fullItem(key = "avg") { GeneralAverageCard(p) } }
        when (f.tab) {
            GradesTab.GRADES -> {
                fullItem(key = "subjects") {
                    FilterChipsRow(
                        listOf<Pair<String?, String>>(null to "Toutes") + s.subjects.map { it.first to it.second },
                        f.subjectCode,
                        vm::setSubject,
                        dotFor = { it },
                    )
                }
                fullItem(key = "sort") {
                    FilterChipsRow(GradeSort.entries.map { it to it.label }, f.sort, vm::setSort)
                }
                items(s.grades, key = { "grade_${it.id}_${it.subjectCode}" }, contentType = { "GradesScreen_grades" }) { g ->
                    GradeRow(
                        g,
                        expanded = expandedId == g.id,
                        onClick = { expandedId = if (expandedId == g.id) null else g.id },
                    )
                }
            }
            GradesTab.AVERAGES -> {
                val subjects = s.selectedPeriod?.subjects.orEmpty()
                if (subjects.isEmpty()) fullItem(key = "noAvg") { InfoText("Aucune moyenne par matière publiée pour cette période.") }
                else items(subjects, key = { "avg_${it.code}_${it.name}" }, contentType = { "GradesScreen_subjects" }) { sa -> SubjectAverageRow(sa) }
            }
        }
    }
}

@Composable
private fun SubjectAverageRow(sa: SubjectAverage) {
    val color = subjectColor(sa.code.ifBlank { sa.name })
    val progress = animateFloatAsState(((sa.average ?: 0.0) / 20.0).toFloat().coerceIn(0f, 1f), tween(700), label = "avg")
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SubjectIcon(sa.code, sa.name, 38.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(sa.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(
                            sa.teachers.takeIf { it.isNotBlank() },
                            sa.classAverage?.let { "classe ${formatNumber(it)}" },
                            "calculée".takeIf { sa.computed },
                        ).joinToString("  ·  "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(formatNumber(sa.average), style = MaterialTheme.typography.titleMedium, color = color)
            }
            // Barre dessinée directement : l'animation ne recompose pas la carte.
            Box(
                Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.12f))
                    .drawBehind {
                        val w = size.width * progress.value
                        if (w > 0f) drawRoundRect(
                            Brush.horizontalGradient(listOf(color.copy(alpha = 0.7f), color), endX = w),
                            size = Size(w, size.height),
                            cornerRadius = CornerRadius(size.height / 2, size.height / 2),
                        )
                    },
            )
        }
    }
}

@Composable
private fun GeneralAverageCard(p: Period) {
    val target = ((p.generalAverage ?: 0.0) / 20.0).toFloat().coerceIn(0f, 1f)
    val progress by animateFloatAsState(target, tween(900), label = "general")
    GradientSurface(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Moyenne générale", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
                Text(p.name, style = MaterialTheme.typography.titleMedium, color = Color.White)
                p.classAverage?.let {
                    Text("Classe : ${formatNumber(it)}", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                }
                if (p.generalAverageComputed) {
                    Text("Calculée à partir des moyennes par matière", style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.7f))
                }
            }
            Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 10.dp.toPx()
                    val inset = stroke / 2
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(Color.White.copy(alpha = 0.18f), -90f, 360f, false, Offset(inset, inset), arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round))
                    drawArc(Color.White, -90f, 360f * progress, false, Offset(inset, inset), arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (p.generalAverage != null) formatNumber(p.generalAverage) else "–",
                        style = MaterialTheme.typography.headlineSmall, color = Color.White)
                    Text("/ 20", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                }
            }
        }
    }
}
