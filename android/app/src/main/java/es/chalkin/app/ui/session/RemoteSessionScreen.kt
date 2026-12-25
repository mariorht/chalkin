package es.chalkin.app.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.data.remote.AscentDetailDto
import es.chalkin.app.data.remote.GradeDto
import es.chalkin.app.data.remote.SessionDetailDto
import es.chalkin.app.ui.components.Hairline
import es.chalkin.app.ui.components.SectionHeader
import es.chalkin.app.ui.components.formatDurationMinutes
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import es.chalkin.app.ui.theme.ChalkinSuccess
import es.chalkin.app.ui.theme.ChalkinTeal
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun RemoteSessionScreen(
    onBack: () -> Unit,
    viewModel: RemoteSessionViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
            }
            Text(
                "Sesión",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }

        if (state.loading) {
            Text("Cargando…", color = ChalkinMuted, modifier = Modifier.padding(vertical = 24.dp))
            return@Column
        }
        val session = state.session
        if (session == null) {
            Text(
                state.error ?: "No se pudo cargar la sesión.",
                color = ChalkinMuted,
                modifier = Modifier.padding(vertical = 24.dp),
            )
            return@Column
        }

        Spacer(Modifier.height(8.dp))
        Surface(
            color = if (session.endedAt == null) ChalkinSuccess else ChalkinSuccess,
            shape = CircleShape,
        ) {
            Text(
                if (session.endedAt == null) "En curso" else "✓ Completada",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            session.title?.takeIf { it.isNotBlank() } ?: session.gymName ?: "Sesión",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
        )
        session.subtitle?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(4.dp))
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkinMuted,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.Place,
                contentDescription = null,
                tint = ChalkinMuted,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                (session.gymName ?: "Entrenamiento en casa") + " · " + formatDate(session.date),
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkinMuted,
            )
        }
        durationLabel(session)?.let {
            Text(
                "Duración: $it",
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkinMuted,
            )
        }
        session.notes?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(6.dp))
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
            )
        }
        Spacer(Modifier.height(14.dp))
        Hairline()
        Spacer(Modifier.height(16.dp))

        val maxGrade = session.ascents
            .filter { it.status != "project" }
            .mapNotNull { ascent -> state.grades.firstOrNull { it.id == ascent.gradeId } }
            .maxByOrNull { it.relativeDifficulty }
            ?.label ?: "—"
        val sends = session.ascents.count { it.status == "send" || it.status == "flash" }
        val flashes = session.ascents.count { it.status == "flash" }
        Row(Modifier.fillMaxWidth()) {
            RemoteStat(session.ascents.size.toString(), "Bloques", Modifier.weight(1f))
            RemoteStat(flashes.toString(), "Flashes", Modifier.weight(1f))
            RemoteStat(sends.toString(), "Encadenados", Modifier.weight(1f))
            RemoteStat(maxGrade, "Máx grado", Modifier.weight(1f))
        }
        Spacer(Modifier.height(22.dp))

        SectionHeader("Resumen por grado")
        Spacer(Modifier.height(10.dp))
        val grouped = session.ascents
            .groupBy { it.gradeId }
            .map { (gradeId, ascents) ->
                val grade = state.grades.firstOrNull { it.id == gradeId }
                Triple(grade, ascents.size, ascents.count { it.status == "flash" })
            }
            .sortedBy { it.first?.relativeDifficulty ?: 0.0 }
        if (grouped.isEmpty()) {
            Text("Sin bloques todavía.", color = ChalkinMuted)
        } else {
            grouped.forEach { (grade, count, flashesCount) ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GradeChip(grade)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "$count bloque${if (count == 1) "" else "s"}" +
                            if (flashesCount > 0) " · $flashesCount flash" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = ChalkinMuted,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = ChalkinSuccess,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Hairline()
            }
        }

        Spacer(Modifier.height(20.dp))
        SectionHeader("Bloques registrados")
        Spacer(Modifier.height(10.dp))
        if (session.ascents.isEmpty()) {
            Text("Sin bloques todavía.", color = ChalkinMuted)
        } else {
            session.ascents.forEach { ascent ->
                BlockRowRemote(ascent, state.grades.firstOrNull { it.id == ascent.gradeId })
            }
        }

        if (session.exercises.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            SectionHeader("Entrenamiento complementario")
            Spacer(Modifier.height(8.dp))
            session.exercises.forEach { exercise ->
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(
                        exercise.exerciseType.replaceFirstChar { it.uppercase() },
                        fontWeight = FontWeight.SemiBold,
                    )
                    val detail = listOfNotNull(
                        exercise.sets?.let { "$it series" },
                        exercise.reps?.takeIf { it.isNotBlank() }?.let { "$it reps" },
                        exercise.weight?.let { "$it kg" },
                        exercise.protocol?.takeIf { it.isNotBlank() },
                        exercise.edgeDepthMm?.let { "canto $it mm" },
                        exercise.hand?.let {
                            when (it) { "left" -> "izq."; "right" -> "der."; else -> "ambas" }
                        },
                        exercise.grip?.let { gripLabel(it) },
                        exercise.addedWeightKg?.let { "+$it kg" },
                        exercise.notes?.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                    if (detail.isNotBlank()) {
                        Text(
                            detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = ChalkinMuted,
                        )
                    }
                    if (exercise.senseReps.isNotEmpty()) {
                        val peak = exercise.senseReps.mapNotNull { it.peakForceKg }.maxOrNull()
                        Text(
                            "${exercise.senseReps.size} reps de Sense" +
                                (peak?.let { " · pico ${"%.1f".format(it)} kg" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = ChalkinTeal,
                        )
                    }
                }
                Hairline()
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun RemoteStat(value: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = ChalkinInk,
        )
        Text(label, style = MaterialTheme.typography.bodySmall, color = ChalkinMuted)
    }
}

@Composable
private fun GradeChip(grade: GradeDto?) {
    val color = parseColor(grade?.colorHex)
    Surface(color = color, shape = RoundedCornerShape(8.dp)) {
        Text(
            grade?.label ?: "Grado",
            style = MaterialTheme.typography.labelMedium,
            color = if (color.luminance() > 0.55f) ChalkinInk else Color.White,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun BlockRowRemote(ascent: AscentDetailDto, grade: GradeDto?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GradeChip(grade)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(statusLabel(ascent.status), fontWeight = FontWeight.SemiBold)
            if (ascent.attempts > 1) {
                Text(
                    "${ascent.attempts} intentos",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkinMuted,
                )
            }
        }
        if (ascent.status in setOf("flash", "send", "repeat")) {
            Icon(Icons.Default.Check, contentDescription = null, tint = ChalkinSuccess)
        }
    }
    Hairline()
}

private fun statusLabel(status: String): String = when (status) {
    "flash" -> "Flash"
    "send" -> "Encadenado"
    "repeat" -> "Repetición"
    "project" -> "Proyecto"
    else -> "Intento"
}

private fun parseColor(hex: String?): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(ChalkinOrange)

private fun formatDate(iso: String): String = runCatching {
    LocalDate.parse(iso).format(
        DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es"))
    )
}.getOrDefault(iso)

private fun durationLabel(session: SessionDetailDto): String? {
    val start = session.startedAt?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
    val end = session.endedAt?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
    if (start == null || end == null) return null
    val minutes = Duration.between(start, end).toMinutes().coerceAtLeast(0)
    return formatDurationMinutes(minutes)
}
