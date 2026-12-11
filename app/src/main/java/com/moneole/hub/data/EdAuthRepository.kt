package com.moneole.hub.data

import com.moneole.hub.data.local.SecureStore
import com.moneole.hub.data.remote.EcoleDirecteApi
import com.moneole.hub.data.remote.MemoryCookieJar
import com.moneole.hub.data.remote.TokenHolder
import com.moneole.hub.data.remote.edBody
import com.moneole.hub.domain.SchoolSource
import com.moneole.hub.domain.UserProfile
import com.moneole.hub.utils.AppJson
import com.moneole.hub.utils.AppLog
import com.moneole.hub.utils.arr
import com.moneole.hub.utils.asObj
import com.moneole.hub.utils.decodeBase64Text
import com.moneole.hub.utils.encodeUriComponent
import com.moneole.hub.utils.int
import com.moneole.hub.utils.obj
import com.moneole.hub.utils.str
import com.moneole.hub.utils.text
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.ResponseBody
import retrofit2.Response
import java.io.IOException

data class DoubleAuthChoice(val label: String, val raw: String)

sealed interface LoginOutcome {
    data class Success(val profile: UserProfile) : LoginOutcome
    data class DoubleAuth(val question: String, val choices: List<DoubleAuthChoice>) : LoginOutcome
    data class Failure(val message: String) : LoginOutcome
}

/**
 * Connexion réelle à EcoleDirecte :
 * 1. GET login.awp?gtk=1 pour obtenir le cookie GTK (renvoyé ensuite en en-tête X-Gtk),
 * 2. POST login.awp avec identifiant / mot de passe,
 * 3. si code 250 : questionnaire de double authentification (doubleauth.awp), puis nouveau login avec "fa".
 */
