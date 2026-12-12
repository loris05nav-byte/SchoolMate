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
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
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
    @Volatile private var overridesSince = 0L

    /** Dernier résultat décodé de chaque donnée : réaffichage instantané en changeant d'onglet. */
    private val memory = ConcurrentHashMap<String, Synced<*>>()
    private val inFlightLoads = ConcurrentHashMap<String, Deferred<Synced<*>>>()
    /** Les requêtes partagées vivent indépendamment de l'écran qui les a lancées. */
    private val fetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /* ------------------------- Notes ------------------------- */

    suspend fun cachedGrades() = cached(KEY_GRADES, EdParsers::grades)
    suspend fun grades(force: Boolean = false): Synced<GradesData> = load(KEY_GRADES, force, EdParsers::grades) {
        session.call { id -> api.notes(id, edBody(buildJsonObject { put("anneeScolaire", "") })) }
    }

    /* ------------------------- Devoirs ------------------------- */

    suspend fun cachedHomework() = cached(KEY_HOMEWORK, ::parseHomework)
    suspend fun homework(force: Boolean = false): Synced<HomeworkData> {
        val result = load(KEY_HOMEWORK, force, ::parseHomework) { fetchHomeworkBundle() }
        if (!result.offline && result.syncedAt > overridesSince) doneOverrides.clear()
        return result.copy(data = applyOverrides(result.data))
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
        val gate = Semaphore(4)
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
        overridesSince = System.currentTimeMillis()
    }

    /* ------------------------- Emploi du temps ------------------------- */

    suspend fun cachedTimetable(from: LocalDate, to: LocalDate) = cached(timetableKey(from, to), EdParsers::timetable)
    suspend fun timetable(from: LocalDate, to: LocalDate, force: Boolean = false): Synced<List<Lesson>> =
        load(timetableKey(from, to), force, EdParsers::timetable) {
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
    suspend fun vieScolaire(force: Boolean = false): Synced<VieScolaireData> = load(KEY_VIE_SCOLAIRE, force, EdParsers::vieScolaire) {
        session.call { id -> api.vieScolaire(id, edBody()) }
    }

    /* ------------------------- Messages ------------------------- */

    suspend fun cachedMessages() = cached(KEY_MESSAGES, EdParsers::messages)
    suspend fun messages(force: Boolean = false): Synced<List<MessageSummary>> = load(KEY_MESSAGES, force, EdParsers::messages) {
        session.call { id -> api.messages(id, edBody(buildJsonObject { put("anneeMessages", currentSchoolYear()) })) }
    }

    suspend fun cachedMessage(messageId: Long) = cached("message_$messageId", EdParsers::message)
    suspend fun message(messageId: Long, force: Boolean = false): Synced<MessageDetail> = load("message_$messageId", force, EdParsers::message) {
        session.call { id -> api.message(id, messageId, edBody(buildJsonObject { put("anneeMessages", currentSchoolYear()) })) }
    }

    /* ------------------------- Timeline ------------------------- */

    suspend fun cachedTimeline() = cached(KEY_TIMELINE, EdParsers::timeline)
    suspend fun timeline(force: Boolean = false): Synced<List<TimelineItem>> = load(KEY_TIMELINE, force, EdParsers::timeline) {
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
        memory.clear()
        cache.clear()
    }

    /** Lecture du cache : d'abord en mémoire (instantané), sinon Room (avec décodage). */
    private suspend fun <T> cached(key: String, parse: (JsonElement) -> T): Synced<T>? {
        @Suppress("UNCHECKED_CAST")
        (memory[key] as? Synced<T>)?.let { return it }
        return diskCached(key, parse)
    }

    private suspend fun <T> diskCached(key: String, parse: (JsonElement) -> T): Synced<T>? = withContext(Dispatchers.IO) {
        val entry = cache.get(key) ?: return@withContext null
        try {
            Synced(parse(AppJson.parseToJsonElement(entry.json)), entry.updatedAt, offline = true)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            null
        }
    }

    /**
     * Appel réseau, sauf si la même donnée a été synchronisée il y a moins de [FRESH_MS]
     * et que l'appel n'est pas forcé (pull-to-refresh / Actualiser forcent toujours le réseau).
     */
    private suspend fun <T> load(
        key: String,
        force: Boolean,
        parse: (JsonElement) -> T,
        remote: suspend () -> JsonElement,
    ): Synced<T> = withContext(Dispatchers.IO) {
        if (!force) {
            @Suppress("UNCHECKED_CAST")
            (memory[key] as? Synced<T>)?.let { m ->
                if (!m.offline && System.currentTimeMillis() - m.syncedAt < FRESH_MS) return@withContext m
            }
        }
        val inFlight = inFlightLoads.computeIfAbsent(key) {
            fetchScope.async(start = CoroutineStart.LAZY) { fetchAndStore(key, parse, remote) }
        }
        inFlight.invokeOnCompletion { inFlightLoads.remove(key, inFlight) }
        inFlight.start()
        @Suppress("UNCHECKED_CAST")
        inFlight.await() as Synced<T>
    }

    /** Une seule requête réseau à la fois par donnée : les écrans qui la demandent en même temps la partagent. */
    private suspend fun <T> fetchAndStore(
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
            val result = Synced(parsed, now, offline = false)
            memory[key] = result
            cache.put(CacheEntity(key, data.toString(), now))
            result
        } catch (e: AppError.Network) {
            val fallback = diskCached(key, parse) ?: throw e
            memory[key] = fallback
            fallback
        }
    }

    private companion object {
        const val KEY_GRADES = "notes"
        const val KEY_HOMEWORK = "devoirs"
        const val KEY_VIE_SCOLAIRE = "viescolaire"
        const val KEY_MESSAGES = "messages"
        const val KEY_TIMELINE = "timeline"
        const val FRESH_MS = 90_000L
    }
}
