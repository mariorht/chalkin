package es.chalkin.app.ui.me

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import es.chalkin.app.BuildConfig
import es.chalkin.app.data.remote.FeedItemDto
import es.chalkin.app.ui.achievements.AchievementsPreviewSection
import es.chalkin.app.ui.components.GradientAvatar
import es.chalkin.app.ui.components.Hairline
import es.chalkin.app.ui.components.SectionKicker
import es.chalkin.app.ui.feed.FeedRow
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun MeScreen(
    onOpenSense: () -> Unit,
    onOpenSessions: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenSession: (Long) -> Unit,
    onOpenAchievements: (String?) -> Unit,
    viewModel: MeViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val pending by viewModel.pending.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val profile = state.profile
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose {}
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val picture = profile?.profilePicture ?: viewModel.profilePicture
            Box(
                modifier = Modifier.size(108.dp).clip(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (picture != null) {
                    AsyncImage(
                        model = mediaUrl(picture),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    GradientAvatar(viewModel.username ?: "?", size = 108.dp)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = viewModel.username ?: "—",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
            )
            profile?.homeGymName?.let { gym ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Home,
                        contentDescription = null,
                        tint = ChalkinMuted,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Gimnasio local: $gym",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChalkinMuted,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onEditProfile,
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ChalkinBorder),
            ) {
                Text("Editar perfil", color = ChalkinInk, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(26.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            ProfileStat(
                (profile?.totalSessions ?: state.localSessions).toString(),
                "SESIONES",
            )
            ProfileStat(
                (profile?.totalSends ?: state.localBlocks).toString(),
                "BLOQUES ÚNICOS",
            )
            ProfileStat(
                profile?.maxGradeLabel ?: "—",
                "GRADO MÁXIMO",
            )
        }
        Spacer(Modifier.height(18.dp))
        Hairline()

        if (state.isAdmin) {
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onOpenAdmin,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ChalkinOrange),
            ) {
                Icon(Icons.Default.Settings, contentDescription = null, tint = ChalkinOrange)
                Spacer(Modifier.width(6.dp))
                Text("Administración", color = ChalkinOrange, fontWeight = FontWeight.Bold)
            }
        }

        state.achievements?.let { ach ->
            Spacer(Modifier.height(18.dp))
            AchievementsPreviewSection(
                data = ach,
                onSeeAll = { onOpenAchievements(null) },
                onOpenMedal = { key -> onOpenAchievements(key) },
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
                modifier = Modifier
                    .clickable(onClick = onOpenSessions)
                    .padding(8.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        val recent = profile?.recentSessions.orEmpty()
        if (recent.isEmpty()) {
            Text(
                state.error ?: "Todavía no hay actividad.",
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        } else {
            recent.forEach { item ->
                FeedRow(
                    item = item,
                    onClick = {
                        viewModel.openSession(item.sessionId) { localId ->
                            onOpenSession(localId)
                        }
                    },
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        SectionKicker("Herramientas")
        if (state.isAdmin) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onOpenSense,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ChalkinBorder),
            ) {
                Icon(Icons.Default.Bluetooth, contentDescription = null, tint = ChalkinOrange)
                Spacer(Modifier.width(6.dp))
                Text("Laboratorio Chalkin Sense")
            }
            Spacer(Modifier.height(8.dp))
        }
        OutlinedButton(
            onClick = viewModel::generateInvitation,
            enabled = !state.invitationBusy,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, ChalkinBorder),
        ) {
            Icon(Icons.Default.PersonAdd, contentDescription = null, tint = ChalkinOrange)
            Spacer(Modifier.width(6.dp))
            Text("Invitar a un amigo", color = ChalkinInk)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                val intent = android.content.Intent(
                    android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse(
                        BuildConfig.API_BASE_URL.trimEnd('/') + "/support"
                    ),
                )
                context.startActivity(intent)
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, ChalkinBorder),
        ) {
            Icon(Icons.Default.Info, contentDescription = null, tint = ChalkinMuted)
            Spacer(Modifier.width(6.dp))
            Text("Soporte y ayuda", color = ChalkinInk)
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = viewModel::syncNow,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(if (pending > 0) "Sincronizar ($pending)" else "Sincronizar ahora")
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Chalkin ${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.labelSmall,
            color = ChalkinMuted,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
    }
    state.invitationLink?.let { link ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = viewModel::clearInvitation,
            title = { Text("Invitación generada") },
            text = {
                Column {
                    Text(
                        "Comparte este enlace para que alguien pueda registrarse:",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        link,
                        style = MaterialTheme.typography.bodySmall,
                        color = ChalkinMuted,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { clipboard.setText(AnnotatedString(link)) },
                            shape = RoundedCornerShape(8.dp),
                        ) { Text("Copiar") }
                        OutlinedButton(
                            onClick = {
                                val intent = android.content.Intent(
                                    android.content.Intent.ACTION_SEND,
                                ).apply {
                                    type = "text/plain"
                                    putExtra(android.content.Intent.EXTRA_TEXT, link)
                                }
                                context.startActivity(
                                    android.content.Intent.createChooser(
                                        intent,
                                        "Compartir invitación",
                                    )
                                )
                            },
                            shape = RoundedCornerShape(8.dp),
                        ) { Text("Compartir") }
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = viewModel::clearInvitation,
                ) { Text("Cerrar") }
            },
        )
    }
}

@Composable
private fun ProfileStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.displayMedium,
            color = ChalkinInk,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = ChalkinMuted)
    }
}



private fun mediaUrl(path: String): String {
    if (path.startsWith("http")) return path
    return BuildConfig.API_BASE_URL.trimEnd('/') + "/" + path.trimStart('/')
}
