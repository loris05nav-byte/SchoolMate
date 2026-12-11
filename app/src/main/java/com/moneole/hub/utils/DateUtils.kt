package com.moneole.hub.utils

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

val FR: Locale = Locale.FRENCH

private val dayMonth = DateTimeFormatter.ofPattern("dd/MM", FR)
private val hourMin = DateTimeFormatter.ofPattern("HH:mm", FR)
private val longDay = DateTimeFormatter.ofPattern("EEEE d MMMM", FR)
private val shortDay = DateTimeFormatter.ofPattern("EEE d MMM", FR)
private val fullDate = DateTimeFormatter.ofPattern("d MMMM yyyy", FR)
private val iso = DateTimeFormatter.ofPattern("yyyy-MM-dd")

fun Long.toLocalDateTime(): LocalDateTime =
    LocalDateTime.ofInstant(Instant.ofEpochMilli(this), ZoneId.systemDefault())

/** "À l'instant", "Il y a 2 min", "Aujourd'hui à 14h32", "Le 10/12 à 08h05" */
fun syncLabel(ts: Long, now: Long = System.currentTimeMillis()): String {
    val diffMin = (now - ts) / 60_000
    val dt = ts.toLocalDateTime()
    return when {
        diffMin < 1 -> "À l'instant"
        diffMin < 60 -> "Il y a $diffMin min"
        dt.toLocalDate() == LocalDate.now() -> "Aujourd'hui à ${dt.hour}h${"%02d".format(dt.minute)}"
        else -> "Le ${dt.format(dayMonth)} à ${dt.hour}h${"%02d".format(dt.minute)}"
    }
}

fun offlineLabel(ts: Long): String {
    val dt = ts.toLocalDateTime()
    return "Mode hors ligne, dernières données du ${dt.format(dayMonth)} à ${dt.format(hourMin)}"
}

fun parseEdDate(s: String?): LocalDate? {
    if (s.isNullOrBlank() || s.length < 10) return null
    return try {
        LocalDate.parse(s.substring(0, 10), iso)
    } catch (e: Exception) {
        null
    }
}

fun parseEdDateTime(s: String?): LocalDateTime? {
    if (s.isNullOrBlank() || s.length < 16) return null
    return try {
        LocalDateTime.parse(s.substring(0, 16).replace(' ', 'T'))
    } catch (e: Exception) {
        null
    }
}

fun LocalDate.isoString(): String = format(iso)
fun LocalDate.longFr(): String = format(longDay).replaceFirstChar { it.titlecase(FR) }
fun LocalDate.shortFr(): String = format(shortDay).replaceFirstChar { it.titlecase(FR) }
fun LocalDate.fullFr(): String = format(fullDate)
fun LocalDate.dayMonth(): String = format(dayMonth)
fun LocalDateTime.hourMinute(): String = format(hourMin)

fun LocalDate.startOfWeek(): LocalDate = with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
fun LocalDate.endOfWeek(): LocalDate = with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))

/** Année scolaire au format EcoleDirecte : "2025-2026". */
fun currentSchoolYear(today: LocalDate = LocalDate.now()): String {
    val start = if (today.monthValue >= 8) today.year else today.year - 1
    return "$start-${start + 1}"
}

fun relativeDayLabel(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
    today -> "Aujourd'hui"
    today.plusDays(1) -> "Demain"
    today.minusDays(1) -> "Hier"
    else -> date.shortFr()
}
