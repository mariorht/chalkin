package es.chalkin.app.ui.auth

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.BuildConfig
import es.chalkin.app.R
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange

@Composable
fun LoginScreen(
    onLoggedIn: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current
    DisposableEffect(Unit) {
        val activity = context as? Activity
        val controller = activity?.let { WindowCompat.getInsetsController(it.window, view) }
        val previous = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = true
        onDispose {
            if (controller != null && previous != null) {
                controller.isAppearanceLightStatusBars = previous
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF7F7F7)),
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 24.dp, top = 34.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.chalkin_logo),
                contentDescription = null,
                modifier = Modifier.size(38.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "Chalkin",
                style = MaterialTheme.typography.headlineMedium,
                color = ChalkinOrange,
                fontWeight = FontWeight.ExtraBold,
            )
        }

        Surface(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            color = Color.White,
            shape = RoundedCornerShape(16.dp),
            shadowElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Bienvenido",
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Inicia sesión para registrar tus encadenados",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkinMuted,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(26.dp))

                FieldLabel(stringResource(R.string.login_email))
                OutlinedTextField(
                    value = state.email,
                    onValueChange = viewModel::setEmail,
                    placeholder = { Text("tu@email.com") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(14.dp))
                FieldLabel(stringResource(R.string.login_password))
                OutlinedTextField(
                    value = state.password,
                    onValueChange = viewModel::setPassword,
                    placeholder = { Text("••••••••") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        "He olvidado mi contraseña",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChalkinOrange,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable(enabled = !state.loading) {
                                viewModel.openForgotPassword()
                            }
                            .padding(vertical = 4.dp),
                    )
                }

                state.error?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(Modifier.height(22.dp))
                Button(
                    onClick = { viewModel.login(onLoggedIn) },
                    enabled = !state.loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
                ) {
                    if (state.loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                    } else {
                        Text("Iniciar Sesión", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f).height(1.dp).background(ChalkinBorder))
                    Text(
                        "o",
                        style = MaterialTheme.typography.bodySmall,
                        color = ChalkinMuted,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                    Box(Modifier.weight(1f).height(1.dp).background(ChalkinBorder))
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.Center) {
                    Text(
                        "¿No tienes cuenta? ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChalkinMuted,
                    )
                    Text(
                        "Regístrate",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChalkinOrange,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            val base = BuildConfig.API_BASE_URL.trimEnd('/')
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("$base/register"))
                            context.startActivity(intent)
                        },
                    )
                }
            }
        }

        if (state.forgotVisible) {
            ForgotPasswordDialog(
                state = state,
                onEmailChange = viewModel::setForgotEmail,
                onSend = viewModel::sendForgotPassword,
                onDismiss = viewModel::dismissForgotPassword,
            )
        }
    }
}

@Composable
private fun ForgotPasswordDialog(
    state: LoginUiState,
    onEmailChange: (String) -> Unit,
    onSend: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!state.forgotLoading) onDismiss() },
        title = { Text("Recuperar contraseña") },
        text = {
            Column {
                if (state.forgotMessage != null) {
                    Text(
                        state.forgotMessage,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    Text(
                        "Escribe tu email y te enviaremos un enlace para restablecerla.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChalkinMuted,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = state.forgotEmail,
                        onValueChange = onEmailChange,
                        placeholder = { Text("tu@email.com") },
                        singleLine = true,
                        enabled = !state.forgotLoading,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Done,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    state.forgotError?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (state.forgotMessage != null) {
                TextButton(onClick = onDismiss) {
                    Text("Entendido", color = ChalkinOrange)
                }
            } else {
                Button(
                    onClick = onSend,
                    enabled = !state.forgotLoading && state.forgotEmail.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
                ) {
                    if (state.forgotLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                    } else {
                        Text("Enviar enlace", fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        dismissButton = {
            if (state.forgotMessage == null) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !state.forgotLoading,
                ) {
                    Text("Cancelar")
                }
            }
        },
    )
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
    )
}
