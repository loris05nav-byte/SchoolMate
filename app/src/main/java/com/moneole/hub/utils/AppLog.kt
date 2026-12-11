package com.moneole.hub.utils

import android.util.Log
import com.moneole.hub.BuildConfig

/**
 * Journalisation lisible. Ne reçoit jamais de mot de passe, de token ni de corps de requête.
 */
object AppLog {
    private const val TAG = "MonEcoleHub"

    fun network(message: String, error: Throwable? = null) {
        Log.w(TAG, "$message${error?.let { " (${it.javaClass.simpleName})" } ?: ""}")
    }

    fun debug(message: String) {
        if (BuildConfig.DEBUG) Log.d(TAG, message)
    }

    fun error(message: String, error: Throwable? = null) {
        Log.e(TAG, "$message${error?.let { " (${it.javaClass.simpleName}: ${it.message})" } ?: ""}")
    }
}
