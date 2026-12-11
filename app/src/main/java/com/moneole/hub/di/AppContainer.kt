package com.moneole.hub.di

import android.content.Context
import com.moneole.hub.data.EdAuthRepository
import com.moneole.hub.data.EdRepository
import com.moneole.hub.data.EdSession
import com.moneole.hub.data.local.AppDatabase
import com.moneole.hub.data.local.SecureStore
import com.moneole.hub.data.remote.EdHttp
import com.moneole.hub.data.remote.MemoryCookieJar
import com.moneole.hub.data.remote.TokenHolder
import com.moneole.hub.data.remote.pronote.PronoteClient

/** Injection de dépendances manuelle : une seule instance de chaque service pour toute l'app. */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val store = SecureStore(appContext)
    private val database = AppDatabase.create(appContext)
    private val tokens = TokenHolder(store)
    private val cookies = MemoryCookieJar()
    private val api = EdHttp.api(EdHttp.client(tokens, cookies))

    val auth = EdAuthRepository(api, store, tokens, cookies)
    val session = EdSession(store, tokens, auth)
    val repository = EdRepository(api, session, database.cacheDao())
    val pronote = PronoteClient()

    suspend fun logout() {
        auth.logout()
        repository.clearCache()
        store.clearSession()
        appContext.cacheDir.resolve("attachments").deleteRecursively()
    }
}
