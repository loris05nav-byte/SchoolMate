package com.moneole.hub.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moneole.hub.domain.Grade
import com.moneole.hub.domain.Homework
import com.moneole.hub.domain.Lesson
import com.moneole.hub.ui.components.AppCard
import com.moneole.hub.ui.components.StatusBadge
import com.moneole.hub.ui.components.SubjectBadge
import com.moneole.hub.ui.theme.LocalStatusColors
import com.moneole.hub.utils.dayMonth
import com.moneole.hub.utils.formatNumber
import com.moneole.hub.utils.hourMinute
import com.moneole.hub.utils.relativeDayLabel
import java.time.LocalDate

@Composable
fun gradeColor(g: Grade): Color {
    val s = LocalStatusColors.current
    val v = g.on20 ?: return MaterialTheme.colorScheme.onSurfaceVariant
    return when {
        v >= 14 -> s.success
        v < 10 -> s.warning
        else -> MaterialTheme.colorScheme.primary
    }
}

fun gradeText(g: Grade): String =
    if (g.value != null) "${g.rawValue}${g.outOf?.let { "/" + formatNumber(it, 0) } ?: ""}" else g.rawValue.ifBlank { "–" }

@Composable
fun GradeRow(g: Grade, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, expanded: Boolean = false) {
    AppCard(modifier, onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SubjectBadge(g.subjectCode, g.subjectName)
                    Spacer(Modifier.padding(top = 4.dp))
                    Text(
                        g.title,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = if (expanded) 4 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOfNotNull(
                            g.date?.dayMonth(),
                            g.type.takeIf { it.isNotBlank() },
                            "coef ${formatNumber(g.coef)}",
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        gradeText(g),
                        style = MaterialTheme.typography.titleMedium,
                        color = gradeColor(g),
                    )
                    if (g.notSignificant) {
                        StatusBadge("Non significative", MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (expanded) {
                val details = listOfNotNull(
                    g.classAverage.takeIf { it.isNotBlank() }?.let { "Moyenne classe : $it" },
                    g.classMin.takeIf { it.isNotBlank() }?.let { "Min : $it" },
                    g.classMax.takeIf { it.isNotBlank() }?.let { "Max : $it" },
                )
                if (details.isNotEmpty()) {
                    Text(details.joinToString("  ·  "), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (g.comment.isNotBlank()) {
                Text(
                    "« ${g.comment} »",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (expanded) 10 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun HomeworkCompact(h: Homework, onClick: () -> Unit) {
    val status = LocalStatusColors.current
    val today = LocalDate.now()
    AppCard(onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { SubjectBadge(h.subjectCode, h.subjectName) }
                when {
                    h.done -> StatusBadge("Fait", status.success)
                    h.dueDate.isBefore(today) -> StatusBadge("En retard", status.error)
                    else -> StatusBadge(relativeDayLabel(h.dueDate), status.accent)
                }
            }
            if (h.isTest) StatusBadge("Contrôle", status.warning)
            Text(
                h.content.ifBlank { "Contenu non disponible" },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = if (h.content.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun LessonRow(l: Lesson, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val status = LocalStatusColors.current
    val accent = when {
        l.isCancelled -> status.error
        l.isModified -> status.warning
        else -> null
    }
    AppCard(modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.widthIn(min = 56.dp)) {
                Text(l.start.hourMinute(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(l.end.hourMinute(), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { SubjectBadge(l.subjectCode, l.subjectName.ifBlank { "Cours" }) }
                    when {
                        l.isCancelled -> StatusBadge("Annulé", status.error)
                        l.isModified -> StatusBadge("Modifié", status.warning)
                    }
                }
                val details = listOf(l.room.takeIf { it.isNotBlank() }?.let { "Salle $it" }, l.teacher.takeIf { it.isNotBlank() })
                    .filterNotNull().joinToString(" · ")
                if (details.isNotBlank()) {
                    Text(
                        details,
                        style = MaterialTheme.typography.bodySmall,
                        color = accent ?: MaterialTheme.colorScheme.onSurfaceVariant,
                        textDecoration = if (l.isCancelled) TextDecoration.LineThrough else null,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun InfoText(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
    )
}
