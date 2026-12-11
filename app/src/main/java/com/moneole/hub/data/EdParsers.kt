package com.moneole.hub.data

import com.moneole.hub.domain.AbsenceItem
import com.moneole.hub.domain.Attachment
import com.moneole.hub.domain.AttachmentKind
import com.moneole.hub.domain.Grade
import com.moneole.hub.domain.GradesData
import com.moneole.hub.domain.Homework
import com.moneole.hub.domain.HomeworkData
import com.moneole.hub.domain.Lesson
import com.moneole.hub.domain.MessageDetail
import com.moneole.hub.domain.MessageSummary
import com.moneole.hub.domain.Period
import com.moneole.hub.domain.SanctionItem
import com.moneole.hub.domain.SubjectAverage
import com.moneole.hub.domain.TimelineItem
import com.moneole.hub.domain.VieScolaireData
import com.moneole.hub.utils.arr
import com.moneole.hub.utils.asArr
import com.moneole.hub.utils.asObj
import com.moneole.hub.utils.bool
import com.moneole.hub.utils.decodeBase64Html
import com.moneole.hub.utils.long
import com.moneole.hub.utils.num
import com.moneole.hub.utils.obj
import com.moneole.hub.utils.parseEdDate
import com.moneole.hub.utils.parseEdDateTime
import com.moneole.hub.utils.str
import com.moneole.hub.utils.text
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.time.LocalDate

/** Conversion des réponses JSON EcoleDirecte vers les modèles du domaine. */
object EdParsers {

    fun grades(data: JsonElement): GradesData {
        val root = data.asObj() ?: return GradesData(emptyList(), emptyList())
        val grades = root.arr("notes").mapNotNull { it.asObj() }.map { n ->
            Grade(
                id = n.text("id"),
                subjectCode = n.text("codeMatiere"),
                subjectName = n.text("libelleMatiere").ifBlank { n.text("codeMatiere") },
                title = n.text("devoir").ifBlank { "Évaluation" },
                type = n.text("typeDevoir"),
                date = parseEdDate(n.str("date")),
                enteredOn = parseEdDate(n.str("dateSaisie")),
                rawValue = n.text("valeur"),
                value = n.num("valeur"),
                outOf = n.num("noteSur"),
                coef = n.num("coef") ?: 1.0,
                comment = n.text("commentaire"),
                classAverage = n.text("moyenneClasse"),
                classMin = n.text("minClasse"),
                classMax = n.text("maxClasse"),
                periodCode = n.text("codePeriode"),
                notSignificant = n.bool("nonSignificatif"),
            )
        }.sortedByDescending { it.date }

        val periods = root.arr("periodes").mapNotNull { it.asObj() }.map { p ->
            val code = p.text("codePeriode").ifBlank { p.text("idPeriode") }
            val ensemble = p.obj("ensembleMatieres")
            val periodGrades = grades.filter { it.periodCode == code }
            val subjects = ensemble?.arr("disciplines").orEmpty()
                .mapNotNull { it.asObj() }
                .filter { !it.bool("groupeMatiere") && !it.bool("sousMatiere") }
                .map { d ->
                    val subjectCode = d.text("codeMatiere")
                    val official = d.num("moyenne")
                    val computed = if (official == null) averageOf(periodGrades.filter { it.subjectCode == subjectCode }) else null
                    SubjectAverage(
                        code = subjectCode,
                        name = d.text("discipline").ifBlank { subjectCode },
                        average = official ?: computed,
                        classAverage = d.num("moyenneClasse"),
                        coef = d.num("coef")?.takeIf { it > 0 } ?: 1.0,
                        teachers = d.arr("professeurs").mapNotNull { it.asObj()?.text("nom") }
                            .filter { it.isNotBlank() }.joinToString(", "),
                        computed = official == null && computed != null,
                    )
                }
            val official = ensemble?.num("moyenneGenerale")
            val computedGeneral = if (official == null) {
                val withAvg = subjects.filter { it.average != null }
                if (withAvg.isEmpty()) null
                else withAvg.sumOf { it.average!! * it.coef } / withAvg.sumOf { it.coef }
            } else null
            Period(
                code = code,
                name = p.text("periode").ifBlank { code },
                start = parseEdDate(p.str("dateDebut")),
                end = parseEdDate(p.str("dateFin")),
                isAnnual = p.bool("annuel"),
                generalAverage = official ?: computedGeneral,
                generalAverageComputed = official == null && computedGeneral != null,
                classAverage = ensemble?.num("moyenneClasse"),
                subjects = subjects,
            )
        }
        return GradesData(periods, grades)
    }

