package es.chalkin.app.ui.admin

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.data.remote.AdminUserDto
import es.chalkin.app.data.remote.CompetitionDto
import es.chalkin.app.data.remote.GymDto
import es.chalkin.app.ui.components.Hairline
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import es.chalkin.app.ui.theme.ChalkinSuccess
import es.chalkin.app.ui.theme.ChalkinTeal

@Composable
fun AdminScreen(
    onBack: () -> Unit,
    viewModel: AdminViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var pendingCompetition by remember { mutableStateOf<CompetitionDto?>(null) }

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
                "Administración",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }

        if (state.loading) {
            Text("Cargando…", color = ChalkinMuted, modifier = Modifier.padding(vertical = 24.dp))
            return@Column
        }
        if (!state.authorized) {
            Text(
                "Esta sección es solo para administradores.",
                color = ChalkinMuted,
                modifier = Modifier.padding(vertical = 24.dp),
            )
            return@Column
        }

        Spacer(Modifier.height(8.dp))
        InvitationSection(state.invitationLink, onGenerate = viewModel::generateInvitation) { link ->
            clipboard.setText(AnnotatedString(link))
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, link)
            }
            context.startActivity(Intent.createChooser(intent, "Compartir invitación"))
        }

        SectionTitle("Usuarios")
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = state.userQuery,
                onValueChange = viewModel::loadUsers,
                label = { Text("Buscar por usuario o email") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { viewModel.loadUsers(state.userQuery) },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ChalkinTeal),
            ) { Text("Buscar") }
        }
        Spacer(Modifier.height(8.dp))
        state.users.forEach { user ->
            AdminUserRow(user) {
                viewModel.generateReset(user)
            }
        }

        state.resetLink?.let { link ->
            Spacer(Modifier.height(12.dp))
            Surface(
                color = ChalkinTeal.copy(alpha = 0.08f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        "Enlace de reseteo para ${state.resetEmail.orEmpty()}",
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(link, color = ChalkinMuted, fontSize = 12.sp)
                    state.resetSubject?.let {
                        Spacer(Modifier.height(8.dp))
                        Text("Asunto: $it", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    state.resetBody?.let {
                        Spacer(Modifier.height(4.dp))
                        Text(it, color = ChalkinMuted, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { clipboard.setText(AnnotatedString(link)) },
                            shape = RoundedCornerShape(8.dp),
                        ) { Text("Copiar") }
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, link)
                                }
                                context.startActivity(Intent.createChooser(intent, "Compartir enlace"))
                            },
                            shape = RoundedCornerShape(8.dp),
                        ) { Text("Compartir") }
                    }
                }
            }
        }

        SectionTitle("Gimnasios")
        state.gyms.forEach { gym ->
            GymAdminRow(
                gym = gym,
                busy = state.updatingGymId == gym.id,
                onToggle = { viewModel.toggleGym(gym) },
            )
        }

        SectionTitle("Ligas")
        state.competitions.forEach { competition ->
            CompetitionAdminRow(
                competition = competition,
                onEdit = { viewModel.editCompetition(competition) },
                onDelete = { pendingCompetition = competition },
            )
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = viewModel::openNewCompetition,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, ChalkinBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("+ Nueva liga", color = ChalkinOrange, fontWeight = FontWeight.Bold)
        }

        if (state.formVisible) {
            Spacer(Modifier.height(16.dp))
            CompetitionForm(state, viewModel)
        }
        Spacer(Modifier.height(30.dp))
    }

    pendingCompetition?.let { competition ->
        AlertDialog(
            onDismissRequest = { pendingCompetition = null },
            title = { Text("Borrar liga") },
            text = { Text("¿Seguro que quieres borrar \"${competition.name}\"? Se perderán sus puntos.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCompetition(competition)
                        pendingCompetition = null
                    },
                ) { Text("Borrar", color = ChalkinOrange) }
            },
            dismissButton = {
                TextButton(onClick = { pendingCompetition = null }) { Text("Cancelar") }
            },
        )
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

