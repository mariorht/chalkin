package es.chalkin.app.ui.workouts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.data.local.WorkoutEntity
import es.chalkin.app.data.remote.WorkoutBlockDto
import es.chalkin.app.ui.components.SectionKicker
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import es.chalkin.app.ui.theme.ChalkinTeal

@Composable
fun WorkoutsScreen(
    onBack: () -> Unit,
    onNewWorkout: () -> Unit,
    onEditWorkout: (Int) -> Unit,
    onOpenTimer: (workoutId: Int, sessionLocalId: Long, standalone: Boolean) -> Unit,
    viewModel: WorkoutsViewModel = hiltViewModel(),
) {
    val workouts by viewModel.workouts.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val started by viewModel.started.collectAsStateWithLifecycle()
    var pendingArchive by remember { androidx.compose.runtime.mutableStateOf<WorkoutEntity?>(null) }
    var previewWorkout by remember { androidx.compose.runtime.mutableStateOf<WorkoutEntity?>(null) }

    LaunchedEffect(started) {
        started?.let {
            viewModel.consumeStarted()
            onOpenTimer(it.workoutId, it.sessionLocalId, it.standalone)
        }
    }

    val system = workouts.filter { it.isSystem }
    val mine = workouts.filter { !it.isSystem }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, top = 10.dp, end = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
            }
            Text(
                "Entrenamientos",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = onNewWorkout,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Nuevo", fontWeight = FontWeight.Bold)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            if (system.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                SectionKicker("Plantillas de Chalkin")
                Spacer(Modifier.height(4.dp))
                system.forEach { workout ->
                    WorkoutCard(
                        workout = workout,
                        blockCount = viewModel.blockCount(workout),
                        onStart = { viewModel.start(workout) },
                        onPreview = { previewWorkout = workout },
                        onDuplicate = { viewModel.duplicate(workout) },
                        onEdit = null,
                        onArchive = null,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            SectionKicker("Mis entrenamientos")
            Spacer(Modifier.height(4.dp))
            if (mine.isEmpty()) {
                Text(
                    "Duplica una plantilla o crea una rutina desde cero.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkinMuted,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                mine.forEach { workout ->
                    WorkoutCard(
                        workout = workout,
                        blockCount = viewModel.blockCount(workout),
                        onStart = { viewModel.start(workout) },
                        onPreview = { previewWorkout = workout },
                        onDuplicate = { viewModel.duplicate(workout) },
                        onEdit = { onEditWorkout(workout.id) },
                        onArchive = { pendingArchive = workout },
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    previewWorkout?.let { workout ->
        WorkoutPreviewDialog(
            workout = workout,
            blocks = viewModel.blocks(workout),
            onDismiss = { previewWorkout = null },
            onStart = {
                previewWorkout = null
                viewModel.start(workout)
            },
        )
    }

    pendingArchive?.let { workout ->
        AlertDialog(
            onDismissRequest = { pendingArchive = null },
            title = { Text("Archivar entrenamiento") },
            text = { Text("¿Archivar \"${workout.name}\"? El historial de sesiones se conserva.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.archive(workout)
                    pendingArchive = null
                }) { Text("Archivar", color = androidx.compose.ui.graphics.Color(0xFFEF4444)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingArchive = null }) { Text("Cancelar") }
            },
        )
    }

    error?.let {
        AlertDialog(
            onDismissRequest = viewModel::clearError,
            title = { Text("Error") },
            text = { Text(it) },
            confirmButton = {
                TextButton(onClick = viewModel::clearError) { Text("Entendido") }
            },
        )
    }
}

@Composable
private fun WorkoutCard(
    workout: WorkoutEntity,
    blockCount: Int,
    onStart: () -> Unit,
    onPreview: () -> Unit,
    onDuplicate: () -> Unit,
    onEdit: (() -> Unit)?,
    onArchive: (() -> Unit)?,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Surface(
            color = if (workout.isSystem) ChalkinTeal.copy(alpha = 0.14f)
            else ChalkinOrange.copy(alpha = 0.14f),
            shape = CircleShape,
        ) {
            Text(
                if (workout.isSystem) "SISTEMA" else "MÍO",
                style = MaterialTheme.typography.labelSmall,
                color = if (workout.isSystem) ChalkinTeal else ChalkinOrange,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            )
        }
        Spacer(Modifier.height(7.dp))
        Text(
            workout.name,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        workout.description?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(4.dp))
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "$blockCount bloques · ${minutesLabel(workout.totalSeconds)}",
            style = MaterialTheme.typography.bodySmall,
            color = ChalkinMuted,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onStart,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Empezar", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onPreview,
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ChalkinBorder),
            ) { Text("Ver", color = ChalkinInk) }
            OutlinedButton(
                onClick = onDuplicate,
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ChalkinBorder),
            ) { Text("Duplicar", color = ChalkinInk) }
        }
        if (onEdit != null || onArchive != null) {
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                onEdit?.let {
                    OutlinedButton(
                        onClick = it,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ChalkinBorder),
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = ChalkinInk)
                        Spacer(Modifier.width(4.dp))
                        Text("Editar", color = ChalkinInk)
                    }
                }
                onArchive?.let {
                    OutlinedButton(
                        onClick = it,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = .4f)),
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFEF4444))
                        Spacer(Modifier.width(4.dp))
                        Text("Archivar", color = Color(0xFFEF4444))
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = ChalkinBorder, thickness = 4.dp)
    }
}

