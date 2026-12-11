package com.moneole.hub.data

import com.moneole.hub.data.local.CacheDao
import com.moneole.hub.data.local.CacheEntity
import com.moneole.hub.data.remote.EcoleDirecteApi
import com.moneole.hub.data.remote.edBody
import com.moneole.hub.domain.AppError
import com.moneole.hub.domain.Attachment
import com.moneole.hub.domain.AttachmentKind
import com.moneole.hub.domain.GradesData
import com.moneole.hub.domain.HomeworkData
import com.moneole.hub.domain.Lesson
import com.moneole.hub.domain.MessageDetail
import com.moneole.hub.domain.MessageSummary
import com.moneole.hub.domain.Synced
import com.moneole.hub.domain.TimelineItem
import com.moneole.hub.domain.VieScolaireData
import com.moneole.hub.utils.AppJson
import com.moneole.hub.utils.AppLog
import com.moneole.hub.utils.asObj
import com.moneole.hub.utils.currentSchoolYear
import com.moneole.hub.utils.isoString
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/**
 * Accès aux données EcoleDirecte : appel réseau systématique, mise en cache Room
 * de la réponse, et repli sur le cache (mode hors ligne) si le réseau est indisponible.
 */
class EdRepository(
    private val api: EcoleDirecteApi,
    private val session: EdSession,
    private val cache: CacheDao,
) {
    /** États « fait » modifiés localement depuis le dernier chargement réseau des devoirs. */
    private val doneOverrides = ConcurrentHashMap<Long, Boolean>()

    /* ------------------------- Notes ------------------------- */

    suspend fun cachedGrades() = cached(KEY_GRADES, EdParsers::grades)
    suspend fun grades(): Synced<GradesData> = load(KEY_GRADES, EdParsers::grades) {
        session.call { id -> api.notes(id, edBody(buildJsonObject { put("anneeScolaire", "") })) }
    }

    /* ------------------------- Devoirs ------------------------- */

    suspend fun cachedHomework() = cached(KEY_HOMEWORK, ::parseHomework)
    suspend fun homework(): Synced<HomeworkData> {
        val result = load(KEY_HOMEWORK, ::parseHomework) { fetchHomeworkBundle() }
        if (!result.offline) doneOverrides.clear()
        return if (result.offline) result else result.copy(data = applyOverrides(result.data))
    }

    private fun parseHomework(el: JsonElement): HomeworkData = applyOverrides(EdParsers.homework(el))

    private fun applyOverrides(data: HomeworkData): HomeworkData =
        if (doneOverrides.isEmpty()) data
        else HomeworkData(data.items.map { h -> doneOverrides[h.id]?.let { h.copy(done = it) } ?: h })

    /** Résumé des devoirs à venir + détail de chaque jour + 7 derniers jours ouvrés (devoirs en retard). */
    private suspend fun fetchHomeworkBundle(): JsonElement = coroutineScope {
        val summary = session.call { id -> api.homeworkSummary(id, edBody()) }
        val today = LocalDate.now()
        val upcomingDates = summary.asObj()?.keys.orEmpty().toSortedSet()
        val pastDates = (1..10).map { today.minusDays(it.toLong()) }
            .filter { it.dayOfWeek != DayOfWeek.SATURDAY && it.dayOfWeek != DayOfWeek.SUNDAY }
            .take(7)
            .map { it.isoString() }
        val gate = Semaphore(3)
        val days = (upcomingDates + pastDates).distinct().map { date ->
            async {
                gate.withPermit {
                    try {
                        date to session.call { id -> api.homeworkOfDay(id, date, edBody()) }
                    } catch (e: AppError.Api) {
                        AppLog.network("Détail des devoirs du $date indisponible")
                        null
                    }
                }
            }
        }.awaitAll().filterNotNull()
        buildJsonObject {
            put("summary", summary)
            put("days", JsonObject(days.toMap()))
        }
    }

    suspend fun setHomeworkDone(homeworkId: Long, done: Boolean) {
        val body = buildJsonObject {
            put("idDevoirsEffectues", buildJsonArray { if (done) add(kotlinx.serialization.json.JsonPrimitive(homeworkId)) })
            put("idDevoirsNonEffectues", buildJsonArray { if (!done) add(kotlinx.serialization.json.JsonPrimitive(homeworkId)) })
        }
        session.call { id -> api.setHomeworkDone(id, edBody(body)) }
        doneOverrides[homeworkId] = done
    }

    /* ------------------------- Emploi du temps ------------------------- */

    suspend fun cachedTimetable(from: LocalDate, to: LocalDate) = cached(timetableKey(from, to), EdParsers::timetable)
    suspend fun timetable(from: LocalDate, to: LocalDate): Synced<List<Lesson>> =
        load(timetableKey(from, to), EdParsers::timetable) {
            session.call { id ->
                api.timetable(id, edBody(buildJsonObject {
                    put("dateDebut", from.isoString())
                    put("dateFin", to.isoString())
                    put("avecTrous", false)
                }))
            }
        }

    private fun timetableKey(from: LocalDate, to: LocalDate) = "edt_${from.isoString()}_${to.isoString()}"

    /* ------------------------- Vie scolaire ------------------------- */

    suspend fun cachedVieScolaire() = cached(KEY_VIE_SCOLAIRE, EdParsers::vieScolaire)
    suspend fun vieScolaire(): Synced<VieScolaireData> = load(KEY_VIE_SCOLAIRE, EdParsers::vieScolaire) {
        session.call { id -> api.vieScolaire(id, edBody()) }
    }

    /* ------------------------- Messages ------------------------- */

    suspend fun cachedMessages() = cached(KEY_MESSAGES, EdParsers::messages)
    suspend fun messages(): Synced<List<MessageSummary>> = load(KEY_MESSAGES, EdParsers::messages) {
        session.call { id -> api.messages(id, edBody(buildJsonObject { put("anneeMessages", currentSchoolYear()) })) }
    }

    suspend fun cachedMessage(messageId: Long) = cached("message_$messageId", EdParsers::message)
    suspend fun message(messageId: Long): Synced<MessageDetail> = load("message_$messageId", EdParsers::message) {
        session.call { id -> api.message(id, messageId, edBody(buildJsonObject { put("anneeMessages", currentSchoolYear()) })) }
    }

    /* ------------------------- Timeline ------------------------- */

    suspend fun cachedTimeline() = cached(KEY_TIMELINE, EdParsers::timeline)
    suspend fun timeline(): Synced<List<TimelineItem>> = load(KEY_TIMELINE, EdParsers::timeline) {
        session.call { id -> api.timeline(id, edBody()) }
    }

    /* ------------------------- Pièces jointes ------------------------- */

    suspend fun download(attachment: Attachment, cacheDir: File): File = withContext(Dispatchers.IO) {
        val (type, year) = when (attachment.kind) {
            AttachmentKind.HOMEWORK -> attachment.fileType.ifBlank { "FICHIER_CDT" } to null
            AttachmentKind.MESSAGE -> "PIECE_JOINTE" to currentSchoolYear()
        }
        val body = session.raw {
            api.download(attachment.id, type, year, edBody(buildJsonObject { put("forceDownload", 0) }))
        }
        val dir = File(cacheDir, "attachments").apply { mkdirs() }
        val safeName = attachment.name.replace(Regex("[^A-Za-z0-9._ -]"), "_").take(80).ifBlank { "document" }
        val file = File(dir, "${attachment.id}_$safeName")
        body.use { b -> file.outputStream().use { out -> b.byteStream().copyTo(out) } }
        file
    }

    /* ------------------------- Commun ------------------------- */

    suspend fun clearCache() {
        doneOverrides.clear()
        cache.clear()
    }

    private suspend fun <T> cached(key: String, parse: (JsonElement) -> T): Synced<T>? = withContext(Dispatchers.IO) {
        val entry = cache.get(key) ?: return@withContext null
        try {
            Synced(parse(AppJson.parseToJsonElement(entry.json)), entry.updatedAt, offline = true)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            null
        }
    }

    private suspend fun <T> load(
        key: String,
        parse: (JsonElement) -> T,
        remote: suspend () -> JsonElement,
    ): Synced<T> = withContext(Dispatchers.IO) {
        try {
            val data = remote()
            val parsed = try {
                parse(data)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                AppLog.error("Réponse EcoleDirecte inattendue pour $key", e)
                throw AppError.Api("Réponse inattendue d'EcoleDirecte.")
            }
            val now = System.currentTimeMillis()
            cache.put(CacheEntity(key, data.toString(), now))
            Synced(parsed, now, offline = false)
        } catch (e: AppError.Network) {
            cached(key, parse) ?: throw e
        }
    }

    private companion object {
        const val KEY_GRADES = "notes"
        const val KEY_HOMEWORK = "devoirs"
        const val KEY_VIE_SCOLAIRE = "viescolaire"
        const val KEY_MESSAGES = "messages"
        const val KEY_TIMELINE = "timeline"
    }
}