class EdAuthRepository(
    private val api: EcoleDirecteApi,
    private val store: SecureStore,
    private val tokens: TokenHolder,
    private val cookies: MemoryCookieJar,
) {
    private data class Pending(
        val identifiant: String,
        val motDePasse: String,
        val remember: Boolean,
        var twoFaToken: String? = null,
    )

    private var pending: Pending? = null

    suspend fun login(identifiant: String, motDePasse: String, remember: Boolean): LoginOutcome {
        val p = Pending(identifiant.trim(), motDePasse, remember)
        pending = p
        return try {
            handleLoginResponse(p, doLogin(p, storedFa()))
        } catch (e: IOException) {
            AppLog.network("Impossible de joindre EcoleDirecte, vérifie ta connexion.", e)
            LoginOutcome.Failure("Impossible de joindre EcoleDirecte, vérifie ta connexion.")
        }
    }

    suspend fun submitDoubleAuth(choice: DoubleAuthChoice): LoginOutcome {
        val p = pending ?: return LoginOutcome.Failure("Session de connexion perdue, recommence.")
        return try {
            val resp = api.doubleAuth("post", p.twoFaToken, edBody(buildJsonObject { put("choix", choice.raw) }))
            resp.headers()["2FA-Token"]?.let { p.twoFaToken = it }
            val json = parse(resp)
            if (json.int("code") != 200) {
                return LoginOutcome.Failure(json.text("message").ifBlank { "Réponse incorrecte, réessaie." })
            }
            val data = json.obj("data")
            val cn = data?.str("cn")
            val cv = data?.str("cv")
            if (cn.isNullOrBlank() || cv.isNullOrBlank()) {
                return LoginOutcome.Failure("Réponse incorrecte, réessaie.")
            }
            val fa = buildJsonArray { add(buildJsonObject { put("cn", cn); put("cv", cv) }) }
            store.doubleAuthFa = fa.toString()
            handleLoginResponse(p, doLogin(p, fa))
        } catch (e: IOException) {
            AppLog.network("Impossible de joindre EcoleDirecte, vérifie ta connexion.", e)
            LoginOutcome.Failure("Impossible de joindre EcoleDirecte, vérifie ta connexion.")
        }
    }

    /** Renouvelle la session avec les identifiants mémorisés. Ne déclenche jamais de QCM. */
    suspend fun silentRelogin(): Boolean {
        val (id, pwd) = store.credentials() ?: return false
        val p = Pending(id, pwd, remember = true)
        return try {
            val outcome = handleLoginResponse(p, doLogin(p, storedFa()), allowDoubleAuth = false)
            outcome is LoginOutcome.Success
        } catch (e: IOException) {
            AppLog.network("Renouvellement de session impossible (réseau)", e)
            false
        }
    }

    fun logout() {
        pending = null
        tokens.clear()
        cookies.clear()
    }

    private fun storedFa(): JsonArray? =
        store.doubleAuthFa?.let { runCatching { AppJson.parseToJsonElement(it) as? JsonArray }.getOrNull() }

    /**
     * Login avec jeton GTK. Si EcoleDirecte répond « token invalide » (520/525), c'est en général
     * que le jeton GTK n'a pas été accepté : on en redemande un et on retente une fois.
     */
    private suspend fun doLogin(p: Pending, fa: JsonArray?): Pair<JsonObject, Response<ResponseBody>> {
        val first = loginOnce(p, fa)
        val code = first.first.int("code")
        if (code != 520 && code != 525) return first
        AppLog.network("Login EcoleDirecte refusé (code $code), nouvel essai avec un nouveau jeton GTK")
        return loginOnce(p, fa)
    }

    private suspend fun loginOnce(p: Pending, fa: JsonArray?): Pair<JsonObject, Response<ResponseBody>> {
        cookies.clear()
        tokens.clear()
        val gtk = fetchGtk()
        AppLog.debug("Jeton GTK ${if (gtk.isNullOrBlank()) "absent" else "reçu"}")
        val payload = buildJsonObject {
            put("identifiant", encodeUriComponent(p.identifiant))
            put("motdepasse", encodeUriComponent(p.motDePasse))
            put("isReLogin", false)
            put("uuid", store.deviceUuid)
            if (fa != null && fa.isNotEmpty()) put("fa", fa)
        }
        val resp = api.login(gtk, p.twoFaToken, edBody(payload))
        resp.headers()["2FA-Token"]?.takeIf { it.isNotBlank() }?.let { p.twoFaToken = it }
        return parse(resp) to resp
    }

    /** GET login.awp?gtk=1 : le jeton est renvoyé dans le cookie GTK (lu dans le cookie jar ou l'en-tête Set-Cookie). */
    private suspend fun fetchGtk(): String? {
        val resp = api.gtk()
        val fromHeader = resp.headers().values("Set-Cookie")
            .map { it.substringBefore(';').trim() }
            .firstOrNull { it.substringBefore('=').trim().equals("GTK", ignoreCase = true) }
            ?.substringAfter('=')
        resp.body()?.close()
        return cookies.value("GTK")?.takeIf { it.isNotBlank() } ?: fromHeader?.takeIf { it.isNotBlank() }
    }

    private suspend fun handleLoginResponse(
        p: Pending,
        result: Pair<JsonObject, Response<ResponseBody>>,
        allowDoubleAuth: Boolean = true,
    ): LoginOutcome {
        val (json, resp) = result
        val code = json.int("code")
        val token = json.str("token")?.takeIf { it.isNotBlank() } ?: resp.headers()["X-Token"]
        return when (code) {
            200 -> {
                tokens.update(token)
                val profile = parseProfile(json.obj("data"))
                    ?: return LoginOutcome.Failure("Compte EcoleDirecte sans élève associé.")
                store.saveProfile(profile)
                store.lastIdentifiant = p.identifiant
                if (p.remember) store.saveCredentials(p.identifiant, p.motDePasse) else store.clearCredentials()
                pending = null
                LoginOutcome.Success(profile)
            }
            250 -> {
                if (!allowDoubleAuth) return LoginOutcome.Failure("Double authentification requise.")
                tokens.update(token)
                requestDoubleAuthQuestion(p)
            }
            505 -> LoginOutcome.Failure("Identifiant ou mot de passe invalide.")
            516 -> LoginOutcome.Failure("Compte non activé : connecte-toi une première fois sur le site EcoleDirecte.")
            null -> LoginOutcome.Failure("Réponse inattendue d'EcoleDirecte (HTTP ${resp.code()}).")
            else -> LoginOutcome.Failure(
                json.text("message").ifBlank { "Connexion refusée par EcoleDirecte" }.trimEnd(' ', '!', '.') + " (code $code).",
            )
        }
    }

    private suspend fun requestDoubleAuthQuestion(p: Pending): LoginOutcome {
        // Le jeton de double authentification peut n'arriver que dans l'en-tête 2FA-Token :
        // il sert alors aussi de X-Token pour le questionnaire.
        if (tokens.token.isNullOrBlank()) tokens.update(p.twoFaToken)
        val resp = api.doubleAuth("get", p.twoFaToken, edBody())
        resp.headers()["2FA-Token"]?.let { p.twoFaToken = it }
        resp.headers()["X-Token"]?.let { tokens.update(it) }
        val json = parse(resp)
        if (json.int("code") != 200) {
            return LoginOutcome.Failure(json.text("message").ifBlank { "Double authentification indisponible." })
        }
        val data = json.obj("data") ?: return LoginOutcome.Failure("Double authentification indisponible.")
        val question = decodeBase64Text(data.str("question"))
        val choices = data.arr("propositions").mapNotNull { el ->
            val raw = (el as? JsonPrimitive)?.content ?: return@mapNotNull null
            DoubleAuthChoice(decodeBase64Text(raw), raw)
        }
        if (choices.isEmpty()) return LoginOutcome.Failure("Double authentification indisponible.")
        return LoginOutcome.DoubleAuth(question, choices)
    }

    private fun parse(resp: Response<ResponseBody>): JsonObject {
        val raw = resp.body()?.string() ?: resp.errorBody()?.string().orEmpty()
        return runCatching { AppJson.parseToJsonElement(raw).asObj() }.getOrNull() ?: JsonObject(emptyMap())
    }

    private fun parseProfile(data: JsonObject?): UserProfile? {
        val account = data?.arr("accounts")?.firstOrNull()?.asObj() ?: return null
        val profile = account.obj("profile")
        return if (account.str("typeCompte") == "E") {
            UserProfile(
                source = SchoolSource.ECOLEDIRECTE,
                studentId = account.int("id") ?: return null,
                firstName = account.text("prenom"),
                lastName = account.text("nom"),
                className = profile?.obj("classe")?.text("libelle").orEmpty(),
                school = account.text("nomEtablissement"),
                photoUrl = photo(profile?.str("photo")),
            )
        } else {
            // Compte parent : on affiche le premier élève rattaché.
            val child = profile?.arr("eleves")?.firstOrNull()?.asObj() ?: return null
            UserProfile(
                source = SchoolSource.ECOLEDIRECTE,
                studentId = child.int("id") ?: return null,
                firstName = child.text("prenom"),
                lastName = child.text("nom"),
                className = child.obj("classe")?.text("libelle").orEmpty(),
                school = child.text("nomEtablissement").ifBlank { account.text("nomEtablissement") },
                photoUrl = photo(child.str("photo")),
            )
        }
    }

    private fun photo(url: String?): String? = when {
        url.isNullOrBlank() -> null
        url.startsWith("//") -> "https:$url"
        else -> url
    }
}
