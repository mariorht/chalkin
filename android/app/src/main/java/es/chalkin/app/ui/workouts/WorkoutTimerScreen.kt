package es.chalkin.app.ui.workouts

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import es.chalkin.app.ui.theme.ChalkinSuccess
import es.chalkin.app.ui.theme.ChalkinTeal
import es.chalkin.app.workout.TimerStep
import es.chalkin.app.workout.TimerStepKind
import es.chalkin.app.workout.formatTimerClock
import es.chalkin.app.workout.phaseLabel
import es.chalkin.app.workout.title

@Composable
fun WorkoutTimerScreen(
    onBack: () -> Unit,
    onOpenSession: (Long) -> Unit,
    viewModel: WorkoutTimerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val force by viewModel.senseForce.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    var showClose by remember { mutableStateOf(false) }
    val view = LocalView.current
    val context = LocalContext.current
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}

    LaunchedEffect(Unit) {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    BackHandler {
        if (state.finished) onBack() else showClose = true
    }

    if (error != null) {
        AlertDialog(
            onDismissRequest = onBack,
            title = { Text("Entrenamiento") },
            text = { Text(error ?: "") },
            confirmButton = {
                TextButton(onClick = onBack) { Text("Volver") }
            },
        )
        return
    }

    if (state.finished) {
        WorkoutSummary(
            state = state,
            onOpenSession = onOpenSession,
            onBack = {
                viewModel.dismissSummary()
                onBack()
            },
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(timerBackground(state.currentStep?.kind)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { showClose = true }) {
                    Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White)
                }
                Column(Modifier.weight(1f)) {
                    val blockCount = state.workout?.blocks?.size ?: 0
                    Text(
                        state.workout?.name ?: "Entrenamiento",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        maxLines = 1,
                    )
                    Text(
                        "${blockCount} bloque${if (blockCount == 1) "" else "s"}",
                        color = Color.White.copy(alpha = .55f),
                        fontSize = 12.sp,
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            val step = state.currentStep
            Text(
                step?.phaseLabel() ?: "Preparación",
                color = when (step?.kind) {
                    TimerStepKind.WORK -> ChalkinSuccess
                    TimerStepKind.REST, TimerStepKind.SET_REST, TimerStepKind.BLOCK_REST -> ChalkinTeal
                    else -> ChalkinOrange
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (step?.kind == TimerStepKind.PREP) {
                    step.block?.name ?: state.workout?.name ?: "Preparación"
                } else {
                    step?.title() ?: "—"
                },
                color = Color.White,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )

            val clock = formatTimerClock(state.remainingMs)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    clock.first,
                    color = Color.White,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    fontSize = 78.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-3).sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                )
                if (clock.second.isNotBlank()) {
                    Text(
                        clock.second,
                        color = Color.White.copy(alpha = .55f),
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Light,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            Text(
                "A CONTINUACIÓN",
                color = Color.White.copy(alpha = .45f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
            )
            Text(
                nextWorkLabel(state.steps, state.index),
                color = Color.White.copy(alpha = .8f),
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Counter(
                    value = if (step?.isWork == true) "${step.setIndex}/${step.block?.sets ?: 0}" else "—",
                    label = "SERIE",
                )
                Counter(
                    value = if (step?.isWork == true) "${step.repIndex}/${step.block?.reps ?: 0}" else "—",
                    label = "REP",
                )
            }

            Spacer(Modifier.height(18.dp))
            LinearProgressIndicator(
                progress = { state.progress },
                modifier = Modifier.fillMaxWidth().height(5.dp),
                color = ChalkinOrange,
                trackColor = Color.White.copy(alpha = .14f),
            )

            Spacer(Modifier.height(14.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(
                            if (state.senseConnected) ChalkinSuccess else Color.White.copy(alpha = .25f),
                            CircleShape,
                        )
                )
                Text(
                    if (state.senseConnected) {
                        "Chalkin Sense conectado" + if (force > 0.5) " · ${"%.1f".format(force)} kg" else ""
                    } else {
                        "Chalkin Sense desconectado"
                    },
                    color = Color.White.copy(alpha = .55f),
                    fontSize = 12.sp,
                )
            }

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ControlButton(label = "Bloque", onClick = viewModel::skipBlock)
                ControlButton(label = "Rep", onClick = viewModel::skip)
                IconButton(
                    onClick = viewModel::toggle,
                    modifier = Modifier
                        .size(82.dp)
                        .background(ChalkinOrange, CircleShape),
                ) {
                    Icon(
                        if (state.running) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (state.running) "Pausar" else "Empezar",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp),
                    )
                }
                IconButton(
                    onClick = { viewModel.finish(aborted = true) },
                    modifier = Modifier
                        .size(58.dp)
                        .background(Color.White.copy(alpha = .08f), CircleShape),
                ) {
                    Icon(Icons.Default.Stop, contentDescription = "Terminar", tint = Color.White)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showClose) {
        AlertDialog(
            onDismissRequest = { showClose = false },
            title = { Text("¿Terminar el entrenamiento?") },
            text = { Text("Se guardarán los bloques completados hasta ahora.") },
            confirmButton = {
                TextButton(onClick = {
                    showClose = false
                    viewModel.finish(aborted = true)
                }) { Text("Terminar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClose = false }) { Text("Seguir") }
            },
        )
    }
}

private fun timerBackground(kind: TimerStepKind?): Color = when (kind) {
    TimerStepKind.WORK -> Color(0xFF0E2A1A)
    TimerStepKind.REST,
    TimerStepKind.SET_REST,
    TimerStepKind.BLOCK_REST,
    -> Color(0xFF0A2230)
    TimerStepKind.PREP -> Color(0xFF2A1C0C)
    else -> ChalkinInk
}

@Composable
private fun Counter(value: String, label: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .background(Color.White.copy(alpha = .06f), RoundedCornerShape(12.dp))
            .padding(horizontal = 24.dp, vertical = 10.dp),
    ) {
        Text(value, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Color.White.copy(alpha = .45f), fontSize = 9.sp, letterSpacing = 1.2.sp)
    }
}

@Composable
private fun ControlButton(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = CircleShape,
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .2f)),
        modifier = Modifier.size(58.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
    ) {
        Text(label, color = Color.White, fontSize = 10.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun WorkoutSummary(
    state: es.chalkin.app.workout.WorkoutTimerState,
    onOpenSession: (Long) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChalkinInk)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            if (state.aborted) "Entrenamiento interrumpido" else "Entrenamiento completado",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            state.workout?.name.orEmpty(),
            color = Color.White.copy(alpha = .7f),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            if (state.saving) {
                "Guardando la sesión…"
            } else {
                "Sesión guardada. Sigue abierta para que la cierres cuando quieras."
            },
            color = Color.White.copy(alpha = .55f),
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = { state.sessionLocalId?.let(onOpenSession) },
            enabled = state.sessionLocalId != null && !state.saving,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
        ) { Text("Ver sesión", fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(12.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .2f)),
        ) { Text("Volver", color = Color.White) }
    }
}

private fun nextWorkLabel(steps: List<TimerStep>, index: Int): String {
    val next = steps.drop(index + 1).firstOrNull { it.kind == TimerStepKind.WORK }
        ?: return "Último bloque"
    val block = next.block
    return "${block?.name ?: "Trabajo"} · ${next.setIndex}/${block?.sets ?: 0} · ${next.repIndex}/${block?.reps ?: 0}"
}
