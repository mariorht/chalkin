package es.chalkin.app.ui.gyms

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.R
import es.chalkin.app.data.local.GradeEntity
import es.chalkin.app.data.local.GymEntity
import es.chalkin.app.ui.components.GradeDot
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange

@Composable
fun GymsScreen(
    onOpenSession: (Long) -> Unit,
    viewModel: GymsViewModel = hiltViewModel(),
) {
    val gyms by viewModel.gyms.collectAsStateWithLifecycle()
    val started by viewModel.startedSession.collectAsStateWithLifecycle()
    var showComingSoon by remember { mutableStateOf(false) }

    LaunchedEffect(started) {
        started?.let {
            viewModel.consumeStartedSession()
            onOpenSession(it)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = { showComingSoon = true },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
            ) {
                Text("+ Nuevo gimnasio", fontWeight = FontWeight.Bold)
            }
        }

        if (gyms.isEmpty()) {
            Text(
                text = stringResource(R.string.gyms_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkinMuted,
                modifier = Modifier.padding(top = 20.dp),
            )
        } else {
            LazyColumn {
                items(gyms, key = { it.id }) { gym ->
                    GymSection(
                        gym = gym,
                        gradesFlow = viewModel.grades(gym.id),
                        onStart = { viewModel.startSession(gym.id) },
                        onEdit = { showComingSoon = true },
                    )
                }
            }
        }
    }

    if (showComingSoon) {
        AlertDialog(
            onDismissRequest = { showComingSoon = false },
            title = { Text("Próximamente") },
            text = { Text("La creación y edición de gimnasios desde la app llegará en una fase posterior. Mientras tanto, puedes hacerlo en la web.") },
            confirmButton = {
                TextButton(onClick = { showComingSoon = false }) { Text("Entendido") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GymSection(
    gym: GymEntity,
    gradesFlow: kotlinx.coroutines.flow.Flow<List<GradeEntity>>,
    onStart: () -> Unit,
    onEdit: () -> Unit,
) {
    val grades by gradesFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
        if (!gym.isVerified) {
            Surface(color = ChalkinOrange.copy(alpha = 0.12f), shape = CircleShape) {
                Text(
                    "SIN VERIFICAR",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkinOrange,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        Text(
            gym.name,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        gym.location?.let {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Place,
                    contentDescription = null,
                    tint = ChalkinMuted,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium, color = ChalkinMuted)
            }
            Spacer(Modifier.height(8.dp))
        }

        if (grades.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                grades.forEach { grade ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GradeDot(grade.colorHex, 10.dp)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            grade.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.Verified,
                contentDescription = null,
                tint = ChalkinMuted,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                "${grades.size} grados",
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onStart,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ChalkinBorder),
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = ChalkinInk)
                Spacer(Modifier.width(5.dp))
                Text("Iniciar sesión", color = ChalkinInk)
            }
            OutlinedButton(
                onClick = onEdit,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ChalkinBorder),
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, tint = ChalkinInk)
                Spacer(Modifier.width(5.dp))
                Text("Editar", color = ChalkinInk)
            }
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = ChalkinBorder, thickness = 6.dp)
    }
}
