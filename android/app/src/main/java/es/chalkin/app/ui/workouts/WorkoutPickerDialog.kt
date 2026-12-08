package es.chalkin.app.ui.workouts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import es.chalkin.app.data.local.WorkoutEntity
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import es.chalkin.app.ui.theme.ChalkinTeal

@Composable
fun WorkoutPickerDialog(
    onDismiss: () -> Unit,
    onStart: (WorkoutEntity) -> Unit,
    viewModel: WorkoutPickerViewModel = hiltViewModel(),
) {
    val workouts by viewModel.workouts.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Entrenamientos") },
        text = {
            Column {
                if (error != null) {
                    Text(error ?: "", color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(8.dp))
                }
                if (workouts.isEmpty()) {
                    Text(
                        "No hay entrenamientos disponibles.",
                        color = ChalkinMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                        items(workouts, key = { it.id }) { workout ->
                            WorkoutPickerRow(
                                workout = workout,
                                blockCount = viewModel.blockCount(workout),
                                onClick = { onStart(workout) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

@Composable
private fun WorkoutPickerRow(
    workout: WorkoutEntity,
    blockCount: Int,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            color = if (workout.isSystem) ChalkinTeal.copy(alpha = .14f)
            else ChalkinOrange.copy(alpha = .14f),
            shape = CircleShape,
        ) {
            Text(
                if (workout.isSystem) "SISTEMA" else "MÍO",
                style = MaterialTheme.typography.labelSmall,
                color = if (workout.isSystem) ChalkinTeal else ChalkinOrange,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            )
        }
        Spacer(Modifier.padding(horizontal = 5.dp))
        Column(Modifier.weight(1f)) {
            Text(
                workout.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Text(
                "$blockCount bloques · ${minutesLabel(workout.totalSeconds)}",
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
            )
        }
        Text("›", color = ChalkinMuted)
    }
}

private fun minutesLabel(seconds: Int): String {
    val minutes = ((seconds.coerceAtLeast(0) + 30) / 60)
    return if (minutes < 60) "$minutes min" else "${minutes / 60} h ${minutes % 60} min"
}
