package es.chalkin.app.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.R
import es.chalkin.app.data.local.SessionWithAscents
import es.chalkin.app.data.local.SyncState
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinDark
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import es.chalkin.app.ui.theme.ChalkinSuccess
import es.chalkin.app.ui.theme.ChalkinWarning
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(
    onOpenSession: (Long) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val started by viewModel.startedSession.collectAsStateWithLifecycle()
    var showStart by remember { mutableStateOf(false) }

    LaunchedEffect(started) {
        started?.let {
            viewModel.consumeStartedSession()
            onOpenSession(it)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column {
                    Text(
                        text = "CHALKIN",
                        style = MaterialTheme.typography.labelMedium,
                        color = ChalkinOrange,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.home_hello, state.username ?: ""),
                        style = MaterialTheme.typography.headlineLarge,
                    )
                }
                if (state.pending > 0) {
                    Surface(
                        color = ChalkinWarning.copy(alpha = 0.14f),
                        shape = CircleShape,
                        modifier = Modifier.padding(top = 6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.sync_pending, state.pending),
                            style = MaterialTheme.typography.labelMedium,
                            color = ChalkinWarning,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        item {
            val active = state.active
            if (active != null) {
                ActiveSessionCard(
                    session = active,
                    gymName = state.gymName(active.session.gymId),
                    onOpen = { onOpenSession(active.session.localId) },
                )
            } else {
                Button(
                    onClick = { showStart = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.home_start))
                }
            }
        }

        if (state.pending > 0) {
            item {
                TextButton(onClick = viewModel::syncNow) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(R.string.sync_now))
                }
            }
        }

        item {
            Text(
                text = "TU HISTORIAL",
                style = MaterialTheme.typography.labelMedium,
                color = ChalkinMuted,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        if (state.sessions.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.home_no_sessions),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkinMuted,
                )
            }
        } else {
            items(state.sessions, key = { it.session.localId }) { item ->
                SessionRow(
                    item = item,
                    gymName = state.gymName(item.session.gymId),
                    onClick = { onOpenSession(item.session.localId) },
                )
            }
        }
    }

    if (showStart) {
        StartSessionDialog(
            gyms = state.gyms,
            onDismiss = { showStart = false },
            onStartHome = {
                showStart = false
                viewModel.startSession(null)
            },
            onStartGym = { gymId ->
                showStart = false
                viewModel.startSession(gymId)
            },
            onRefresh = viewModel::refresh,
        )
    }
}

@Composable
private fun ActiveSessionCard(
    session: SessionWithAscents,
    gymName: String,
    onOpen: () -> Unit,
) {
    Surface(
        color = ChalkinDark,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(
                text = "EN CURSO",
                style = MaterialTheme.typography.labelSmall,
                color = ChalkinOrange,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = gymName,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
            )
            Text(
                text = registeredLabel(session.ascents.size),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.65f),
            )
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onOpen,
                colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
            ) {
                Text(stringResource(R.string.home_continue))
            }
        }
    }
}

@Composable
private fun SessionRow(
    item: SessionWithAscents,
    gymName: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = formatDate(item.session.date),
                    style = MaterialTheme.typography.labelMedium,
                    color = ChalkinMuted,
                )
                Text(
                    text = gymName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = blocksLabel(item.ascents.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkinMuted,
                )
            }
            SyncBadge(item.session.syncState)
        }
        Spacer(Modifier.height(10.dp))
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
                SyncState.SYNCED -> stringResource(R.string.home_synced)
                SyncState.ERROR -> "Error"
                else -> stringResource(R.string.home_pending)
            },
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun StartSessionDialog(
    gyms: List<es.chalkin.app.data.local.GymEntity>,
    onDismiss: () -> Unit,
    onStartHome: () -> Unit,
    onStartGym: (Int) -> Unit,
    onRefresh: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Empezar sesión") },
        text = {
            Column {
                Text(
                    text = "Elige dónde entrenas. El catálogo está cacheado para poder empezar sin red.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkinMuted,
                )
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = onStartHome, modifier = Modifier.fillMaxWidth()) {
                    Text("Entrenar en casa")
                }
                HorizontalDivider()
                if (gyms.isEmpty()) {
                    Text(
                        text = stringResource(R.string.gyms_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = ChalkinMuted,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                    TextButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text("Descargar gimnasios")
                    }
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(gyms, key = { it.id }) { gym ->
                            TextButton(
                                onClick = { onStartGym(gym.id) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(gym.name, fontWeight = FontWeight.SemiBold)
                                    gym.location?.let {
                                        Text(
                                            it,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ChalkinMuted,
                                        )
                                    }
                                }
                            }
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

private fun blocksLabel(count: Int): String =
    "$count bloque${if (count == 1) "" else "s"}"

private fun registeredLabel(count: Int): String =
    blocksLabel(count) + if (count == 1) " registrado" else " registrados"

private fun formatDate(iso: String): String = runCatching {
    LocalDate.parse(iso).format(
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es"))
    )
}.getOrDefault(iso)