@Composable
private fun InvitationSection(
    link: String?,
    onGenerate: () -> Unit,
    onShare: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    SectionTitle("Invitaciones")
    Text(
        "Genera un enlace para que alguien pueda registrarse.",
        style = MaterialTheme.typography.bodySmall,
        color = ChalkinMuted,
    )
    Spacer(Modifier.height(8.dp))
    if (link == null) {
        OutlinedButton(
            onClick = onGenerate,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, ChalkinBorder),
        ) { Text("Generar invitación", color = ChalkinOrange) }
    } else {
        Surface(
            color = ChalkinOrange.copy(alpha = 0.08f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(14.dp)) {
                Text(link, color = ChalkinMuted, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Text("Válido durante 24 horas", color = ChalkinMuted, fontSize = 11.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { clipboard.setText(AnnotatedString(link)) },
                        shape = RoundedCornerShape(8.dp),
                    ) { Text("Copiar") }
                    OutlinedButton(
                        onClick = { onShare(link) },
                        shape = RoundedCornerShape(8.dp),
                    ) { Text("Compartir") }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Spacer(Modifier.height(20.dp))
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = ChalkinInk,
    )
    Spacer(Modifier.height(8.dp))
    Hairline()
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun AdminUserRow(user: AdminUserDto, onReset: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(user.username, fontWeight = FontWeight.SemiBold)
                if (user.isAdmin) {
                    Spacer(Modifier.width(6.dp))
                    Surface(color = ChalkinOrange.copy(alpha = 0.14f), shape = CircleShape) {
                        Text(
                            "admin",
                            color = ChalkinOrange,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Text(user.email, style = MaterialTheme.typography.bodySmall, color = ChalkinMuted)
        }
        OutlinedButton(onClick = onReset, shape = RoundedCornerShape(8.dp)) {
            Text("Enlace", fontSize = 12.sp)
        }
    }
    Hairline()
}

@Composable
private fun GymAdminRow(gym: GymDto, busy: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(gym.name, fontWeight = FontWeight.SemiBold)
            Text(
                if (gym.isVerified) "Verificado" else "Sin verificar",
                style = MaterialTheme.typography.bodySmall,
                color = if (gym.isVerified) ChalkinSuccess else ChalkinMuted,
            )
        }
        OutlinedButton(onClick = onToggle, enabled = !busy, shape = RoundedCornerShape(8.dp)) {
            Text(if (gym.isVerified) "Quitar" else "Verificar", fontSize = 12.sp)
        }
    }
    Hairline()
}

@Composable
private fun CompetitionAdminRow(
    competition: CompetitionDto,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(competition.name, fontWeight = FontWeight.SemiBold)
            Text(
                "${competition.startDate} – ${competition.endDate} · ${competition.status}",
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
            )
        }
        IconButton(onClick = onEdit) {
            Icon(Icons.Default.Edit, contentDescription = "Editar liga", tint = ChalkinMuted)
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = "Borrar liga", tint = ChalkinMuted)
        }
    }
    Hairline()
}

@Composable
private fun CompetitionForm(state: AdminUiState, viewModel: AdminViewModel) {
    var gymMenu by remember { mutableStateOf(false) }
    var statusMenu by remember { mutableStateOf(false) }
    val gymName = state.gyms.firstOrNull { it.id == state.formGymId }?.name ?: "Elegir gimnasio"

    Surface(
        color = Color(0xFFF9FAFB),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ChalkinBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                if (state.editingId == null) "Nueva liga" else "Editar liga",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = state.formName,
                onValueChange = viewModel::setFormName,
                label = { Text("Nombre") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = state.formDescription,
                onValueChange = viewModel::setFormDescription,
                label = { Text("Descripción (opcional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Box {
                OutlinedButton(
                    onClick = { gymMenu = true },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, ChalkinBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(gymName, color = ChalkinInk, modifier = Modifier.weight(1f))
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                }
                DropdownMenu(expanded = gymMenu, onDismissRequest = { gymMenu = false }) {
                    state.gyms.forEach { gym ->
                        DropdownMenuItem(
                            text = { Text(gym.name) },
                            onClick = {
                                viewModel.setFormGym(gym.id)
                                gymMenu = false
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.formStart,
                    onValueChange = viewModel::setFormStart,
                    label = { Text("Inicio (AAAA-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = state.formEnd,
                    onValueChange = viewModel::setFormEnd,
                    label = { Text("Fin (AAAA-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Box {
                OutlinedButton(
                    onClick = { statusMenu = true },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, ChalkinBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(statusLabel(state.formStatus), color = ChalkinInk, modifier = Modifier.weight(1f))
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                }
                DropdownMenu(expanded = statusMenu, onDismissRequest = { statusMenu = false }) {
                    listOf("active" to "Activa", "draft" to "Borrador", "finished" to "Finalizada")
                        .forEach { (value, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    viewModel.setFormStatus(value)
                                    statusMenu = false
                                },
                            )
                        }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text("Puntos por grado", fontWeight = FontWeight.SemiBold)
            if (state.formGrades.isEmpty()) {
                Text(
                    "Elige un gimnasio para cargar sus grados.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkinMuted,
                )
            } else {
                state.formGrades.forEach { grade ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .background(parseColor(grade.colorHex), CircleShape),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(grade.label, modifier = Modifier.weight(1f), fontSize = 13.sp)
                        OutlinedTextField(
                            value = state.formPoints[grade.id].orEmpty(),
                            onValueChange = { viewModel.setPoints(grade.id, it) },
                            singleLine = true,
                            modifier = Modifier.width(84.dp),
                        )
                    }
                }
            }

            if (state.formTotalWeeks > 0) {
                Spacer(Modifier.height(12.dp))
                Text("Semanas de descanso", fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    (1..state.formTotalWeeks).forEach { week ->
                        FilterChip(
                            selected = week in state.formRestWeeks,
                            onClick = { viewModel.toggleRestWeek(week) },
                            label = { Text("S$week") },
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = viewModel::saveCompetition,
                    enabled = !state.saving,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
                ) {
                    if (state.saving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                    } else {
                        Text("Guardar")
                    }
                }
                OutlinedButton(
                    onClick = viewModel::closeCompetitionForm,
                    enabled = !state.saving,
                    shape = RoundedCornerShape(8.dp),
                ) { Text("Cancelar") }
            }
        }
    }
}

private fun statusLabel(value: String): String = when (value) {
    "draft" -> "Borrador"
    "finished" -> "Finalizada"
    else -> "Activa"
}

private fun parseColor(hex: String?): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(ChalkinMuted)
