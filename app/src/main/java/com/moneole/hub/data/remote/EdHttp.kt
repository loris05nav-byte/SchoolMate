package com.moneole.hub.data.remote

import com.moneole.hub.data.local.SecureStore
import com.moneole.hub.utils.AppLog
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.Retrofit
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** Token courant, en mémoire et persisté chiffré. EcoleDirecte peut le renouveler à chaque réponse. */
class TokenHolder(private val store: SecureStore) {
    @Volatile
    var token: String? = store.token
        private set

    fun update(newToken: String?) {
        if (newToken.isNullOrBlank() || newToken == token) return
        token = newToken
        store.token = newToken
    }

    fun clear() {
        token = null
        store.token = null
    }
}

/** Cookies en mémoire (nécessaires pour le cookie GTK du login EcoleDirecte, et pour Pronote). */
class MemoryCookieJar : CookieJar {
    private val cookies = ConcurrentHashMap<String, Cookie>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        cookies.forEach { this.cookies["${it.domain}|${it.path}|${it.name}"] = it }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        cookies.entries.removeAll { it.value.expiresAt < now }
        return cookies.values.filter { it.matches(url) }
    }

    fun value(name: String): String? = cookies.values.firstOrNull { it.name.equals(name, ignoreCase = true) }?.value

    fun clear() = cookies.clear()
}

/**
 * Ajoute les en-têtes attendus par EcoleDirecte (User-Agent, X-Token) et récupère
 * le token renouvelé renvoyé dans l'en-tête de réponse X-Token.
 * Ne journalise ni corps de requête ni mot de passe.
 */
class EdInterceptor(private val tokens: TokenHolder) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val isLogin = original.url.encodedPath.endsWith("/login.awp")
        val builder = original.newBuilder()
            .header("User-Agent", EdConfig.USER_AGENT)
            .header("Accept", "application/json, text/plain, */*")
            .header("Origin", "https://www.ecoledirecte.com")
            .header("Referer", "https://www.ecoledirecte.com/")
        val token = tokens.token
        if (!isLogin && !token.isNullOrBlank() && original.header("X-Token") == null) {
            builder.header("X-Token", token)
        }
        val response = chain.proceed(builder.build())
        response.header("X-Token")?.let { tokens.update(it) }
        AppLog.debug("ED ${original.method} ${original.url.encodedPath} -> HTTP ${response.code}")
        return response
    }
}

object EdHttp {
    fun client(tokens: TokenHolder, cookies: MemoryCookieJar): OkHttpClient =
        OkHttpClient.Builder()
            .cookieJar(cookies)
            .addInterceptor(EdInterceptor(tokens))
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

    fun api(client: OkHttpClient): EcoleDirecteApi =
        Retrofit.Builder()
            .baseUrl(EdConfig.BASE_URL)
            .client(client)
            .build()
            .create(EcoleDirecteApi::class.java)
}
