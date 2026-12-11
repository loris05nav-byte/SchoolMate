package com.moneole.hub.data.remote.pronote

import com.moneole.hub.data.remote.MemoryCookieJar
import com.moneole.hub.domain.SchoolSource
import com.moneole.hub.domain.UserProfile
import com.moneole.hub.utils.AppJson
import com.moneole.hub.utils.AppLog
import com.moneole.hub.utils.asObj
import com.moneole.hub.utils.obj
import com.moneole.hub.utils.str
import com.moneole.hub.utils.text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.crypto.BadPaddingException

class PronoteException(message: String) : Exception(message)

/**
 * Connexion réelle à un serveur Pronote (connexion directe « eleve.html », sans ENT) :
 * 1. récupération de la page d'accueil et extraction de la session (fonction Start(...)),
 * 2. FonctionParametres avec l'IV AES (Uuid),
 * 3. Identification -> challenge, résolu avec SHA256(alea + mot de passe),
 * 4. Authentification -> clé de session, puis ParametresUtilisateur (nom, classe).
 * Le mot de passe n'est envoyé qu'au serveur Pronote, jamais en clair, et n'est jamais journalisé.
 */
class PronoteClient {

    private val cookies = MemoryCookieJar()
    private val http = OkHttpClient.Builder()
        .cookieJar(cookies)
        .followRedirects(true)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private class Session(
        val root: String,
        val h: String,
        val a: Int,
        val encrypt: Boolean,
        val compress: Boolean,
        val crypto: PronoteCrypto = PronoteCrypto(),
        var requestNumber: Int = 1,
    )

    suspend fun login(url: String, username: String, password: String): UserProfile = withContext(Dispatchers.IO) {
        cookies.clear()
        try {
            val session = openSession(normalizeRoot(url))
            authenticate(session, username.trim(), password)
            userProfile(session, username)
        } catch (e: IOException) {
            AppLog.network("Impossible de joindre le serveur Pronote, vérifie ta connexion et l'URL.", e)
            throw PronoteException("Impossible de joindre le serveur Pronote, vérifie ta connexion et l'URL.")
        }
    }

    /** "https://xxx.index-education.net/pronote/eleve.html?..." -> "https://xxx.index-education.net/pronote" */
    fun normalizeRoot(input: String): String {
        var u = input.trim()
        if (u.isBlank()) throw PronoteException("Indique l'URL de ton Pronote.")
        if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://$u"
        u = u.substringBefore('?').substringBefore('#')
        u = u.replace(Regex("/[^/]*\\.html$"), "")
        u = u.trimEnd('/')
        if (u.toHttpUrlOrNull() == null) throw PronoteException("URL Pronote invalide.")
        if (u.startsWith("http://")) throw PronoteException("Seules les adresses https sont acceptées.")
        return u
    }