private fun minutesLabel(seconds: Int): String {
    val minutes = ((seconds.coerceAtLeast(0) + 30) / 60)
    return if (minutes < 60) "$minutes min"
    else "${minutes / 60} h ${minutes % 60} min"
}

@Composable
private fun WorkoutPreviewDialog(
    workout: WorkoutEntity,
    blocks: List<WorkoutBlockDto>,
    onDismiss: () -> Unit,
    onStart: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                workout.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                workout.description?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = ChalkinMuted)
                    Spacer(Modifier.height(10.dp))
                }
                Text(
                    "${blocks.size} bloques · ${minutesLabel(workout.totalSeconds)} · " +
                        "preparación ${workout.prepSeconds}s",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkinMuted,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(12.dp))
                blocks.forEachIndexed { index, block ->
                    Text(
                        "${index + 1}. ${block.name}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        blockTiming(block),
                        style = MaterialTheme.typography.bodySmall,
                        color = ChalkinMuted,
                    )
                    blockDetails(block).takeIf { it.isNotBlank() }?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = ChalkinMuted,
                        )
                    }
                    block.notes?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            "“$it”",
                            style = MaterialTheme.typography.bodySmall,
                            color = ChalkinMuted,
                        )
                    }
                    Spacer(Modifier.height(9.dp))
                    if (index < blocks.lastIndex) {
                        HorizontalDivider(color = ChalkinBorder)
                        Spacer(Modifier.height(9.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onStart) {
                Text("Empezar", color = ChalkinOrange, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        },
    )
}

private fun blockTiming(block: WorkoutBlockDto): String {
    val base = "${block.sets}×${block.reps} · ${block.workSeconds}s trabajo / ${block.restSeconds}s descanso"
    return if (block.setRestSeconds > 0) {
        "$base · ${block.setRestSeconds}s entre series"
    } else {
        base
    }
}

private fun blockDetails(block: WorkoutBlockDto): String {
    val parts = mutableListOf<String>()
    block.edgeDepthMm?.let { parts += "canto $it mm" }
    block.hand?.let {
        parts += when (it) {
            "left" -> "izquierda"
            "right" -> "derecha"
            else -> "ambas manos"
        }
    }
    block.grip?.let {
        val label = when (it) {
            "semi_arch" -> "semiarqueo"
            "extension" -> "extensión"
            "open" -> "abierta"
            "half_crimp" -> "semicrimp"
            "full_crimp" -> "crimp"
            "two_finger" -> "2 dedos"
            "pinch" -> "pinza"
            "mono" -> "mono"
            else -> it
        }
        parts += "agarre $label"
    }
    block.addedWeightKg?.takeIf { it != 0.0 }?.let { parts += "+$it kg" }
    block.bodyWeightKg?.takeIf { it > 0 }?.let { parts += "peso corporal $it kg" }
    return parts.joinToString(" · ")
}
