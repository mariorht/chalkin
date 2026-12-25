package es.chalkin.app.ui.gyms

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import android.location.Geocoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.data.remote.GradeDto
import es.chalkin.app.ui.components.Hairline
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange

@Composable
fun GymEditScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: GymEditViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    var gradingMenu by remember { mutableStateOf(false) }
    var editingGrade by remember { mutableStateOf<GradeDto?>(null) }
    var showGradeDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<GradeDto?>(null) }
    var showDeleteGym by remember { mutableStateOf(false) }
    var showMap by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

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
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
            }
            Text(
                if (state.isNew) "Nuevo gimnasio" else "Editar gimnasio",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }

        if (state.loading) {
            Text("Cargando…", color = ChalkinMuted, modifier = Modifier.padding(vertical = 24.dp))
            return@Column
        }

        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = state.name,
            onValueChange = viewModel::setName,
            label = { Text("Nombre del gimnasio") },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = state.location,
            onValueChange = viewModel::setLocation,
            label = { Text("Dirección (opcional)") },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = state.latitude,
                onValueChange = viewModel::setLatitude,
                label = { Text("Latitud") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = state.longitude,
                onValueChange = viewModel::setLongitude,
                label = { Text("Longitud") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        TextButton(
            onClick = { showMap = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Elegir en el mapa", color = ChalkinOrange)
        }
        TextButton(
            onClick = {
                val address = state.location.trim()
                if (address.isBlank()) {
                    viewModel.setError("Escribe una dirección para buscarla.")
                    return@TextButton
                }
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            @Suppress("DEPRECATION")
                            Geocoder(context).getFromLocationName(address, 1)
                        }.getOrNull()
                    }
                    val location = result?.firstOrNull()
                    if (location != null) {
                        viewModel.setCoordinates(location.latitude, location.longitude)
                    } else {
                        viewModel.setError("No se encontraron coordenadas para esa dirección.")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Buscar coordenadas de la dirección", color = ChalkinOrange)
        }
        Spacer(Modifier.height(12.dp))
        Box {
            OutlinedButton(
                onClick = { gradingMenu = true },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, ChalkinBorder),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Text(
                    gradingLabel(state.gradingSystem),
                    color = ChalkinInk,
                    modifier = Modifier.weight(1f),
                )
                Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = ChalkinMuted)
            }
            DropdownMenu(expanded = gradingMenu, onDismissRequest = { gradingMenu = false }) {
                listOf(
                    "colors" to "Colores",
                    "v-scale" to "Escala V",
                    "font-scale" to "Fontainebleau",
                    "circuit" to "Circuito",
                    "custom" to "Personalizado",
                ).forEach { (value, label) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            viewModel.setGradingSystem(value)
                            gradingMenu = false
                        },
                    )
                }
            }
        }

        if (state.isNew && state.gradingSystem == "colors") {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "basic" to "Básico (5)",
                    "extended" to "Extendido (8)",
                ).forEach { (value, label) ->
                    OutlinedButton(
                        onClick = { viewModel.setPreset(value) },
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(
                            1.dp,
                            if (state.preset == value) ChalkinOrange else ChalkinBorder,
                        ),
                    ) {
                        Text(
                            label,
                            color = if (state.preset == value) ChalkinOrange else ChalkinInk,
                        )
                    }
                }
            }
            Text(
                "Se crearán estos grados al guardar; podrás editarlos después.",
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Tiene cuerda", fontWeight = FontWeight.SemiBold)
                Text(
                    "Escala francesa 4a–9a, editable",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkinMuted,
                )
            }
            Switch(checked = state.hasRope, onCheckedChange = viewModel::setHasRope)
        }

        Spacer(Modifier.height(14.dp))
        Text("Placas", fontWeight = FontWeight.SemiBold)
        Text(
            "Solo informativo: Chalkin no se conecta a la placa.",
            style = MaterialTheme.typography.bodySmall,
            color = ChalkinMuted,
        )
        Spacer(Modifier.height(6.dp))
        val boardOptions = listOf(
            "kilter" to "Kilter",
            "moonboard" to "MoonBoard",
            "tension" to "Tension",
            "shiny_wall" to "Shiny Wall",
            "other" to "Otra",
        )
        boardOptions.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { (value, label) ->
                    FilterChip(
                        selected = state.selectedBoards.contains(value),
                        onClick = { viewModel.toggleBoard(value) },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(18.dp))
        Button(
            onClick = { viewModel.save(onSaved) },
            enabled = !state.saving,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
        ) {
            if (state.saving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = Color.White,
                )
            } else {
                Text(if (state.isNew) "Crear gimnasio" else "Guardar cambios", fontWeight = FontWeight.Bold)
            }
        }

        if (!state.isNew) {
            Spacer(Modifier.height(22.dp))
            Hairline()
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Grados",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                TextButton(
                    onClick = {
                        editingGrade = null
                        showGradeDialog = true
                    },
                ) { Text("+ Añadir grado", color = ChalkinOrange) }
            }
            Spacer(Modifier.height(8.dp))
            if (state.grades.isEmpty()) {
                Text(
                    "Este gimnasio aún no tiene grados.",
                    color = ChalkinMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                state.grades.forEach { grade ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(14.dp)
                                .background(gradeColor(grade.colorHex), CircleShape),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                grade.label,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                buildString {
                                    when (grade.discipline) {
                                        "rope" -> append("Cuerda · ")
                                        "board" -> append(
                                            (boardLabel(grade.boardType)) + " · "
                                        )
                                    }
                                    if (grade.isActive) append("Dificultad ${grade.relativeDifficulty}")
                                    else append("Archivado · dificultad ${grade.relativeDifficulty}")
                                },
                                color = ChalkinMuted,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (grade.isActive) {
                            IconButton(onClick = {
                                editingGrade = grade
                                showGradeDialog = true
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = "Editar grado", tint = ChalkinMuted)
                            }
                            IconButton(onClick = { pendingDelete = grade }) {
                                Icon(Icons.Default.Delete, contentDescription = "Archivar grado", tint = ChalkinMuted)
                            }
                        } else {
                            TextButton(onClick = { viewModel.restoreGrade(grade) }) {
                                Text("Restaurar", color = ChalkinOrange)
                            }
                        }
                    }
                    Hairline()
                }
            }
        }

        if (!state.isNew) {
            Spacer(Modifier.height(22.dp))
            Hairline()
            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = { showDeleteGym = true },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, Color(0xFFDC2626)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Eliminar gimnasio", color = Color(0xFFDC2626), fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Solo un administrador puede borrar gimnasios.",
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
            )
        }
        Spacer(Modifier.height(30.dp))
    }

    if (showMap) {
        GymMapPickerDialog(
            initialLatitude = state.latitude.replace(',', '.').toDoubleOrNull(),
            initialLongitude = state.longitude.replace(',', '.').toDoubleOrNull(),
            onDismiss = { showMap = false },
            onPick = { lat, lng ->
                viewModel.setCoordinates(lat, lng)
                showMap = false
            },
        )
    }

    if (showDeleteGym) {
        AlertDialog(
            onDismissRequest = { showDeleteGym = false },
            title = { Text("Eliminar gimnasio") },
            text = { Text("Se borrarán el gimnasio y sus datos asociados. Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteGym = false
                        viewModel.deleteGym(onSaved)
                    },
                ) { Text("Eliminar", color = Color(0xFFDC2626)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteGym = false }) { Text("Cancelar") }
            },
        )
    }

    if (showGradeDialog) {
        GradeDialog(
            grade = editingGrade,
            onDismiss = { showGradeDialog = false },
            onConfirm = { label, color, difficulty ->
                val current = editingGrade
                if (current == null) {
                    viewModel.addGrade(label, color, difficulty)
                } else {
                    viewModel.updateGrade(current, label, color, difficulty)
                }
                showGradeDialog = false
            },
        )
    }

    pendingDelete?.let { grade ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Borrar grado") },
            text = { Text("¿Borrar el grado ${grade.label}? No se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteGrade(grade)
                        pendingDelete = null
                    },
                ) { Text("Borrar", color = ChalkinOrange) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancelar") }
            },
        )
    }

    state.error?.let {
        AlertDialog(
            onDismissRequest = viewModel::clearError,
            title = { Text("No se pudo guardar") },
            text = { Text(it) },
            confirmButton = {
                TextButton(onClick = viewModel::clearError) { Text("Entendido") }
            },
        )
    }
}

@Composable
private fun GradeDialog(
    grade: GradeDto?,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit,
) {
    var label by remember { mutableStateOf(grade?.label.orEmpty()) }
    var color by remember { mutableStateOf(grade?.colorHex.orEmpty()) }
    var difficulty by remember { mutableStateOf(grade?.relativeDifficulty?.toString().orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (grade == null) "Añadir grado" else "Editar grado") },
        text = {
            Column {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Nombre") },
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = color,
                    onValueChange = { color = it },
                    label = { Text("Color (#RRGGBB)") },
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = difficulty,
                    onValueChange = { difficulty = it },
                    label = { Text("Dificultad") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(label, color, difficulty) }) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

private fun gradingLabel(value: String): String = when (value) {
    "v-scale" -> "Escala V"
    "font-scale" -> "Fontainebleau"
    "circuit" -> "Circuito"
    "custom" -> "Personalizado"
    else -> "Colores"
}

private fun boardLabel(boardType: String?): String = when (boardType) {
    "kilter" -> "Kilter Board"
    "moonboard" -> "MoonBoard"
    "tension" -> "Tension"
    "shiny_wall" -> "Shiny Wall"
    else -> "Otra placa"
}

private fun gradeColor(hex: String?): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(ChalkinMuted)
