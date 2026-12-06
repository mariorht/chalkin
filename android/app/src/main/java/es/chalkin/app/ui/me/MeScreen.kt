package es.chalkin.app.ui.me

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Logout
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
import es.chalkin.app.BuildConfig
import es.chalkin.app.R
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange

@Composable
fun MeScreen(
    onOpenSense: () -> Unit,
    onLogout: () -> Unit,
    viewModel: MeViewModel = hiltViewModel(),
) {
    val pending by viewModel.pending.collectAsStateWithLifecycle()
    var confirmLogout by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Text("CHALKIN", style = MaterialTheme.typography.labelMedium, color = ChalkinOrange)
        Text(stringResource(R.string.me_title), style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(24.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(ChalkinOrange.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = viewModel.username?.firstOrNull()?.uppercase() ?: "?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = ChalkinOrange,
                )
            }
            Spacer(Modifier.size(14.dp))
            Column {
                Text(
                    text = viewModel.username ?: "—",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = viewModel.email ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkinMuted,
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        HorizontalDivider(color = ChalkinBorder)

        MenuRow(
            icon = { Icon(Icons.Default.Bluetooth, contentDescription = null, tint = ChalkinOrange) },
            title = stringResource(R.string.me_sense_lab),
            subtitle = "Conectar, calibrar y medir sin sesión",
            action = "Abrir",
            onClick = onOpenSense,
        )
        HorizontalDivider(color = ChalkinBorder)
        MenuRow(
            icon = { Icon(Icons.Default.Refresh, contentDescription = null, tint = ChalkinOrange) },
            title = stringResource(R.string.sync_now),
            subtitle = if (pending > 0) stringResource(R.string.sync_pending, pending) else "Todo sincronizado",
            action = "Ahora",
            onClick = viewModel::syncNow,
        )
        HorizontalDivider(color = ChalkinBorder)

        Spacer(Modifier.weight(1f))
        TextButton(
            onClick = { confirmLogout = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.Logout, contentDescription = null, tint = ChalkinMuted)
            Spacer(Modifier.size(6.dp))
            Text(stringResource(R.string.logout), color = ChalkinMuted)
        }
        Text(
            text = "Chalkin ${BuildConfig.VERSION_NAME} · ${BuildConfig.API_BASE_URL}",
            style = MaterialTheme.typography.labelSmall,
            color = ChalkinMuted,
        )
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text(stringResource(R.string.logout)) },
            text = { Text("Se conservarán los datos locales bloqueados hasta que vuelvas a entrar.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLogout = false
                        viewModel.logout()
                        onLogout()
                    }
                ) { Text(stringResource(R.string.logout)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun MenuRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    action: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(Modifier.size(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ChalkinMuted)
        }
        Text(action, color = ChalkinOrange, style = MaterialTheme.typography.labelMedium)
    }
}
