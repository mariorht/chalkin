package es.chalkin.app.ui.session

import android.content.Intent
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.R
import es.chalkin.app.data.local.AscentStatus
import es.chalkin.app.data.local.GradeEntity
import es.chalkin.app.data.local.LocalAscentEntity
import es.chalkin.app.ui.components.GradeDot
import es.chalkin.app.ui.components.Hairline
import es.chalkin.app.ui.components.SectionHeader
import es.chalkin.app.ui.components.SectionKicker
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import es.chalkin.app.ui.theme.ChalkinSuccess
import es.chalkin.app.ui.theme.ChalkinTeal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SessionScreen(
    viewModel: SessionViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val session = state.session
    val active = session?.session?.endedAt == null
    var showAdd by remember { mutableStateOf(false) }
    var comingSoon by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                color = ChalkinSuccess,
                shape = CircleShape,
            ) {
                Text(
                    text = if (active) "● En curso" else "✓ Completada",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }
        Spacer(Modifier.height(18.dp))

        if (session == null) {
            Text(stringResource(R.string.loading), color = ChalkinMuted)
            return@Column
        }

        Text(
            text = state.gymName,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.ExtraBold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = longDate(session.session.startedAt),
            style = MaterialTheme.typography.bodyMedium,
            color = ChalkinMuted,
        )
        Text(
            text = if (session.session.endedAt == null) {
                "En curso"
            } else {
                "Duración: ${durationMinutes(session.session.startedAt, session.session.endedAt!!)} minutos"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = ChalkinInk,
        )
        Spacer(Modifier.height(14.dp))
        Hairline()
        Spacer(Modifier.height(16.dp))

        val flashes = session.ascents.count { it.status == AscentStatus.FLASH }
        val sends = session.ascents.count { it.status in setOf(AscentStatus.FLASH, AscentStatus.SEND, AscentStatus.REPEAT) }
        val maxGrade = session.ascents
            .mapNotNull { ascent -> state.grades.firstOrNull { it.id == ascent.gradeId } }
            .maxByOrNull { it.relativeDifficulty }
            ?.label ?: "—"
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SessionStat(session.ascents.size.toString(), "Bloques", Modifier.weight(1f))
            SessionStat(flashes.toString(), "Flashes", Modifier.weight(1f))
            SessionStat(sends.toString(), "Sends", Modifier.weight(1f))
            SessionStat(maxGrade, "Máx grado", Modifier.weight(1f))
        }
        Spacer(Modifier.height(22.dp))

        SectionHeader("Resumen por grado", androidx.compose.material.icons.Icons.Default.BarChart)
        Spacer(Modifier.height(12.dp))
        val grouped = session.ascents
            .groupBy { it.gradeId }
            .mapNotNull { (gradeId, ascents) ->
                state.grades.firstOrNull { it.id == gradeId }?.let { grade -> grade to ascents.size }
            }
            .sortedBy { it.first.relativeDifficulty }
        if (grouped.isEmpty()) {
            Text("Sin bloques todavía.", style = MaterialTheme.typography.bodySmall, color = ChalkinMuted)
        } else {
            grouped.forEach { (grade, count) ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(grade.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text(
                        "$count bloque${if (count == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ChalkinMuted,
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Default.Check, contentDescription = null, tint = ChalkinSuccess, modifier = Modifier.size(16.dp))
                }
                Hairline()
            }
        }
        Spacer(Modifier.height(22.dp))

        SectionHeader("Bloques registrados")
        Spacer(Modifier.height(10.dp))
        if (session.ascents.isEmpty()) {
            Text(
                stringResource(R.string.session_no_ascents),
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
            )
        } else {
            session.ascents.forEach { ascent ->
                val grade = state.grades.firstOrNull { it.id == ascent.gradeId }
                BlockRow(ascent, grade)
            }
        }

        Spacer(Modifier.height(20.dp))
        if (active) {
            if (state.grades.isNotEmpty()) {
                Button(
                    onClick = { showAdd = true },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.session_add_ascent), fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
            }
            OutlinedButton(
                onClick = viewModel::finish,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEF4444)),
            ) {
                Text(stringResource(R.string.session_finish), color = Color(0xFFEF4444))
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionButton(
                    "Compartir\nactividad",
                    Icons.Default.Share,
                    ChalkinTeal,
                    Modifier.weight(1f),
                ) {
                    val text = "Mi sesión en ${state.gymName}: ${session.ascents.size} bloques."
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    context.startActivity(Intent.createChooser(intent, "Compartir actividad"))
                }
                OutlinedActionButton(
                    "Subir a\nStrava",
                    Icons.Default.Upload,
                    ChalkinOrange,
                    Modifier.weight(1f),
                ) { comingSoon = "Subir a Strava desde la app llegará en la siguiente fase." }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionButton(
                    "Editar\nactividad",
                    Icons.Default.Edit,
                    ChalkinTeal,
                    Modifier.weight(1f),
                ) { comingSoon = "La edición de sesiones desde la app llegará en la siguiente fase." }
                ActionButton(
                    "Eliminar\nsesión",
                    Icons.Default.Delete,
                    Color(0xFFEF4444),
                    Modifier.weight(1f),
                ) { comingSoon = "Borrar una sesión sincronizada se hará desde la web en esta fase." }
            }
        }
        Spacer(Modifier.height(26.dp))
    }

    if (showAdd) {
        AddAscentDialog(
            grades = state.grades,
            onDismiss = { showAdd = false },
            onSave = { gradeId, status, attempts, notes ->
                viewModel.addAscent(gradeId, status, attempts, notes)
                showAdd = false
            },
        )
    }
    comingSoon?.let { message ->
        AlertDialog(
            onDismissRequest = { comingSoon = null },
            title = { Text("Próximamente") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { comingSoon = null }) { Text("Entendido") }
            },
        )
    }
}

