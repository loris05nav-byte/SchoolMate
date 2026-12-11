package com.moneole.hub.utils

import android.util.Base64
import androidx.core.text.HtmlCompat
import java.net.URLEncoder

/** Décode un contenu base64 (HTML EcoleDirecte) en texte lisible. */
fun decodeBase64Html(b64: String?): String {
    if (b64.isNullOrBlank()) return ""
    val bytes = try {
        Base64.decode(b64, Base64.DEFAULT)
    } catch (e: IllegalArgumentException) {
        return ""
    }
    return htmlToText(String(bytes, Charsets.UTF_8))
}

fun decodeBase64Text(b64: String?): String {
    if (b64.isNullOrBlank()) return ""
    return try {
        String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8).trim()
    } catch (e: IllegalArgumentException) {
        ""
    }
}

fun htmlToText(html: String): String =
    HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT)
        .toString()
        .replace(' ', ' ')
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()

/** Equivalent de encodeURIComponent en JavaScript (utilisé par le site EcoleDirecte). */
fun encodeUriComponent(s: String): String =
    URLEncoder.encode(s, "UTF-8")
        .replace("+", "%20")
        .replace("%21", "!")
        .replace("%27", "'")
        .replace("%28", "(")
        .replace("%29", ")")
        .replace("%7E", "~")

fun initialOf(name: String?): String =
    name?.trim()?.firstOrNull()?.uppercaseChar()?.toString() ?: "?"

fun String.normalizedForSearch(): String =
    java.text.Normalizer.normalize(lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")

fun matchesQuery(query: String, vararg fields: String?): Boolean {
    if (query.isBlank()) return true
    val q = query.normalizedForSearch().trim()
    return fields.any { it != null && it.normalizedForSearch().contains(q) }
}
