package es.chalkin.app.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import es.chalkin.app.BuildConfig
import es.chalkin.app.ui.components.GradientAvatar
import es.chalkin.app.ui.components.Hairline
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import es.chalkin.app.ui.update.UpdateViewModel

@Composable
fun ProfileEditScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onLoggedOut: () -> Unit,
    onOpenAdmin: () -> Unit,
    viewModel: ProfileEditViewModel = hiltViewModel(),
    updateViewModel: UpdateViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val update by updateViewModel.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var gymMenu by remember { mutableStateOf(false) }
    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) viewModel.uploadPicture(context, uri)
    }

    LaunchedEffect(state.saved) {
        if (state.saved && !state.passwordChanged) onSaved()
    }
    LaunchedEffect(state.deleted) {
        if (state.deleted) onLoggedOut()
    }
    LaunchedEffect(state.stravaAuthUrl) {
        state.stravaAuthUrl?.let { url ->
            es.chalkin.app.ui.components.openSafeExternalUrl(context, url)
            viewModel.consumeStravaAuthUrl()
        }
    }
    LifecycleResumeEffect(Unit) {
        viewModel.refreshStravaStatus()
        onPauseOrDispose {}
    }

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
                "Editar perfil",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(10.dp))

        if (state.isAdmin) {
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
            Spacer(Modifier.height(14.dp))
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(104.dp).clip(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                val picture = state.profilePicture
                if (picture != null) {
                    AsyncImage(
                        model = fullUrl(picture),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    GradientAvatar(state.username.ifBlank { "?" }, size = 104.dp)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
                OutlinedButton(
                    onClick = { pickImage.launch("image/*") },
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ChalkinBorder),
                ) {
                    Text("Cambiar foto", color = ChalkinOrange, fontWeight = FontWeight.SemiBold)
                }
                if (state.profilePicture != null) {
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = viewModel::removePicture) {
                        Text("Quitar", color = ChalkinMuted)
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Hairline()
        Spacer(Modifier.height(18.dp))

        Text(
            "Información",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = state.username,
            onValueChange = viewModel::setUsername,
            label = { Text("Nombre de usuario") },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = state.email,
            onValueChange = viewModel::setEmail,
            label = { Text("Email") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))

        Box {
            OutlinedButton(
                onClick = { gymMenu = true },
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ChalkinBorder),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Text(
                    state.gyms.firstOrNull { it.id == state.homeGymId }?.name ?: "Sin gimnasio",
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = ChalkinMuted)
            }
            DropdownMenu(expanded = gymMenu, onDismissRequest = { gymMenu = false }) {
                DropdownMenuItem(
                    text = { Text("Sin gimnasio") },
                    onClick = {
                        viewModel.setHomeGym(null)
                        gymMenu = false
                    },
                )
                state.gyms.forEach { gym ->
                    DropdownMenuItem(
                        text = { Text(gym.name) },
                        onClick = {
                            viewModel.setHomeGym(gym.id)
                            gymMenu = false
                        },
                    )
                }
            }
        }
        Text(
            "Tu gimnasio habitual para acceso rápido",
            style = MaterialTheme.typography.bodySmall,
            color = ChalkinMuted,
            modifier = Modifier.padding(top = 6.dp, start = 4.dp),
        )

        Spacer(Modifier.height(22.dp))
        Hairline()
        Spacer(Modifier.height(18.dp))

        Text(
            "Cambiar contraseña",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = state.currentPassword,
            onValueChange = viewModel::setCurrentPassword,
            label = { Text("Contraseña actual") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Next,
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = state.newPassword,
            onValueChange = viewModel::setNewPassword,
            label = { Text("Nueva contraseña") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        state.error?.let {
            Spacer(Modifier.height(12.dp))
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Spacer(Modifier.height(22.dp))
        Button(
            onClick = viewModel::save,
            enabled = !state.saving,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
        ) {
            if (state.saving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = androidx.compose.ui.graphics.Color.White,
                )
            } else {
                Text("Guardar cambios", fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(22.dp))
        Hairline()
        Spacer(Modifier.height(18.dp))
        Text(
            "Strava",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (state.stravaConnected) "Cuenta conectada." else "Conecta Strava para subir tus sesiones.",
            style = MaterialTheme.typography.bodySmall,
            color = ChalkinMuted,
        )
        Spacer(Modifier.height(10.dp))
        if (state.stravaConnected) {
            OutlinedButton(
                onClick = viewModel::disconnectStrava,
                enabled = !state.stravaBusy,
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ChalkinBorder),
            ) {
                Text("Desconectar Strava", color = ChalkinInk)
            }
        } else {
            OutlinedButton(
                onClick = viewModel::connectStrava,
                enabled = !state.stravaBusy,
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, ChalkinOrange),
            ) {
                Text("Conectar Strava", color = ChalkinOrange, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(28.dp))
        Hairline()
        Spacer(Modifier.height(18.dp))
        Text(
            "Eliminar cuenta",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = androidx.compose.ui.graphics.Color(0xFFDC2626),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Borra tu cuenta y todos tus datos. Esta acción no se puede deshacer.",
            style = MaterialTheme.typography.bodySmall,
            color = ChalkinMuted,
        )
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { showDeleteDialog = true },
            shape = RoundedCornerShape(10.dp),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                androidx.compose.ui.graphics.Color(0xFFDC2626),
            ),
        ) {
            Text(
                "Eliminar mi cuenta",
                color = androidx.compose.ui.graphics.Color(0xFFDC2626),
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(24.dp))
        Hairline()
        Spacer(Modifier.height(18.dp))
        Text(
            "Versión",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Chalkin ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            style = MaterialTheme.typography.bodySmall,
            color = ChalkinMuted,
        )
        Spacer(Modifier.height(8.dp))
        when {
            update.checking -> Text(
                "Buscando actualizaciones…",
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
            )
            update.available != null -> {
                val release = update.available
                Text(
                    "Nueva versión ${release?.versionName} disponible.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkinOrange,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = updateViewModel::openDialog,
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ChalkinOrange),
                ) {
                    Text("Ver actualización", color = ChalkinOrange)
                }
            }
            update.upToDate -> Text(
                "Estás al día.",
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
            )
            update.error != null -> Text(
                update.error.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
            )
        }
        Spacer(Modifier.height(4.dp))
        TextButton(
            onClick = updateViewModel::checkNow,
            enabled = !update.checking,
        ) {
            Text(
                if (update.checking) "Buscando…" else "Buscar actualización",
                color = ChalkinOrange,
            )
        }
        Spacer(Modifier.height(30.dp))
    }

    if (showDeleteDialog) {
        DeleteAccountDialog(
            deleting = state.deleting,
            error = state.deleteError,
            onDismiss = {
                showDeleteDialog = false
                viewModel.clearDeleteError()
            },
            onConfirm = { password, confirmation ->
                viewModel.deleteAccount(password, confirmation)
            },
        )
    }

    if (state.passwordChanged && state.saved) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Contraseña actualizada") },
            text = { Text("Por seguridad, vuelve a iniciar sesión con tu nueva contraseña.") },
            confirmButton = {
                TextButton(onClick = onLoggedOut) { Text("Entendido") }
            },
        )
    }
}

private fun fullUrl(path: String): String {
    if (path.startsWith("http")) return path
    return BuildConfig.API_BASE_URL.trimEnd('/') + "/" + path.trimStart('/')
}


@Composable
private fun DeleteAccountDialog(
    deleting: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!deleting) onDismiss() },
        title = { Text("Eliminar cuenta") },
        text = {
            Column {
                Text(
                    "Se borrarán tu perfil, sesiones, bloques y datos sociales. " +
                        "Escribe ELIMINAR para confirmar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkinMuted,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Contraseña actual") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = confirmation,
                    onValueChange = { confirmation = it },
                    label = { Text("Escribe ELIMINAR") },
                    singleLine = true,
                )
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(password, confirmation) },
                enabled = !deleting &&
                    password.isNotBlank() &&
                    confirmation.trim().uppercase() == "ELIMINAR",
            ) {
                if (deleting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(
                        "Eliminar",
                        color = androidx.compose.ui.graphics.Color(0xFFDC2626),
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !deleting) { Text("Cancelar") }
        },
    )
}