@Composable
private fun SessionStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = ChalkinInk,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
        Text(label, style = MaterialTheme.typography.bodySmall, color = ChalkinMuted)
    }
}

@Composable
private fun BlockRow(ascent: LocalAscentEntity, grade: GradeEntity?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            color = parseColor(grade?.colorHex),
            shape = RoundedCornerShape(8.dp),
        ) {
            Text(
                text = grade?.label ?: "Grado ${ascent.gradeId}",
                style = MaterialTheme.typography.labelMedium,
                color = textColor(parseColor(grade?.colorHex)),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = statusLabel(ascent.status),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (ascent.attempts > 1) {
                Text("${ascent.attempts} intentos", style = MaterialTheme.typography.bodySmall, color = ChalkinMuted)
            }
        }
        if (ascent.status in setOf(AscentStatus.FLASH, AscentStatus.SEND, AscentStatus.REPEAT)) {
            Icon(Icons.Default.Check, contentDescription = null, tint = ChalkinSuccess)
        }
    }
    Hairline()
}

@Composable
private fun ActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(62.dp),
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color),
    ) {
        Icon(icon, contentDescription = null)
        Spacer(Modifier.width(5.dp))
        Text(label, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun OutlinedActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(62.dp),
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, color),
    ) {
        Icon(icon, contentDescription = null, tint = color)
        Spacer(Modifier.width(5.dp))
        Text(label, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AddAscentDialog(
    grades: List<GradeEntity>,
    onDismiss: () -> Unit,
    onSave: (gradeId: Int, status: String, attempts: Int, notes: String?) -> Unit,
) {
    var gradeId by remember { mutableStateOf<Int?>(null) }
    var status by remember { mutableStateOf(AscentStatus.SEND) }
    var attempts by remember { mutableStateOf("1") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.session_add_ascent)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.session_choose_grade),
                    style = MaterialTheme.typography.labelMedium,
                    color = ChalkinMuted,
                )
                androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                    columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
                    modifier = Modifier.height(220.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(grades.size) { index ->
                        val grade = grades[index]
                        GradeChip(
                            grade = grade,
                            selected = grade.id == gradeId,
                            onClick = { gradeId = grade.id },
                        )
                    }
                }
                androidx.compose.foundation.lazy.LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(AscentStatus.labels.size) { index ->
                        val option = AscentStatus.labels[index]
                        FilterChip(
                            selected = status == option,
                            onClick = { status = option },
                            label = { Text(statusLabel(option)) },
                        )
                    }
                }
                OutlinedTextField(
                    value = attempts,
                    onValueChange = { value -> attempts = value.filter(Char::isDigit).take(2) },
                    label = { Text("Intentos") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.session_notes)) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    gradeId?.let {
                        onSave(it, status, attempts.toIntOrNull()?.coerceAtLeast(1) ?: 1, notes)
                    }
                },
                enabled = gradeId != null,
            ) {
                Text(stringResource(R.string.session_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

@Composable
private fun GradeChip(grade: GradeEntity, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) ChalkinOrange.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) ChalkinOrange else ChalkinBorder,
                shape = RoundedCornerShape(10.dp),
            ),
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GradeDot(grade.colorHex, 14.dp)
            Spacer(Modifier.height(4.dp))
            Text(
                text = grade.label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun parseColor(hex: String?): Color =
    runCatching { Color(AndroidColor.parseColor(hex)) }.getOrDefault(ChalkinMuted)

private fun textColor(background: Color): Color =
    if (background.luminance() > 0.6f) ChalkinInk else Color.White

private fun statusLabel(status: String): String = when (status) {
    AscentStatus.FLASH -> "Flash"
    AscentStatus.SEND -> "Send"
    AscentStatus.REPEAT -> "Repetición"
    AscentStatus.PROJECT -> "Proyecto"
    else -> "Intento"
}

private fun longDate(epochMs: Long): String =
    Instant.ofEpochMilli(epochMs)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es")))
        .replaceFirstChar { it.uppercase() }

private fun durationMinutes(start: Long, end: Long): Long =
    ((end - start) / 60_000).coerceAtLeast(0)
