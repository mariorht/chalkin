package es.chalkin.app.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.ui.achievements.AchievementsPreviewSection
import es.chalkin.app.ui.components.Hairline
import es.chalkin.app.ui.components.ProfileAvatar
import es.chalkin.app.ui.feed.FeedRow
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import es.chalkin.app.ui.theme.ChalkinSuccess

@Composable
fun UserProfileScreen(
    onBack: () -> Unit,
    onOpenSession: (Int) -> Unit,
    onOpenSessions: (Int) -> Unit,
    onOpenAchievements: (Int, String?) -> Unit,
    viewModel: UserProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    var confirmRemove by remember { mutableStateOf(false) }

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
                "Perfil",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }

        if (state.loading) {
            Text(
                "Cargando perfil…",
                color = ChalkinMuted,
                modifier = Modifier.padding(vertical = 24.dp),
            )
            return@Column
        }

        val profile = state.profile
        if (profile == null) {
            Text(
                state.error ?: "No se pudo cargar el perfil.",
                color = ChalkinMuted,
                modifier = Modifier.padding(vertical = 24.dp),
            )
            return@Column
        }

        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ProfileAvatar(profile.username, profile.profilePicture, size = 108.dp)
            Spacer(Modifier.height(14.dp))
            Text(
                profile.username,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
            )
            profile.createdAt?.let { createdAt ->
                Text(
                    "Miembro desde " + formatMemberSince(createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkinMuted,
                )
            }
            profile.homeGymName?.let { gym ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Home,
                        contentDescription = null,
                        tint = ChalkinMuted,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        "Gimnasio local: $gym",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChalkinMuted,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            FriendAction(
                status = profile.friendshipStatus,
                busy = state.busy,
                onAdd = viewModel::addFriend,
                onRemove = { confirmRemove = true },
            )
        }

        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            ProfileValue(profile.totalSessions.toString(), "SESIONES")
            ProfileValue(profile.totalSends.toString(), "BLOQUES ÚNICOS")
            ProfileValue(profile.maxGradeLabel ?: "—", "GRADO MÁXIMO")
        }
        Spacer(Modifier.height(18.dp))
        Hairline()
        state.achievements?.let { ach ->
            Spacer(Modifier.height(18.dp))
            AchievementsPreviewSection(
                data = ach,
                onSeeAll = { onOpenAchievements(profile.id, null) },
                onOpenMedal = { key -> onOpenAchievements(profile.id, key) },
            )
            Spacer(Modifier.height(14.dp))
            Hairline()
        }
        Spacer(Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Actividad reciente",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "Ver todas",
                style = MaterialTheme.typography.labelLarge,
                color = ChalkinOrange,
                modifier = Modifier.clickable { onOpenSessions(profile.id) },
            )
        }
        Spacer(Modifier.height(4.dp))
        if (profile.recentSessions.isEmpty()) {
            Text(
                "Todavía no hay actividad.",
                color = ChalkinMuted,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        } else {
            profile.recentSessions.forEach { item ->
                FeedRow(item, onClick = { onOpenSession(item.sessionId) })
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Eliminar amigo") },
            text = { Text("¿Seguro que quieres eliminar a ${state.profile?.username} de tus amigos?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmRemove = false
                        viewModel.removeFriend()
                    },
                ) { Text("Eliminar", color = ChalkinOrange) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemove = false }) { Text("Cancelar") }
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
private fun FriendAction(
    status: String?,
    busy: Boolean,
    onAdd: () -> Unit,
    onRemove: () -> Unit,
) {
    when (status) {
        "accepted" -> OutlinedButton(
            onClick = onRemove,
            enabled = !busy,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, ChalkinBorder),
        ) {
            Text("Eliminar amigo", color = ChalkinInk)
        }
        "pending" -> OutlinedButton(
            onClick = {},
            enabled = false,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, ChalkinBorder),
        ) {
            Text("Solicitud enviada", color = ChalkinMuted)
        }
        else -> Button(
            onClick = onAdd,
            enabled = !busy,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (status == "pending_received") ChalkinSuccess else ChalkinOrange,
            ),
        ) {
            if (busy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = Color.White,
                )
            } else {
                Text(
                    if (status == "pending_received") "Aceptar solicitud" else "Añadir amigo",
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun ProfileValue(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = ChalkinMuted,
            textAlign = TextAlign.Center,
        )
    }
}


private fun formatMemberSince(iso: String): String = runCatching {
    java.time.LocalDateTime.parse(iso).format(
        java.time.format.DateTimeFormatter.ofPattern("MMMM 'de' yyyy", java.util.Locale.forLanguageTag("es"))
    )
}.getOrDefault(iso.take(10))
