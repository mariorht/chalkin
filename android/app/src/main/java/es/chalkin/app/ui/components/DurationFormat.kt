package es.chalkin.app.ui.components

/**
 * Compact timer used while a session is active:
 * 45 min, 1:05 h, 2:00 h.
 */
fun formatElapsedTimer(seconds: Long): String {
    val totalMinutes = (seconds / 60).coerceAtLeast(0)
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) {
        "${hours}:${minutes.toString().padStart(2, '0')} h"
    } else {
        "$minutes min"
    }
}

/**
 * Human duration for details and lists:
 * 45 minutos, 1 hora, 2 horas, 2 h 15 min.
 */
fun formatDurationMinutes(totalMinutes: Long): String {
    val minutes = totalMinutes.coerceAtLeast(0)
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours <= 0L -> if (rest == 1L) "1 minuto" else "$rest minutos"
        rest == 0L -> if (hours == 1L) "1 hora" else "$hours horas"
        else -> "${hours} h ${rest} min"
    }
}

fun formatDurationSince(startMs: Long, endMs: Long): String =
    formatDurationMinutes(((endMs - startMs) / 60_000).coerceAtLeast(0))

/**
 * Short duration for feed cards: 45 min, 1 h, 2 h 15 min.
 */
fun formatCompactDurationMinutes(totalMinutes: Long): String {
    val minutes = totalMinutes.coerceAtLeast(0)
    val hours = minutes / 60
    val rest = minutes % 60
    return if (hours > 0) {
        if (rest == 0L) "$hours h" else "$hours h $rest min"
    } else {
        "$minutes min"
    }
}