    /** Moyenne pondérée sur 20 des notes significatives. */
    private fun averageOf(grades: List<Grade>): Double? {
        val usable = grades.filter { !it.notSignificant && it.on20 != null && it.coef > 0 }
        if (usable.isEmpty()) return null
        return usable.sumOf { it.on20!! * it.coef } / usable.sumOf { it.coef }
    }

    /**
     * [data] est l'objet construit par le dépôt : { "summary": <cahierdetexte.awp>, "days": { "yyyy-MM-dd": <cahierdetexte/date.awp> } }
     */
    fun homework(data: JsonElement): HomeworkData {
        val root = data.asObj() ?: return HomeworkData(emptyList())
        val days = root.obj("days") ?: JsonObject(emptyMap())
        val summary = root.obj("summary") ?: JsonObject(emptyMap())
        val result = LinkedHashMap<Long, Homework>()

        // Détail par jour (contenu, pièces jointes)
        for ((dateStr, dayEl) in days) {
            val date = parseEdDate(dateStr) ?: continue
            val day = dayEl.asObj() ?: continue
            for (m in day.arr("matieres").mapNotNull { it.asObj() }) {
                val todo = m.obj("aFaire") ?: continue
                val id = todo.long("idDevoir") ?: m.long("id") ?: continue
                result[id] = Homework(
                    id = id,
                    dueDate = date,
                    givenOn = parseEdDate(todo.str("donneLe")),
                    subjectCode = m.text("codeMatiere"),
                    subjectName = m.text("matiere").ifBlank { m.text("codeMatiere") },
                    teacher = m.text("nomProf").removePrefix("par ").trim(),
                    content = decodeBase64Html(todo.str("contenu")),
                    done = todo.bool("effectue"),
                    isTest = m.bool("interrogation"),
                    onlineSubmission = todo.bool("rendreEnLigne"),
                    attachments = todo.arr("documents").mapNotNull { it.asObj() }.mapNotNull { d ->
                        Attachment(
                            id = d.long("id") ?: return@mapNotNull null,
                            name = d.text("libelle").ifBlank { "Document" },
                            fileType = d.text("type").ifBlank { "FICHIER_CDT" },
                            kind = AttachmentKind.HOMEWORK,
                        )
                    },
                )
            }
        }
        // Résumé (si le détail d'un jour n'a pas pu être chargé)
        for ((dateStr, listEl) in summary) {
            val date = parseEdDate(dateStr) ?: continue
            for (h in listEl.asArr().orEmpty().mapNotNull { it.asObj() }) {
                if (!h.bool("aFaire")) continue
                val id = h.long("idDevoir") ?: continue
                if (result.containsKey(id)) continue
                result[id] = Homework(
                    id = id,
                    dueDate = date,
                    givenOn = parseEdDate(h.str("donneLe")),
                    subjectCode = h.text("codeMatiere"),
                    subjectName = h.text("matiere").ifBlank { h.text("codeMatiere") },
                    teacher = "",
                    content = "",
                    done = h.bool("effectue"),
                    isTest = h.bool("interrogation"),
                    onlineSubmission = h.bool("rendreEnLigne"),
                    attachments = emptyList(),
                )
            }
        }
        return HomeworkData(result.values.sortedWith(compareBy({ it.dueDate }, { it.subjectName })))
    }

