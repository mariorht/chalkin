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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.R
import es.chalkin.app.data.local.GradeEntity
import es.chalkin.app.data.local.GymEntity
import es.chalkin.app.ui.components.GradeDot
import es.chalkin.app.ui.components.Hairline
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import es.chalkin.app.ui.theme.ChalkinSuccess

private val SessionIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "ClimbSession",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(20.57f, 14.86f)
            lineTo(22f, 13.43f)
            lineTo(20.57f, 12f)
            lineTo(17f, 15.57f)
            lineTo(8.43f, 7f)
            lineTo(12f, 3.43f)
            lineTo(10.57f, 2f)
            lineTo(9.14f, 3.43f)
            lineTo(7.71f, 2f)
            lineTo(5.57f, 4.14f)
            lineTo(4.14f, 2.71f)
            lineTo(2.71f, 4.14f)
            lineToRelative(1.43f, 1.43f)
            lineTo(2f, 7.71f)
            lineToRelative(1.43f, 1.43f)
            lineTo(2f, 10.57f)
            lineTo(3.43f, 12f)
            lineTo(7f, 8.43f)
            lineTo(15.57f, 17f)
            lineTo(12f, 20.57f)
            lineTo(13.43f, 22f)
            lineToRelative(1.43f, -1.43f)
            lineTo(16.29f, 22f)
            lineToRelative(2.14f, -2.14f)
            lineTo(19.86f, 21.29f)
            lineToRelative(1.43f, -1.43f)
            lineToRelative(-1.43f, -1.43f)
            lineTo(22f, 16.29f)
            close()
        }
    }.build()
}

@Composable
fun GymsScreen(
    onOpenSession: (Long) -> Unit,
    onNewGym: () -> Unit,
    onEditGym: (Int) -> Unit,
    viewModel: GymsViewModel = hiltViewModel(),
) {
    val gyms by viewModel.gyms.collectAsStateWithLifecycle()
    val started by viewModel.startedSession.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val updatingGymId by viewModel.updatingGymId.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()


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
                onClick = onNewGym,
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
                        boardsFlow = viewModel.boards(gym.id),
                        onStart = { viewModel.startSession(gym.id) },
                        onEdit = { onEditGym(gym.id) },
                        isAdmin = isAdmin,
                        updating = updatingGymId == gym.id,
                        onToggleVerification = { viewModel.toggleVerification(gym) },
                    )
                }
            }
        }
    }

    error?.let {
        AlertDialog(
            onDismissRequest = viewModel::clearError,
            title = { Text("Verificación") },
            text = { Text(it) },
            confirmButton = {
                TextButton(onClick = viewModel::clearError) { Text("Entendido") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GymSection(
    gym: GymEntity,
    gradesFlow: kotlinx.coroutines.flow.Flow<List<GradeEntity>>,
    boardsFlow: kotlinx.coroutines.flow.Flow<List<es.chalkin.app.data.local.GymBoardEntity>>,
    onStart: () -> Unit,
    onEdit: () -> Unit,
    isAdmin: Boolean,
    updating: Boolean,
    onToggleVerification: () -> Unit,
) {
    val grades by gradesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val boards by boardsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
        Surface(
            color = if (gym.isVerified) ChalkinSuccess.copy(alpha = 0.12f)
            else ChalkinOrange.copy(alpha = 0.12f),
            shape = CircleShape,
        ) {
            Text(
                if (gym.isVerified) "VERIFICADO" else "SIN VERIFICAR",
                style = MaterialTheme.typography.labelSmall,
                color = if (gym.isVerified) ChalkinSuccess else ChalkinOrange,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            gym.name,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(10.dp))
        Hairline()
        Spacer(Modifier.height(12.dp))
        gym.location?.let {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Place,
                    contentDescription = null,
                    tint = ChalkinMuted,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkinMuted,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(14.dp))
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
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Hairline()
            Spacer(Modifier.height(10.dp))
        }

        val facilities = buildList {
            if (gym.hasRope) add("Cuerda")
            boards.forEach { add(boardLabel(it.boardType)) }
        }
        if (facilities.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                facilities.forEach { facility ->
                    Surface(
                        color = Color(0xFFF3F4F6),
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            facility,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ChalkinInk,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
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
                Icon(SessionIcon, contentDescription = null, tint = ChalkinInk, modifier = Modifier.size(18.dp))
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
        if (isAdmin) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onToggleVerification,
                enabled = !updating,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (gym.isVerified) Color(0xFFEF4444).copy(alpha = .4f) else ChalkinBorder,
                ),
            ) {
                Icon(
                    Icons.Default.Verified,
                    contentDescription = null,
                    tint = if (gym.isVerified) Color(0xFFEF4444) else ChalkinMuted,
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    if (gym.isVerified) "Quitar verificado" else "Verificar gimnasio",
                    color = if (gym.isVerified) Color(0xFFEF4444) else ChalkinInk,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = ChalkinBorder, thickness = 6.dp)
    }
}

private fun boardLabel(boardType: String): String = when (boardType) {
    "kilter" -> "Kilter Board"
    "moonboard" -> "MoonBoard"
    "tension" -> "Tension"
    "shiny_wall" -> "Shiny Wall"
    "quantum" -> "Quantum Board"
    else -> "Otra placa"
}
