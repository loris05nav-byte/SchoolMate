package com.moneole.hub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.moneole.hub.ui.components.SubjectIcon
import com.moneole.hub.ui.theme.LocalStatusColors
import com.moneole.hub.ui.theme.subjectColor
import com.moneole.hub.utils.dayMonth
import com.moneole.hub.utils.formatNumber
import com.moneole.hub.utils.hourMinute
import com.moneole.hub.utils.relativeDayLabel
import java.time.LocalDate
import java.time.LocalDateTime

@Composable
fun gradeColor(g: Grade): Color {
    val s = LocalStatusColors.current
    val v = g.on20 ?: return MaterialTheme.colorScheme.onSurfaceVariant
    return when {
        v >= 14 -> s.success
        v < 10 -> s.warning
        else -> s.accent
    }
}

fun gradeText(g: Grade): String =
    if (g.value != null) "${g.rawValue}${g.outOf?.let { "/" + formatNumber(it, 0) } ?: ""}" else g.rawValue.ifBlank { "–" }

/** Note dans une pastille colorée : valeur en gros, barème en petit. */
@Composable
fun GradePill(g: Grade) {
    val c = gradeColor(g)
    Column(
        Modifier.widthIn(min = 64.dp).clip(RoundedCornerShape(16.dp)).background(c.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(g.rawValue.ifBlank { "–" }, style = MaterialTheme.typography.titleMedium, color = c, maxLines = 1)
        if (g.value != null && g.outOf != null) {
            Text("/ ${formatNumber(g.outOf, 0)}", style = MaterialTheme.typography.labelSmall, color = c.copy(alpha = 0.8f))
        }
    }
}

@Composable
fun GradeRow(g: Grade, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, expanded: Boolean = false) {
    AppCard(modifier, onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SubjectIcon(g.subjectCode, g.subjectName)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(g.subjectName, style = MaterialTheme.typography.labelMedium,
                        color = subjectColor(g.subjectCode.ifBlank { g.subjectName }), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(g.title, style = MaterialTheme.typography.titleSmall,
                        maxLines = if (expanded) 4 else 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(g.date?.dayMonth(), g.type.takeIf { it.isNotBlank() }, "coef ${formatNumber(g.coef)}")
                            .joinToString("  ·  "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(10.dp))
                GradePill(g)
            }
            if (g.notSignificant) StatusBadge("Non significative", MaterialTheme.colorScheme.onSurfaceVariant)
            if (expanded) {
                val details = listOfNotNull(
                    g.classAverage.takeIf { it.isNotBlank() }?.let { "Moy. classe $it" },
                    g.classMin.takeIf { it.isNotBlank() }?.let { "Min $it" },
                    g.classMax.takeIf { it.isNotBlank() }?.let { "Max $it" },
                )
                if (details.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        details.forEach { StatusBadge(it, MaterialTheme.colorScheme.secondary) }
                    }
                }
            }
            if (g.comment.isNotBlank()) {
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(10.dp),
                ) {
                    Text("« ${g.comment} »", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (expanded) 10 else 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun HomeworkCompact(h: Homework, onClick: () -> Unit) {
    val status = LocalStatusColors.current
    val today = LocalDate.now()
    AppCard(onClick = onClick, accent = subjectColor(h.subjectCode.ifBlank { h.subjectName })) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SubjectIcon(h.subjectCode, h.subjectName, 38.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(h.subjectName, style = MaterialTheme.typography.titleSmall, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    when {
                        h.done -> StatusBadge("Fait", status.success)
                        h.dueDate.isBefore(today) -> StatusBadge("En retard", status.error)
                        h.isTest -> StatusBadge("Contrôle", status.warning)
                        else -> StatusBadge(relativeDayLabel(h.dueDate), status.accent)
                    }
                }
                Text(
                    h.content.ifBlank { "Contenu non disponible" },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Cours façon frise : heure, trait vertical avec point coloré, carte. */
@Composable
fun LessonRow(l: Lesson, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val status = LocalStatusColors.current
    val color = subjectColor(l.subjectCode.ifBlank { l.subjectName })
    val now = LocalDateTime.now()
    val live = !l.isCancelled && now.isAfter(l.start) && now.isBefore(l.end)
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(Modifier.width(48.dp).padding(top = 14.dp), horizontalAlignment = Alignment.End) {
            Text(l.start.hourMinute(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text(l.end.hourMinute(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(Modifier.width(28.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.width(2.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
            Box(
                Modifier.padding(top = 18.dp).size(if (live) 14.dp else 10.dp).clip(CircleShape)
                    .background(if (l.isCancelled) status.error else color),
            )
        }
        AppCard(Modifier.weight(1f), onClick = onClick, accent = if (l.isCancelled) status.error else color,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        l.subjectName.ifBlank { "Cours" },
                        style = MaterialTheme.typography.titleSmall,
                        textDecoration = if (l.isCancelled) TextDecoration.LineThrough else null,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    when {
                        l.isCancelled -> StatusBadge("Annulé", status.error)
                        l.isModified -> StatusBadge("Modifié", status.warning)
                        live -> StatusBadge("En cours", status.success)
                    }
                }
                val details = listOfNotNull(l.room.takeIf { it.isNotBlank() }?.let { "Salle $it" }, l.teacher.takeIf { it.isNotBlank() })
                    .joinToString("  ·  ")
                if (details.isNotBlank()) {
                    Text(details, style = MaterialTheme.typography.bodySmall,
                        color = if (l.isModified && !l.isCancelled) status.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 4.dp),
    )
}