    fun timetable(data: JsonElement): List<Lesson> =
        data.asArr().orEmpty().mapNotNull { it.asObj() }.mapNotNull { c ->
            val start = parseEdDateTime(c.str("start_date")) ?: return@mapNotNull null
            val end = parseEdDateTime(c.str("end_date")) ?: start.plusHours(1)
            Lesson(
                id = c.long("id") ?: start.hashCode().toLong(),
                start = start,
                end = end,
                subjectCode = c.text("codeMatiere"),
                subjectName = c.text("matiere").ifBlank { c.text("text") }.ifBlank { c.text("typeCours") },
                teacher = c.text("prof"),
                room = c.text("salle"),
                group = c.text("groupe").ifBlank { c.text("classe") },
                kind = c.text("typeCours"),
                isCancelled = c.bool("isAnnule"),
                isModified = c.bool("isModifie"),
            )
        }.sortedBy { it.start }

    fun vieScolaire(data: JsonElement): VieScolaireData {
        val root = data.asObj() ?: return VieScolaireData(emptyList(), emptyList())
        val absences = root.arr("absencesRetards").mapNotNull { it.asObj() }.map { a ->
            AbsenceItem(
                id = a.long("id") ?: 0L,
                isDelay = a.text("typeElement").contains("retard", ignoreCase = true),
                date = parseEdDate(a.str("date")),
                displayDate = a.text("displayDate"),
                label = a.text("libelle"),
                reason = a.text("motif"),
                justified = a.bool("justifie"),
                comment = a.text("commentaire"),
            )
        }.sortedByDescending { it.date }
        val sanctions = root.arr("sanctionsEncouragements").mapNotNull { it.asObj() }.map { s ->
            SanctionItem(
                id = s.long("id") ?: 0L,
                type = s.text("typeElement").ifBlank { "Sanction" },
                date = parseEdDate(s.str("date")),
                displayDate = s.text("displayDate"),
                label = s.text("libelle"),
                reason = s.text("motif"),
                by = s.text("par"),
                comment = s.text("commentaire"),
                todo = s.text("aFaire"),
            )
        }.sortedByDescending { it.date }
        return VieScolaireData(absences, sanctions)
    }

    fun messages(data: JsonElement): List<MessageSummary> {
        val received = data.asObj()?.obj("messages")?.arr("received").orEmpty()
        return received.mapNotNull { it.asObj() }.map { m ->
            MessageSummary(
                id = m.long("id") ?: 0L,
                subject = m.text("subject").ifBlank { "(Sans objet)" },
                from = sender(m.obj("from")),
                date = parseEdDateTime(m.str("date")),
                read = m.bool("read"),
                hasAttachments = m.arr("files").isNotEmpty(),
            )
        }.sortedByDescending { it.date }
    }

    fun message(data: JsonElement): MessageDetail {
        val m = data.asObj() ?: JsonObject(emptyMap())
        return MessageDetail(
            id = m.long("id") ?: 0L,
            subject = m.text("subject").ifBlank { "(Sans objet)" },
            from = sender(m.obj("from")),
            date = parseEdDateTime(m.str("date")),
            content = decodeBase64Html(m.str("content")),
            attachments = m.arr("files").mapNotNull { it.asObj() }.mapNotNull { f ->
                Attachment(
                    id = f.long("id") ?: return@mapNotNull null,
                    name = f.text("libelle").ifBlank { "Pièce jointe" },
                    fileType = f.text("type").ifBlank { "PIECE_JOINTE" },
                    kind = AttachmentKind.MESSAGE,
                )
            },
        )
    }

    fun timeline(data: JsonElement): List<TimelineItem> =
        data.asArr().orEmpty().mapNotNull { it.asObj() }.map { t ->
            TimelineItem(
                date = parseEdDate(t.str("date")),
                type = t.text("typeElement"),
                title = t.text("titre"),
                subtitle = t.text("soustitre"),
                content = t.text("contenu"),
            )
        }.sortedByDescending { it.date }

    private fun sender(from: JsonObject?): String {
        if (from == null) return "Expéditeur inconnu"
        val name = from.text("name")
        if (name.isNotBlank()) return name
        return listOf(from.text("civilite"), from.text("prenom"), from.text("particule"), from.text("nom"))
            .filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Expéditeur inconnu" }
    }
}
