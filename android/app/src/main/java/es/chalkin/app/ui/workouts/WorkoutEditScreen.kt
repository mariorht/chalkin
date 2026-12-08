package es.chalkin.app.ui.workouts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.ui.components.Hairline
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkoutEditScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onOpenWorkout: (Int) -> Unit,
    viewModel: WorkoutEditViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Volver")
            }
            Text(
                if (state.isNew) "Nuevo entrenamiento" else "Editar entrenamiento",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }

        if (state.loading) {
            Text("Cargando…", color = ChalkinMuted, modifier = Modifier.padding(vertical = 24.dp))
            return@Column
        }

        if (state.isSystem) {
            Spacer(Modifier.height(18.dp))
            Text(
                "Plantilla del sistema",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Las plantillas de Chalkin no se pueden editar directamente. Duplícala para tener una copia personal.",
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkinMuted,
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { viewModel.duplicate { onOpenWorkout(it) } },
                enabled = !state.saving,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
            ) { Text("Duplicar para editar", fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, ChalkinBorder),
            ) { Text("Volver", color = ChalkinInk) }
            state.error?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = MaterialTheme.colorScheme.error)
            }
            return@Column
        }

        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = state.name,
            onValueChange = viewModel::setName,
            label = { Text("Nombre *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = state.description,
            onValueChange = viewModel::setDescription,
            label = { Text("Descripción") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = state.prepSeconds.toString(),
            onValueChange = viewModel::setPrepSeconds,
            label = { Text("Preparación inicial (s)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
        )

        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Bloques",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            TextButton(onClick = viewModel::addBlock) {
                Text("+ Añadir bloque", color = ChalkinOrange)
            }
        }

        state.blocks.forEachIndexed { index, block ->
            BlockEditor(
                index = index,
                block = block,
                canMoveUp = index > 0,
                canMoveDown = index < state.blocks.lastIndex,
                onUpdate = { update -> viewModel.updateBlock(index, update) },
                onMoveUp = { viewModel.moveBlock(index, -1) },
                onMoveDown = { viewModel.moveBlock(index, 1) },
                onDuplicate = { viewModel.duplicateBlock(index) },
                onRemove = { viewModel.removeBlock(index) },
            )
        }

        Spacer(Modifier.height(18.dp))
        Button(
            onClick = { viewModel.save(onSaved) },
            enabled = !state.saving,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
        ) {
            Text(
                if (state.saving) "Guardando…" else "Guardar entrenamiento",
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(24.dp))
    }

    state.error?.let {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockEditor(
    index: Int,
    block: WorkoutBlockDraft,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onUpdate: ((WorkoutBlockDraft) -> WorkoutBlockDraft) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDuplicate: () -> Unit,
    onRemove: () -> Unit,
) {
    Spacer(Modifier.height(10.dp))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "BLOQUE ${index + 1}",
                style = MaterialTheme.typography.labelMedium,
                color = ChalkinOrange,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onMoveUp, enabled = canMoveUp) { Text("↑") }
            TextButton(onClick = onMoveDown, enabled = canMoveDown) { Text("↓") }
            TextButton(onClick = onDuplicate) { Text("⧉") }
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Delete, contentDescription = "Eliminar bloque", tint = MaterialTheme.colorScheme.error)
            }
        }

        OutlinedTextField(
            value = block.name,
            onValueChange = { value -> onUpdate { it.copy(name = value) } },
            label = { Text("Nombre *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
        )

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("Series", block.sets, Modifier.weight(1f)) { value ->
                onUpdate { it.copy(sets = value.toIntOrNull()?.coerceAtLeast(1) ?: 1) }
            }
            NumberField("Reps", block.reps, Modifier.weight(1f)) { value ->
                onUpdate { it.copy(reps = value.toIntOrNull()?.coerceAtLeast(1) ?: 1) }
            }
            NumberField("Trabajo", block.workSeconds, Modifier.weight(1f)) { value ->
                onUpdate { it.copy(workSeconds = value.toIntOrNull()?.coerceAtLeast(1) ?: 1) }
            }
            NumberField("Descanso rep", block.restSeconds, Modifier.weight(1f)) { value ->
                onUpdate { it.copy(restSeconds = value.toIntOrNull()?.coerceAtLeast(0) ?: 0) }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("Descanso serie", block.setRestSeconds, Modifier.weight(1f)) { value ->
                onUpdate { it.copy(setRestSeconds = value.toIntOrNull()?.coerceAtLeast(0) ?: 0) }
            }
            NumberField("Tras bloque", block.restAfterSeconds, Modifier.weight(1f)) { value ->
                onUpdate { it.copy(restAfterSeconds = value.toIntOrNull()?.coerceAtLeast(0) ?: 0) }
            }
            NumberField("Canto mm", block.edgeDepthMm ?: 0, Modifier.weight(1f)) { value ->
                onUpdate { it.copy(edgeDepthMm = value.toIntOrNull()) }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("Lastre kg", block.addedWeightKg ?: 0, Modifier.weight(1f)) { value ->
                onUpdate { it.copy(addedWeightKg = value.replace(',', '.').toDoubleOrNull()) }
            }
            NumberField("Peso corp.", block.bodyWeightKg ?: 0, Modifier.weight(1f)) { value ->
                onUpdate { it.copy(bodyWeightKg = value.replace(',', '.').toDoubleOrNull()) }
            }
        }

        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                "both" to "Ambas",
                "left" to "Izq.",
                "right" to "Der.",
            ).forEach { (value, label) ->
                FilterChip(
                    selected = block.hand == value,
                    onClick = { onUpdate { it.copy(hand = if (it.hand == value) null else value) } },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                "semi_arch" to "Semiarqueo",
                "extension" to "Extensión",
                "open" to "Abierta",
                "half_crimp" to "Semicrimp",
                "full_crimp" to "Crimp",
                "two_finger" to "2 dedos",
                "pinch" to "Pinza",
                "mono" to "Mono",
            ).forEach { (value, label) ->
                FilterChip(
                    selected = block.grip == value,
                    onClick = { onUpdate { it.copy(grip = if (it.grip == value) null else value) } },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        OutlinedTextField(
            value = block.notes,
            onValueChange = { value -> onUpdate { it.copy(notes = value) } },
            label = { Text("Notas") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
        )
        Spacer(Modifier.height(6.dp))
        Hairline()
    }
}

@Composable
private fun NumberField(
    label: String,
    value: Any,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value.toString(),
        onValueChange = onChange,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
    )
}
