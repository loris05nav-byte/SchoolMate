package com.moneole.hub.data

import com.moneole.hub.data.local.SecureStore
import com.moneole.hub.data.remote.TokenHolder
import com.moneole.hub.domain.AppError
import com.moneole.hub.domain.SchoolSource
import com.moneole.hub.utils.AppJson
import com.moneole.hub.utils.AppLog
import com.moneole.hub.utils.asObj
import com.moneole.hub.utils.int
import com.moneole.hub.utils.text
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import okhttp3.ResponseBody
import retrofit2.Response
import java.io.IOException

/**
 * Exécute les appels authentifiés EcoleDirecte : vérifie le code de réponse, renouvelle la
 * session si elle a expiré (401 ou codes 520/525) et sinon signale « Session expirée ».
 */
class EdSession(
    private val store: SecureStore,
    private val tokens: TokenHolder,
    private val auth: EdAuthRepository,
) {
    private val _expired = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val expiredEvents: SharedFlow<Unit> = _expired.asSharedFlow()

    private val reloginMutex = Mutex()

    private sealed interface Outcome {
        data class Ok(val data: JsonElement) : Outcome
        data object Expired : Outcome
    }

    fun studentId(): Int {
        val profile = store.profile ?: throw AppError.SessionExpired()
        if (profile.source == SchoolSource.PRONOTE) {
            throw AppError.Unsupported("Les données Pronote ne sont pas encore branchées dans cette version : seule la connexion est disponible.")
        }
        return profile.studentId
    }

    /** Renvoie la partie "data" de la réponse JSON. */
    suspend fun call(request: suspend (studentId: Int) -> Response<ResponseBody>): JsonElement {
        val id = studentId()
        val tokenUsed = tokens.token
        when (val first = execute { request(id) }) {
            is Outcome.Ok -> return first.data
            Outcome.Expired -> Unit
        }
        val renewed = reloginMutex.withLock {
            if (tokens.token != tokenUsed && !tokens.token.isNullOrBlank()) true else auth.silentRelogin()
        }
        if (!renewed) expire()
        return when (val second = execute { request(id) }) {
            is Outcome.Ok -> second.data
            Outcome.Expired -> expire()
        }
    }

    /** Appel brut (téléchargement de fichier) avec la même gestion d'expiration. */
    suspend fun raw(request: suspend () -> Response<ResponseBody>): ResponseBody {
        studentId()
        val resp = try {
            request()
        } catch (e: IOException) {
            AppLog.network("Impossible de joindre EcoleDirecte, vérifie ta connexion.", e)
            throw AppError.Network(e)
        }
        if (resp.code() == 401) expire()
        if (!resp.isSuccessful) throw AppError.Api("Téléchargement impossible (HTTP ${resp.code()}).")
        return resp.body() ?: throw AppError.Api("Fichier vide.")
    }

    private fun expire(): Nothing {
        tokens.clear()
        _expired.tryEmit(Unit)
        throw AppError.SessionExpired()
    }

    private suspend fun execute(request: suspend () -> Response<ResponseBody>): Outcome {
        val resp = try {
            request()
        } catch (e: IOException) {
            AppLog.network("Impossible de joindre EcoleDirecte, vérifie ta connexion.", e)
            throw AppError.Network(e)
        }
        if (resp.code() == 401 || resp.code() == 403) return Outcome.Expired
        val raw = try {
            (resp.body() ?: resp.errorBody())?.string().orEmpty()
        } catch (e: IOException) {
            AppLog.network("Impossible de joindre EcoleDirecte, vérifie ta connexion.", e)
            throw AppError.Network(e)
        }
        if (!resp.isSuccessful) {
            AppLog.network("EcoleDirecte a répondu HTTP ${resp.code()}")
            throw AppError.Api("EcoleDirecte ne répond pas correctement (HTTP ${resp.code()}). Réessaie plus tard.")
        }
        val json = runCatching { AppJson.parseToJsonElement(raw).asObj() }.getOrNull()
            ?: throw AppError.Api("Réponse illisible d'EcoleDirecte.")
        json.text("token").takeIf { it.isNotBlank() }?.let { tokens.update(it) }
        return when (val code = json.int("code")) {
            200 -> Outcome.Ok(json["data"] ?: JsonNull)
            520, 525 -> Outcome.Expired
            else -> {
                AppLog.network("EcoleDirecte a répondu code $code")
                throw AppError.Api(json.text("message").ifBlank { "EcoleDirecte a refusé la demande (code $code)." })
            }
        }
    }
}
