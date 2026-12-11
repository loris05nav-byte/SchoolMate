package com.moneole.hub.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.moneole.hub.domain.UserProfile
import com.moneole.hub.utils.AppJson
import com.moneole.hub.utils.AppLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * Stockage chiffré (EncryptedSharedPreferences, clé AES-256 dans l'Android Keystore)
 * du token, de la session, des identifiants mémorisés et des préférences.
 * Aucun identifiant ni token n'est jamais écrit en dur dans le code.
 */
class SecureStore(context: Context) {

    private val prefs: SharedPreferences = open(context.applicationContext)

    private fun open(ctx: Context): SharedPreferences = try {
        build(ctx)
    } catch (e: Exception) {
        // Keystore corrompu (restauration, changement d'appareil…) : on repart de zéro.
        AppLog.error("Stockage chiffré illisible, réinitialisation", e)
        ctx.deleteSharedPreferences(FILE)
        build(ctx)
    }

    private fun build(ctx: Context): SharedPreferences {
        val key = MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        return EncryptedSharedPreferences.create(
            ctx,
            FILE,
            key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    /* ----- Session ----- */

    var token: String?
        get() = prefs.getString(K_TOKEN, null)
        set(value) = prefs.edit { if (value == null) remove(K_TOKEN) else putString(K_TOKEN, value) }

    val deviceUuid: String
        get() = prefs.getString(K_UUID, null) ?: UUID.randomUUID().toString().also {
            prefs.edit { putString(K_UUID, it) }
        }

    private val _profile = MutableStateFlow(readProfile())
    val profileFlow: StateFlow<UserProfile?> = _profile.asStateFlow()
    val profile: UserProfile? get() = _profile.value

    private fun readProfile(): UserProfile? = prefs.getString(K_PROFILE, null)?.let {
        runCatching { AppJson.decodeFromString(UserProfile.serializer(), it) }.getOrNull()
    }

    fun saveProfile(profile: UserProfile) {
        prefs.edit { putString(K_PROFILE, AppJson.encodeToString(UserProfile.serializer(), profile)) }
        _profile.value = profile
    }

    /** Identifiants mémorisés (option « Rester connecté ») pour renouveler la session expirée. */
    fun saveCredentials(identifiant: String, motDePasse: String) = prefs.edit {
        putString(K_LOGIN, identifiant)
        putString(K_PASSWORD, motDePasse)
    }

    fun credentials(): Pair<String, String>? {
        val l = prefs.getString(K_LOGIN, null) ?: return null
        val p = prefs.getString(K_PASSWORD, null) ?: return null
        return l to p
    }

    fun clearCredentials() = prefs.edit { remove(K_LOGIN); remove(K_PASSWORD) }

    /** Jeton de double authentification EcoleDirecte (cn/cv), évite de refaire le QCM. */
    var doubleAuthFa: String?
        get() = prefs.getString(K_FA, null)
        set(value) = prefs.edit { if (value == null) remove(K_FA) else putString(K_FA, value) }

    var lastIdentifiant: String?
        get() = prefs.getString(K_LAST_LOGIN, null)
        set(value) = prefs.edit { if (value == null) remove(K_LAST_LOGIN) else putString(K_LAST_LOGIN, value) }

    var pronoteUrl: String?
        get() = prefs.getString(K_PRONOTE_URL, null)
        set(value) = prefs.edit { if (value == null) remove(K_PRONOTE_URL) else putString(K_PRONOTE_URL, value) }

    var pronoteUser: String?
        get() = prefs.getString(K_PRONOTE_USER, null)
        set(value) = prefs.edit { if (value == null) remove(K_PRONOTE_USER) else putString(K_PRONOTE_USER, value) }

    /** Efface token, session, identifiants et double authentification. Les préférences sont conservées. */
    fun clearSession() {
        prefs.edit {
            remove(K_TOKEN); remove(K_PROFILE); remove(K_LOGIN); remove(K_PASSWORD); remove(K_FA)
        }
        _profile.value = null
    }

    /* ----- Préférences ----- */

    private val _darkMode = MutableStateFlow(prefs.getBoolean(K_DARK, false))
    val darkMode: StateFlow<Boolean> = _darkMode.asStateFlow()
    fun setDarkMode(enabled: Boolean) {
        prefs.edit { putBoolean(K_DARK, enabled) }
        _darkMode.value = enabled
    }

    private val _pronoteEnabled = MutableStateFlow(prefs.getBoolean(K_PRONOTE_ENABLED, true))
    val pronoteEnabled: StateFlow<Boolean> = _pronoteEnabled.asStateFlow()
    fun setPronoteEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(K_PRONOTE_ENABLED, enabled) }
        _pronoteEnabled.value = enabled
    }

    private companion object {
        const val FILE = "monecole_secure"
        const val K_TOKEN = "ed_token"
        const val K_UUID = "device_uuid"
        const val K_PROFILE = "profile"
        const val K_LOGIN = "login"
        const val K_PASSWORD = "password"
        const val K_FA = "ed_fa"
        const val K_LAST_LOGIN = "last_login"
        const val K_PRONOTE_URL = "pronote_url"
        const val K_PRONOTE_USER = "pronote_user"
        const val K_DARK = "dark_mode"
        const val K_PRONOTE_ENABLED = "pronote_enabled"
    }
}
