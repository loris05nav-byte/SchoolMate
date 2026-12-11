package com.moneole.hub.domain

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalDateTime

enum class SchoolSource { ECOLEDIRECTE, PRONOTE }

@Serializable
data class UserProfile(
    val source: SchoolSource,
    val studentId: Int,
    val firstName: String,
    val lastName: String,
    val className: String,
    val school: String,
    val photoUrl: String? = null,
) {
    val fullName: String get() = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")
}

/* ---------- Notes ---------- */

data class Grade(
    val id: String,
    val subjectCode: String,
    val subjectName: String,
    val title: String,
    val type: String,
    val date: LocalDate?,
    val enteredOn: LocalDate?,
    val rawValue: String,
    val value: Double?,
    val outOf: Double?,
    val coef: Double,
    val comment: String,
    val classAverage: String,
    val classMin: String,
    val classMax: String,
    val periodCode: String,
    val notSignificant: Boolean,
) {
    /** Note ramenée sur 20 quand c'est possible (pour la couleur / le tri). */
    val on20: Double?
        get() = if (value != null && outOf != null && outOf > 0) value / outOf * 20.0 else null
}

data class SubjectAverage(
    val code: String,
    val name: String,
    val average: Double?,
    val classAverage: Double?,
    val coef: Double,
    val teachers: String,
    val computed: Boolean,
)

data class Period(
    val code: String,
    val name: String,
    val start: LocalDate?,
    val end: LocalDate?,
    val isAnnual: Boolean,
    val generalAverage: Double?,
    val generalAverageComputed: Boolean,
    val classAverage: Double?,
    val subjects: List<SubjectAverage>,
)

data class GradesData(val periods: List<Period>, val grades: List<Grade>) {
    fun isEmpty() = periods.isEmpty() && grades.isEmpty()

    /** Période en cours (ou la dernière non annuelle). */
    fun currentPeriod(today: LocalDate = LocalDate.now()): Period? {
        val regular = periods.filter { !it.isAnnual }
        return regular.firstOrNull { p ->
            p.start != null && p.end != null && !today.isBefore(p.start) && !today.isAfter(p.end)
        } ?: regular.lastOrNull { it.start == null || !it.start.isAfter(today) } ?: periods.firstOrNull()
    }
}

/* ---------- Devoirs ---------- */

data class Attachment(
    val id: Long,
    val name: String,
    val fileType: String,
    val kind: AttachmentKind,
)

enum class AttachmentKind { HOMEWORK, MESSAGE }

data class Homework(
    val id: Long,
    val dueDate: LocalDate,
    val givenOn: LocalDate?,
    val subjectCode: String,
    val subjectName: String,
    val teacher: String,
    val content: String,
    val done: Boolean,
    val isTest: Boolean,
    val onlineSubmission: Boolean,
    val attachments: List<Attachment>,
)

data class HomeworkData(val items: List<Homework>) {
    fun isEmpty() = items.isEmpty()
}

/* ---------- Emploi du temps ---------- */

data class Lesson(
    val id: Long,
    val start: LocalDateTime,
    val end: LocalDateTime,
    val subjectCode: String,
    val subjectName: String,
    val teacher: String,
    val room: String,
    val group: String,
    val kind: String,
    val isCancelled: Boolean,
    val isModified: Boolean,
) {
    val date: LocalDate get() = start.toLocalDate()
}

/* ---------- Vie scolaire ---------- */

data class AbsenceItem(
    val id: Long,
    val isDelay: Boolean,
    val date: LocalDate?,
    val displayDate: String,
    val label: String,
    val reason: String,
    val justified: Boolean,
    val comment: String,
)

data class SanctionItem(
    val id: Long,
    val type: String,
    val date: LocalDate?,
    val displayDate: String,
    val label: String,
    val reason: String,
    val by: String,
    val comment: String,
    val todo: String,
) {
    val isEncouragement: Boolean get() = type.contains("encourag", ignoreCase = true)
    val isPunishment: Boolean get() = type.contains("punition", ignoreCase = true)
}

data class VieScolaireData(val absences: List<AbsenceItem>, val sanctions: List<SanctionItem>)

/* ---------- Messages ---------- */

data class MessageSummary(
    val id: Long,
    val subject: String,
    val from: String,
    val date: LocalDateTime?,
    val read: Boolean,
    val hasAttachments: Boolean,
)

data class MessageDetail(
    val id: Long,
    val subject: String,
    val from: String,
    val date: LocalDateTime?,
    val content: String,
    val attachments: List<Attachment>,
)

/* ---------- Timeline ---------- */

data class TimelineItem(
    val date: LocalDate?,
    val type: String,
    val title: String,
    val subtitle: String,
    val content: String,
)
