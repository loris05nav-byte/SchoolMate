package com.moneole.hub.domain

/** Donnée accompagnée de sa date de synchronisation et de sa provenance (réseau ou cache). */
data class Synced<T>(val data: T, val syncedAt: Long, val offline: Boolean)

sealed class AppError(message: String) : Exception(message) {
    class Network(cause: Throwable? = null) :
        AppError("Impossible de joindre EcoleDirecte, vérifie ta connexion.") {
        init { cause?.let { initCause(it) } }
    }
    class SessionExpired : AppError("Session expirée, reconnecte-toi.")
    class Api(message: String) : AppError(message)
    class Unsupported(message: String) : AppError(message)
}

fun Throwable.userMessage(): String = when (this) {
    is AppError -> message ?: "Erreur inconnue"
    else -> "Une erreur inattendue est survenue."
}
