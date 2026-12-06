package es.chalkin.app.ui.session

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.R
import es.chalkin.app.data.local.AscentStatus
import es.chalkin.app.data.local.GradeEntity
import es.chalkin.app.data.local.LocalAscentEntity
import es.chalkin.app.data.local.SyncState
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import es.chalkin.app.ui.theme.ChalkinSuccess
import es.chalkin.app.ui.theme.ChalkinWarning
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionScreen(
    onBack: () -> Unit,
    viewModel: SessionViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    val session = state.session
    val active = session?.session?.endedAt == null

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(session?.session?.title ?: stringResource(R.string.session_title))
                    Text(
                        text = state.gymName,
                        style = MaterialTheme.typography.bodySmall,
                        color = ChalkinMuted,
                    )
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.back))
                }
            },
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SessionHeader(session)
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "BLOQUES",
                        style = MaterialTheme.typography.labelMedium,
                        color = ChalkinMuted,
                    )
                    if (session != null) {
                        SyncBadge(session.session.syncState)
                    }
                }
            }

            val ascents = session?.ascents.orEmpty()
            if (ascents.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.session_no_ascents),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChalkinMuted,
                    )
                }
            } else {
                items(ascents, key = { it.localId }) { ascent ->
                    AscentRow(
                        ascent = ascent,
                        grade = state.grades.firstOrNull { it.id == ascent.gradeId },
                    )
                }
            }

            if (!active) {
                item {
                    TextButton(onClick = viewModel::syncNow) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text(stringResource(R.string.sync_now))
                    }
                }
            }
        }

        if (active) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { showAdd = true },
                    enabled = state.grades.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(R.string.session_add_ascent))
                }
                TextButton(
                    onClick = viewModel::finish,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.session_finish))
                }
            }
        }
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
}

@Composable
private fun SessionHeader(session: es.chalkin.app.data.local.SessionWithAscents?) {
    if (session == null) {
        Text(stringResource(R.string.loading), color = ChalkinMuted)
        return
    }
    Text(
        text = formatDateTime(session.session.startedAt),
        style = MaterialTheme.typography.labelMedium,
        color = ChalkinMuted,
    )
    Spacer(Modifier.height(4.dp))
    Text(
        text = if (session.session.endedAt == null) {
            "En curso · " + blocksLabel(session.ascents.size)
        } else {
            "Terminada · " + blocksLabel(session.ascents.size)
        },
        style = MaterialTheme.typography.headlineMedium,
    )
    session.session.endedAt?.let { ended ->
        val minutes = ((ended - session.session.startedAt) / 60_000).coerceAtLeast(0)
        Text(
            text = "Duración: $minutes min",
            style = MaterialTheme.typography.bodySmall,
            color = ChalkinMuted,
        )
    }
}

@Composable
private fun AscentRow(ascent: LocalAscentEntity, grade: GradeEntity?) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .background(parseColor(grade?.colorHex), RoundedCornerShape(4.dp))
                    .border(1.dp, ChalkinBorder, RoundedCornerShape(4.dp))
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = grade?.label ?: "Grado ${ascent.gradeId}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = statusLabel(ascent.status) +
                        if (ascent.attempts > 1) " · ${ascent.attempts} intentos" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkinMuted,
                )
                ascent.notes?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = ChalkinMuted)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = ChalkinBorder)
    }
}

@Composable
private fun SyncBadge(state: String) {
    val color = when (state) {
        SyncState.SYNCED -> ChalkinSuccess
        SyncState.ERROR -> MaterialTheme.colorScheme.error
        else -> ChalkinWarning
    }
    Surface(color = color.copy(alpha = 0.12f), shape = CircleShape) {
        Text(
            text = when (state) {
                SyncState.SYNCED -> "Sincronizada"
                SyncState.ERROR -> "Error"
                else -> "Pendiente"
            },
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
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
                    text = stringResource(R.string.session_choose_grade),
                    style = MaterialTheme.typography.labelMedium,
                    color = ChalkinMuted,
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.height(220.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(grades, key = { it.id }) { grade ->
                        GradeChip(
                            grade = grade,
                            selected = grade.id == gradeId,
                            onClick = { gradeId = grade.id },
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AscentStatus.labels) { option ->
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
private fun GradeChip(
    grade: GradeEntity,
    selected: Boolean,
    onClick: () -> Unit,
) {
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
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .background(parseColor(grade.colorHex), CircleShape)
                    .border(1.dp, ChalkinBorder, CircleShape)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = grade.label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
    }
}

private fun parseColor(hex: String?): Color =
    runCatching { Color(AndroidColor.parseColor(hex)) }.getOrDefault(ChalkinMuted)

private fun statusLabel(status: String): String = when (status) {
    AscentStatus.FLASH -> "Flash"
    AscentStatus.SEND -> "Send"
    AscentStatus.REPEAT -> "Repetición"
    AscentStatus.PROJECT -> "Proyecto"
    else -> "Intento"
}

private fun blocksLabel(count: Int): String =
    "$count bloque${if (count == 1) "" else "s"}"

private fun formatDateTime(epochMs: Long): String =
    Instant.ofEpochMilli(epochMs)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("d MMM · HH:mm", Locale.forLanguageTag("es")))
