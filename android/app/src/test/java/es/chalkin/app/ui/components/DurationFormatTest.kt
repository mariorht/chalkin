package es.chalkin.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class DurationFormatTest {
    @Test
    fun `elapsed timer uses hours when needed`() {
        assertEquals("20 min", formatElapsedTimer(20 * 60L))
        assertEquals("1:05 h", formatElapsedTimer(65 * 60L))
        assertEquals("2:00 h", formatElapsedTimer(120 * 60L))
    }

    @Test
    fun `human duration uses hours and minutes`() {
        assertEquals("45 minutos", formatDurationMinutes(45))
        assertEquals("1 minuto", formatDurationMinutes(1))
        assertEquals("1 hora", formatDurationMinutes(60))
        assertEquals("2 horas", formatDurationMinutes(120))
        assertEquals("2 h 15 min", formatDurationMinutes(135))
    }

    @Test
    fun `compact duration for lists`() {
        assertEquals("45 min", formatCompactDurationMinutes(45))
        assertEquals("1 h", formatCompactDurationMinutes(60))
        assertEquals("2 h", formatCompactDurationMinutes(120))
        assertEquals("2 h 15 min", formatCompactDurationMinutes(135))
    }
}
