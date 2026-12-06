package es.chalkin.app.ui.sense

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.R
import es.chalkin.app.sense.ble.DiscoveredSenseDevice
import es.chalkin.app.sense.ble.SenseConnectionState
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import es.chalkin.app.ui.theme.ChalkinSuccess
import java.util.Locale

@Composable
fun SenseScreen(
    onBack: () -> Unit,
    viewModel: SenseViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissions = viewModel.requiredPermissions()
    var permissionsGranted by remember { mutableStateOf(viewModel.hasPermissions()) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        permissionsGranted = permissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (permissionsGranted) viewModel.scan()
    }

    LaunchedEffect(Unit) {
        permissionsGranted = viewModel.hasPermissions()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Text(
                stringResource(R.string.sense_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ConnectionStatus(state.connection)

            if (!permissionsGranted) {
                Surface(
                    color = ChalkinOrange.copy(alpha = 0.1f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            text = stringResource(R.string.perm_bluetooth),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (permissions.any { it == Manifest.permission.ACCESS_FINE_LOCATION }) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.perm_location),
                                style = MaterialTheme.typography.bodySmall,
                                color = ChalkinMuted,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { permissionLauncher.launch(permissions) },
                            colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
                        ) {
                            Text("Conceder permisos")
                        }
                    }
                }
            } else if (!viewModel.isBluetoothEnabled()) {
                Text(
                    text = "Activa el Bluetooth para conectar con Chalkin Sense.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (state.connection is SenseConnectionState.Connected) {
                ForcePanel(
                    currentKg = state.currentKg,
                    peakKg = state.peakKg,
                    onTare = viewModel::tare,
                    onGetCalibration = viewModel::getCalibration,
                    onCalibrate = viewModel::calibrate,
                    onDisconnect = viewModel::disconnect,
                )
                state.calibration?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = ChalkinMuted,
                    )
                }
            } else {
                Button(
                    onClick = viewModel::scan,
                    enabled = permissionsGranted && !state.scanning,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
                ) {
                    if (state.scanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(stringResource(R.string.sense_scanning))
                    } else {
                        Text(stringResource(R.string.sense_scan))
                    }
                }

                if (state.devices.isEmpty() && !state.scanning) {
                    Text(
                        text = stringResource(R.string.sense_none),
                        style = MaterialTheme.typography.bodySmall,
                        color = ChalkinMuted,
                    )
                } else {
                    state.devices.forEach { device ->
                        DeviceRow(device = device, onConnect = { viewModel.connect(device) })
                    }
                }
            }

            state.error?.let { error ->
                Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(onClick = viewModel::clearError) { Text("Cerrar") }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectionStatus(state: SenseConnectionState) {
    val (label, color) = when (state) {
        is SenseConnectionState.Connected -> "Conectado · ${state.name ?: "Chalkin Sense"}" to ChalkinSuccess
        is SenseConnectionState.Scanning -> "Buscando…" to ChalkinOrange
        is SenseConnectionState.Connecting -> "Conectando…" to ChalkinOrange
        is SenseConnectionState.Failed -> "Error: ${state.message}" to MaterialTheme.colorScheme.error
        SenseConnectionState.Disconnected -> "Desconectado" to ChalkinMuted
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(color = color, shape = CircleShape, modifier = Modifier.size(8.dp)) {}
        Spacer(Modifier.size(8.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = ChalkinMuted)
    }
}

@Composable
private fun ForcePanel(
    currentKg: Double,
    peakKg: Double,
    onTare: () -> Unit,
    onGetCalibration: () -> Unit,
    onCalibrate: () -> Unit,
    onDisconnect: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                text = "FUERZA ACTUAL",
                style = MaterialTheme.typography.labelSmall,
                color = ChalkinMuted,
            )
            Text(
                text = String.format(Locale.US, "%.1f kg", currentKg),
                style = MaterialTheme.typography.displayLarge,
                color = ChalkinOrange,
            )
            Text(
                text = "Pico: ${String.format(Locale.US, "%.1f kg", peakKg)}",
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkinMuted,
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onTare) { Text("TARA") }
                OutlinedButton(onClick = onGetCalibration) { Text("GETCAL") }
                OutlinedButton(onClick = onCalibrate) { Text("CAL 10 kg") }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onDisconnect, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.sense_disconnect))
            }
        }
    }
}

@Composable
private fun DeviceRow(device: DiscoveredSenseDevice, onConnect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(device.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = "${device.address} · ${device.rssi} dBm",
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
            )
        }
        Button(
            onClick = onConnect,
            colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
        ) {
            Text(stringResource(R.string.sense_connect))
        }
    }
    androidx.compose.material3.HorizontalDivider(color = ChalkinBorder)
}