    private fun openSession(root: String): Session {
        val req = Request.Builder()
            .url("$root/eleve.html?login=true")
            .header("User-Agent", USER_AGENT)
            .build()
        val (html, finalUrl) = http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw PronoteException("Le serveur Pronote a répondu HTTP ${r.code}. Vérifie l'URL.")
            r.body?.string().orEmpty() to r.request.url.toString()
        }
        val attrs = parseStart(html)
            ?: if (!finalUrl.startsWith(root)) {
                throw PronoteException("Cette adresse redirige vers un ENT. La connexion Pronote via ENT n'est pas encore prise en charge : utilise l'URL directe …/pronote/eleve.html si ton établissement l'autorise.")
            } else {
                throw PronoteException("Page Pronote non reconnue. Vérifie l'URL (elle se termine en général par /pronote/).")
            }
        val h = attrs["h"] ?: throw PronoteException("Session Pronote introuvable.")
        val a = attrs["a"]?.toIntOrNull() ?: 3
        val session = Session(
            root = root,
            h = h,
            a = a,
            encrypt = attrs["sCrA"] != "true",
            compress = attrs["sCoA"] != "true",
        )
        val uuid = if (attrs.containsKey("http") && attrs["MR"] != null && attrs["ER"] != null) {
            Base64.getEncoder().encodeToString(
                PronoteCrypto.rsaEncrypt(session.crypto.ivTemp, attrs["MR"]!!, attrs["ER"]!!),
            )
        } else {
            Base64.getEncoder().encodeToString(session.crypto.ivTemp)
        }
        post(session, "FonctionParametres", buildJsonObject {
            put("Uuid", uuid)
            put("identifiantNav", JsonNull)
        }, afterSend = { session.crypto.useTempIv() })
        return session
    }

    private fun authenticate(s: Session, username: String, password: String) {
        val ident = post(s, "Identification", buildJsonObject {
            put("genreConnexion", 0)
            put("genreEspace", s.a)
            put("identifiant", username)
            put("pourENT", false)
            put("enConnexionAuto", false)
            put("demandeConnexionAuto", false)
            put("demandeConnexionAppliMobile", false)
            put("demandeConnexionAppliMobileJeton", false)
            put("uuidAppliMobile", "")
            put("loginTokenSAV", "")
        })
        val donnees = ident.obj("donnees") ?: throw PronoteException("Réponse Pronote inattendue (identification).")
        val challenge = donnees.str("challenge") ?: throw PronoteException("Identifiant Pronote inconnu.")
        val alea = donnees.str("alea").orEmpty()
        val u = if (truthy(donnees.str("modeCompLog"))) username.lowercase() else username
        val p = if (truthy(donnees.str("modeCompMdp"))) password.lowercase() else password
        val authKey = PronoteCrypto.md5((u + PronoteCrypto.sha256Hex(alea + p)).toByteArray(Charsets.UTF_8))

        val solved = try {
            val dec = String(s.crypto.decrypt(challenge.hexToBytes(), key = authKey), Charsets.UTF_8)
            val noAlea = dec.filterIndexed { i, _ -> i % 2 == 0 }
            s.crypto.encrypt(noAlea.toByteArray(Charsets.UTF_8), key = authKey).toHex()
        } catch (e: BadPaddingException) {
            throw PronoteException("Identifiant ou mot de passe Pronote incorrect.")
        } catch (e: IllegalArgumentException) {
            throw PronoteException("Identifiant ou mot de passe Pronote incorrect.")
        }

        val auth = post(s, "Authentification", buildJsonObject {
            put("connexion", 0)
            put("challenge", solved)
            put("espace", s.a)
        })
        val cle = auth.obj("donnees")?.str("cle")
            ?: throw PronoteException("Identifiant ou mot de passe Pronote incorrect.")
        val keyText = String(s.crypto.decrypt(cle.hexToBytes(), key = authKey), Charsets.UTF_8)
        val keyBytes = keyText.split(',').mapNotNull { it.trim().toIntOrNull()?.toByte() }.toByteArray()
        s.crypto.key = PronoteCrypto.md5(keyBytes)
    }

    private fun userProfile(s: Session, username: String): UserProfile {
        val res = runCatching { post(s, "ParametresUtilisateur", JsonObject(emptyMap())) }.getOrNull()
        val ressource = res?.obj("donnees")?.obj("ressource")
        val fullName = ressource?.text("L").orEmpty().ifBlank { username }
        val parts = fullName.split(' ', limit = 2)
        return UserProfile(
            source = SchoolSource.PRONOTE,
            studentId = ressource?.str("N")?.hashCode() ?: 0,
            firstName = parts.getOrElse(1) { "" }.ifBlank { parts[0] },
            lastName = if (parts.size > 1) parts[0] else "",
            className = ressource?.obj("classeDEleve")?.text("L").orEmpty(),
            school = ressource?.obj("Etablissement")?.obj("V")?.text("L").orEmpty(),
        )
    }

    private fun post(
        s: Session,
        name: String,
        donnees: JsonObject,
        afterSend: (() -> Unit)? = null,
    ): JsonObject {
        val payload = buildJsonObject { put("donnees", donnees) }
        var bytes: ByteArray? = null
        var dataSec: JsonElement = payload
        if (s.compress) {
            bytes = PronoteCrypto.deflateRaw(payload.toString().toByteArray(Charsets.UTF_8))
            dataSec = JsonPrimitive(bytes.toHex().uppercase())
        }
        if (s.encrypt) {
            val src = bytes ?: payload.toString().toByteArray(Charsets.UTF_8)
            dataSec = JsonPrimitive(s.crypto.encrypt(src).toHex().uppercase())
        }
        val numero = s.crypto.encrypt(s.requestNumber.toString().toByteArray(Charsets.UTF_8)).toHex()
        val body = buildJsonObject {
            put("session", s.h.toLongOrNull()?.let { JsonPrimitive(it) } ?: JsonPrimitive(s.h))
            put("numeroOrdre", numero)
            put("nom", name)
            put("donneesSec", dataSec)
        }
        val req = Request.Builder()
            .url("${s.root}/appelfonction/${s.a}/${s.h}/$numero")
            .header("User-Agent", USER_AGENT)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        val raw = http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw PronoteException("Pronote a répondu HTTP ${r.code} ($name).")
            r.body?.string().orEmpty()
        }
        s.requestNumber += 2
        afterSend?.invoke()

        val json = runCatching { AppJson.parseToJsonElement(raw).asObj() }.getOrNull()
            ?: throw PronoteException("Réponse Pronote illisible ($name).")
        json["Erreur"]?.let { err ->
            val title = (err as? JsonObject)?.text("Titre").orEmpty()
            throw PronoteException(title.ifBlank { "Pronote a refusé la demande ($name)." })
        }
        return when (val sec = json["donneesSec"]) {
            is JsonObject -> sec
            is JsonPrimitive -> decodeSec(s, sec.content)
            else -> JsonObject(emptyMap())
        }
    }

    private fun decodeSec(s: Session, hex: String): JsonObject {
        var b = hex.hexToBytes()
        if (s.encrypt) b = s.crypto.decrypt(b)
        if (s.compress) b = PronoteCrypto.inflateRaw(b)
        var text = String(b, Charsets.UTF_8).trim()
        if (!text.startsWith("{") && text.matches(Regex("^[0-9a-fA-F]+$")) && text.length % 2 == 0) {
            text = String(text.hexToBytes(), Charsets.UTF_8)
        }
        return AppJson.parseToJsonElement(text).asObj() ?: JsonObject(emptyMap())
    }

    /** Extrait les paramètres de `Start ({h:'123',a:3,MR:'…',ER:'…',sCrA:true,…})`. */
    private fun parseStart(html: String): Map<String, String>? {
        val m = Regex("Start\\s*\\(\\s*\\{(.*?)\\}\\s*\\)", RegexOption.DOT_MATCHES_ALL).find(html) ?: return null
        val out = HashMap<String, String>()
        Regex("(\\w+)\\s*:\\s*('([^']*)'|\"([^\"]*)\"|[^,}\\s]+)").findAll(m.groupValues[1]).forEach { kv ->
            val key = kv.groupValues[1]
            val value = kv.groupValues[3].ifEmpty { kv.groupValues[4] }.ifEmpty { kv.groupValues[2].trim('\'', '"') }
            out[key] = value
        }
        return out.takeIf { it.containsKey("h") }
    }

    private fun truthy(v: String?) = v == "true" || v == "1"

    private companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }
}
