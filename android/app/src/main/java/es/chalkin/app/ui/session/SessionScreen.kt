package es.chalkin.app.ui.session

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.R
import es.chalkin.app.data.apiMessage
import es.chalkin.app.data.local.AscentStatus
import es.chalkin.app.data.local.GradeEntity
import es.chalkin.app.data.local.LocalAscentEntity
import es.chalkin.app.ui.components.GradeDot
import es.chalkin.app.ui.components.Hairline
import es.chalkin.app.ui.components.SectionHeader
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import es.chalkin.app.ui.theme.ChalkinSuccess
import es.chalkin.app.ui.theme.ChalkinTeal
import es.chalkin.app.ui.workouts.WorkoutPickerDialog
import kotlinx.coroutines.delay
import androidx.compose.material3.Switch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SessionScreen(
    onBack: () -> Unit = {},
    onStartWorkout: (Int) -> Unit = {},
    viewModel: SessionViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val session = state.session
    val active = session?.session?.endedAt == null
    var selectedGrade by remember { mutableStateOf<Int?>(null) }
    var selectedStatus by remember { mutableStateOf(AscentStatus.SEND) }
    var stravaMessage by remember { mutableStateOf<String?>(null) }
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var renameValue by remember { mutableStateOf("") }
    var renameSubtitle by remember { mutableStateOf("") }
    var showExerciseDialog by remember { mutableStateOf(false) }
    var showWorkoutPicker by remember { mutableStateOf(false) }
    val sense by viewModel.senseState.collectAsStateWithLifecycle()
    var editingAscent by remember { mutableStateOf<LocalAscentEntity?>(null) }
    var editingExercise by remember { mutableStateOf<es.chalkin.app.data.local.LocalExerciseEntity?>(null) }
    LaunchedEffect(showExerciseDialog) {
        if (showExerciseDialog) viewModel.clearSenseCapture()
    }
    LaunchedEffect(editingExercise?.localId) {
        if (editingExercise != null) viewModel.clearSenseCapture()
    }
    var showReopen by remember { mutableStateOf(false) }
    var leagueTagged by remember { mutableStateOf(false) }
    var leagueBlock by remember { mutableStateOf("") }
    var selectedDiscipline by remember { mutableStateOf("boulder") }
    var selectedBoard by remember { mutableStateOf<String?>(null) }
    var climbName by remember { mutableStateOf("") }
    var angleText by remember { mutableStateOf("") }
    val league by viewModel.league.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var now by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(active) {
        if (active) {
            while (true) {
                delay(30_000)
                now = System.currentTimeMillis()
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = ChalkinSuccess,
                        shape = CircleShape,
                    ) {
                        Text(
                            text = if (active) "En curso" else "✓ Completada",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    if (active && session != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.AccessTime,
                                contentDescription = null,
                                tint = ChalkinTeal,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            val elapsedSeconds = ((now - session.session.startedAt) / 1000).coerceAtLeast(0)
                            Text(
                                text = String.format(
                                    java.util.Locale.US,
                                    "%02d:%02d",
                                    elapsedSeconds / 60,
                                    elapsedSeconds % 60,
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = ChalkinTeal,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
            }

            if (session == null) {
                item { Text(stringResource(R.string.loading), color = ChalkinMuted) }
            } else {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = session.session.title?.takeIf { it.isNotBlank() }
                                ?: state.gymName,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = {
                            renameValue = session.session.title.orEmpty()
                            renameSubtitle = session.session.subtitle.orEmpty()
                            showRename = true
                        }) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Editar título",
                                tint = ChalkinMuted,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    session.session.subtitle?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChalkinMuted,
                        )
                    }
                    session.session.notes?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = ChalkinMuted,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Place,
                            contentDescription = null,
                            tint = ChalkinMuted,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${state.gymName} · ${longDate(session.session.startedAt)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChalkinMuted,
                        )
                    }
                    if (!active) {
                        Text(
                            text = "Duración: ${durationMinutes(session.session.startedAt, session.session.endedAt!!)} minutos",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChalkinMuted,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Hairline()
                    Spacer(Modifier.height(16.dp))

                    val flashes = session.ascents.count { it.status == AscentStatus.FLASH }
                    val sends = session.ascents.count {
                        it.status in setOf(AscentStatus.FLASH, AscentStatus.SEND, AscentStatus.REPEAT)
                    }
                    val gradeById = state.grades.associateBy { it.id }
                    fun disciplineOf(grade: GradeEntity?): String =
                        grade?.discipline?.takeIf { it.isNotBlank() } ?: "boulder"
                    val boulderAscents = session.ascents.filter {
                        disciplineOf(gradeById[it.gradeId]) == "boulder"
                    }
                    val ropeCount = session.ascents.count {
                        disciplineOf(gradeById[it.gradeId]) == "rope"
                    }
                    val boardCount = session.ascents.count {
                        disciplineOf(gradeById[it.gradeId]) == "board"
                    }
                    val mixed = ropeCount + boardCount > 0
                    val maxGrade = boulderAscents
                        .mapNotNull { gradeById[it.gradeId] }
                        .maxByOrNull { it.relativeDifficulty }
                        ?.label ?: "—"
                    Row(Modifier.fillMaxWidth()) {
                        SessionStat(
                            session.ascents.size.toString(),
                            if (mixed) "Registros" else "Bloques",
                            Modifier.weight(1f),
                        )
                        SessionStat(flashes.toString(), "Flashes", Modifier.weight(1f))
                        SessionStat(sends.toString(), "Sends", Modifier.weight(1f))
                        SessionStat(maxGrade, "Máx bloque", Modifier.weight(1f))
                    }
                    if (mixed) {
                        Text(
                            buildString {
                                append("$boardCount placas · $ropeCount vías")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ChalkinMuted,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    Spacer(Modifier.height(22.dp))
                }

                if (active) {
                    item {
                        Text(
                            "Registrar actividad",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(14.dp))
                        val activeGrades = state.grades.filter { it.isActive }
                        val ropeAvailable = state.gymHasRope && activeGrades.any {
                            (it.discipline.ifBlank { "boulder" }) == "rope"
                        }
                        val boardTypes = activeGrades
                            .filter { it.discipline == "board" }
                            .mapNotNull { it.boardType }
                            .distinct()
                        val boardAvailable = boardTypes.isNotEmpty()

                        fun selectDiscipline(value: String) {
                            selectedDiscipline = value
                            selectedGrade = null
                            if (value != "boulder") {
                                leagueTagged = false
                                leagueBlock = ""
                            }
                            if (value == "board") {
                                selectedBoard = selectedBoard
                                    ?.takeIf { it in boardTypes }
                                    ?: boardTypes.firstOrNull()
                            }
                        }

                        LaunchedEffect(boardTypes, selectedDiscipline) {
                            if (selectedDiscipline == "board" &&
                                selectedBoard !in boardTypes
                            ) {
                                selectedBoard = boardTypes.firstOrNull()
                                selectedGrade = null
                            }
                        }

                        if (activeGrades.isEmpty()) {
                            Text(
                                "No hay grados activos para este gimnasio.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ChalkinMuted,
                            )
                        } else {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = selectedDiscipline == "boulder",
                                    onClick = { selectDiscipline("boulder") },
                                    label = { Text("Bloque") },
                                )
                                if (ropeAvailable) {
                                    FilterChip(
                                        selected = selectedDiscipline == "rope",
                                        onClick = { selectDiscipline("rope") },
                                        label = { Text("Cuerda") },
                                    )
                                }
                                if (boardAvailable) {
                                    FilterChip(
                                        selected = selectedDiscipline == "board",
                                        onClick = { selectDiscipline("board") },
                                        label = { Text("Placa") },
                                    )
                                }
                            }

                            if (selectedDiscipline == "board") {
                                Spacer(Modifier.height(10.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    boardTypes.forEach { type ->
                                        FilterChip(
                                            selected = selectedBoard == type,
                                            onClick = {
                                                selectedBoard = type
                                                selectedGrade = null
                                            },
                                            label = { Text(boardLabel(type)) },
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = climbName,
                                    onValueChange = { climbName = it },
                                    label = { Text("Nombre del bloque") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = angleText,
                                    onValueChange = { value ->
                                        angleText = value.filter {
                                            char -> char.isDigit() || char == '-'
                                        }
                                    },
                                    label = { Text("Ángulo de la pared (opcional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            val selectableGrades = activeGrades.filter { grade ->
                                val discipline = grade.discipline.ifBlank { "boulder" }
                                discipline == selectedDiscipline &&
                                    (selectedDiscipline != "board" ||
                                        grade.boardType == selectedBoard)
                            }
                            Spacer(Modifier.height(14.dp))
                            if (selectableGrades.isEmpty()) {
                                Text(
                                    "No hay grados configurados para esta disciplina.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ChalkinMuted,
                                )
                            } else {
                                GradeGrid(
                                    grades = selectableGrades,
                                    selected = selectedGrade,
                                    onSelect = { selectedGrade = it },
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            StatusSelector(
                                selected = selectedStatus,
                                onSelect = { selectedStatus = it },
                            )
                            val week = league?.let { competition ->
                                val start = runCatching {
                                    LocalDate.parse(competition.startDate)
                                }.getOrNull()
                                val number = start?.let {
                                    (ChronoUnit.DAYS.between(it, LocalDate.now()) / 7 + 1).toInt()
                                }
                                if (number != null && number in 1..competition.totalWeeks) number else null
                            }
                            val restWeek = week != null && week in (league?.weekOffsets ?: emptyList())
                            if (league != null && week != null && !restWeek &&
                                selectedDiscipline == "boulder"
                            ) {
                                Spacer(Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "Bloque de liga · ${league?.name}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            "Semana $week",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ChalkinMuted,
                                        )
                                    }
                                    Switch(
                                        checked = leagueTagged,
                                        onCheckedChange = {
                                            leagueTagged = it
                                            if (!it) leagueBlock = ""
                                        },
                                    )
                                }
                                if (leagueTagged) {
                                    OutlinedTextField(
                                        value = leagueBlock,
                                        onValueChange = { leagueBlock = it.filter(Char::isDigit) },
                                        label = { Text("Número de bloque de liga") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            val boardReady = selectedDiscipline != "board" ||
                                climbName.isNotBlank()
                            Button(
                                onClick = {
                                    selectedGrade?.let { gradeId ->
                                        val block = leagueBlock.toIntOrNull()
                                        val isBoard = selectedDiscipline == "board"
                                        viewModel.addAscent(
                                            gradeId = gradeId,
                                            status = selectedStatus,
                                            attempts = 1,
                                            notes = null,
                                            boardType = if (isBoard) selectedBoard else null,
                                            climbName = if (isBoard) climbName.trim() else null,
                                            angle = if (isBoard) angleText.toIntOrNull() else null,
                                            competitionId = if (leagueTagged) league?.id else null,
                                            competitionBlock = if (leagueTagged) block else null,
                                        )
                                        selectedGrade = null
                                        if (isBoard) {
                                            climbName = ""
                                            angleText = ""
                                        }
                                        leagueBlock = ""
                                        leagueTagged = false
                                    }
                                },
                                enabled = selectedGrade != null && boardReady &&
                                    (!leagueTagged || (leagueBlock.toIntOrNull() ?: 0) > 0),
                                modifier = Modifier.fillMaxWidth().height(54.dp),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
                            ) {
                                Text("+ Añadir", fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.height(22.dp))
                        SectionHeader("Actividad registrada")
                        Spacer(Modifier.height(10.dp))
                    }
                } else {
                    item {
                        SectionHeader("Resumen por disciplina", Icons.Default.BarChart)
                        Spacer(Modifier.height(10.dp))
                        val grouped = session.ascents
                            .groupBy { ascent ->
                                val grade = state.grades.firstOrNull { it.id == ascent.gradeId }
                                if (grade?.discipline == "board") {
                                    "board-${ascent.gradeId}-${ascent.climbName}-${ascent.angle}"
                                } else {
                                    "grade-${ascent.gradeId}"
                                }
                            }
                            .mapNotNull { (_, ascents) ->
                                val ascent = ascents.first()
                                val grade = state.grades.firstOrNull { it.id == ascent.gradeId }
                                    ?: return@mapNotNull null
                                val label = buildString {
                                    when (grade.discipline) {
                                        "rope" -> append("Cuerda · ")
                                        "board" -> {
                                            append(boardLabel(ascent.boardType ?: grade.boardType))
                                            ascent.climbName?.takeIf { it.isNotBlank() }?.let {
                                                append(" · “$it”")
                                            }
                                            append(" · ")
                                        }
                                    }
                                    append(grade.label)
                                    if (grade.discipline == "board" && ascent.angle != null) {
                                        append(" · ${ascent.angle}°")
                                    }
                                }
                                Triple(label, grade.relativeDifficulty, ascents.size)
                            }
                            .sortedBy { it.second }
                        if (grouped.isEmpty()) {
                            Text("Sin actividad todavía.", style = MaterialTheme.typography.bodySmall, color = ChalkinMuted)
                        } else {
                            grouped.forEach { (label, _, count) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    Text(
                                        "$count registro${if (count == 1) "" else "s"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ChalkinMuted,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Icon(Icons.Default.Check, contentDescription = null, tint = ChalkinSuccess, modifier = Modifier.size(16.dp))
                                }
                                Hairline()
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        CompletedActions(
                            onEdit = { showReopen = true },
                            onDelete = { showDelete = true },
                            onStrava = {
                                val serverId = session.session.serverId
                                if (serverId == null) {
                                    stravaMessage = "Sincroniza la sesión antes de subirla a Strava."
                                } else {
                                    viewModel.uploadToStrava(serverId) { result ->
                                        result.onSuccess { url ->
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                            )
                                        }.onFailure { error ->
                                            stravaMessage = error.apiMessage(
                                                "No se pudo subir la sesión a Strava."
                                            )
                                        }
                                    }
                                }
                            },
                            onShare = {
                                shareSessionCard(
                                    context = context,
                                    session = session,
                                    gymName = state.gymName,
                                    grades = state.grades,
                                )
                            },
                            onCopyLink = {
                                val link = sessionShareLink(session)
                                if (link == null) {
                                    Toast.makeText(
                                        context,
                                        "Sincroniza la sesión para copiar el enlace",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                } else {
                                    clipboard.setText(AnnotatedString(link))
                                    Toast.makeText(
                                        context,
                                        "Enlace copiado",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                        )
                        Spacer(Modifier.height(22.dp))
                        SectionHeader("Actividad registrada")
                        Spacer(Modifier.height(10.dp))
                    }
                }

                if (session.ascents.isEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.session_no_ascents),
                            style = MaterialTheme.typography.bodySmall,
                            color = ChalkinMuted,
                        )
                    }
                } else {
                    items(session.ascents, key = { it.localId }) { ascent ->
                        val grade = state.grades.firstOrNull { it.id == ascent.gradeId }
                        BlockRow(
                            ascent = ascent,
                            grade = grade,
                            onEdit = { editingAscent = ascent },
                            onDelete = { viewModel.deleteAscent(ascent) },
                        )
                    }
                }
                item {
                    Spacer(Modifier.height(22.dp))
                    Column(Modifier.fillMaxWidth()) {
                        Text(
                            "Entrenamiento complementario",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { showWorkoutPicker = true }) {
                                Text("Entrenamientos", color = ChalkinTeal)
                            }
                            TextButton(onClick = { showExerciseDialog = true }) {
                                Text("+ Añadir", color = ChalkinOrange)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                if (session.exercises.isEmpty()) {
                    item {
                        Text(
                            "Sin ejercicios registrados.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ChalkinMuted,
                        )
                    }
                } else {
                    itemsIndexed(
                        session.exercises,
                        key = { _, exercise -> "exercise-${exercise.localId}" },
                    ) { index, exercise ->
                        val previousWorkout = session.exercises.getOrNull(index - 1)?.workoutName
                        if (
                            exercise.workoutName != null &&
                            exercise.workoutName != previousWorkout
                        ) {
                            Text(
                                "Entrenamiento: ${exercise.workoutName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ChalkinTeal,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    exercise.exerciseType.replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                val detailParts = mutableListOf<String>()
                                if (exercise.workoutId != null) {
                                    exercise.completedSets?.let { detailParts += "$it/${exercise.sets} series" }
                                    // Reps are stored per block; the timer counts
                                    // them across every set (sets x reps).
                                    val targetReps = exercise.reps?.toIntOrNull()
                                        ?.times(exercise.sets ?: 1)
                                    if (targetReps != null) {
                                        exercise.completedReps?.let {
                                            detailParts += "$it/$targetReps reps"
                                        }
                                    } else {
                                        exercise.completedReps?.let {
                                            detailParts += "$it/${exercise.reps} reps"
                                        }
                                    }
                                    exercise.actualWorkSeconds?.let { detailParts += "${it}s trabajo" }
                                } else {
                                    exercise.sets?.let { detailParts += "$it series" }
                                    exercise.reps?.takeIf { it.isNotBlank() }?.let { detailParts += "$it reps" }
                                }
                                exercise.weight?.let { detailParts += "$it kg" }
                                exercise.protocol?.takeIf { it.isNotBlank() }?.let { detailParts += it }
                                exercise.edgeDepthMm?.let { detailParts += "canto $it mm" }
                                exercise.hand?.let {
                                    detailParts += when (it) {
                                        "left" -> "izq."
                                        "right" -> "der."
                                        else -> "ambas"
                                    }
                                }
                                exercise.grip?.let { detailParts += gripLabel(it) }
                                exercise.addedWeightKg?.let { detailParts += "+$it kg" }
                                exercise.notes?.takeIf { it.isNotBlank() }?.let { detailParts += it }
                                val detail = detailParts.joinToString(" · ")
                                if (detail.isNotBlank()) {
                                    Text(
                                        detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ChalkinMuted,
                                    )
                                }
                                val senseReps = session.senseReps
                                    .filter { it.exerciseLocalId == exercise.localId }
                                if (senseReps.isNotEmpty()) {
                                    val peak = senseReps.mapNotNull { it.peakForceKg }.maxOrNull()
                                    Text(
                                        "${senseReps.size} reps de Sense" +
                                            (peak?.let { " · pico ${"%.1f".format(it)} kg" } ?: ""),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ChalkinTeal,
                                    )
                                }
                            }
                            IconButton(onClick = { editingExercise = exercise }) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Editar ejercicio",
                                    tint = ChalkinMuted,
                                )
                            }
                            IconButton(
                                onClick = {
                                    viewModel.deleteExercise(exercise.localId, exercise.serverId)
                                },
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Borrar ejercicio",
                                    tint = ChalkinMuted,
                                )
                            }
                        }
                        Hairline()
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }

        if (active) {
            Surface(
                color = MaterialTheme.colorScheme.background,
                shadowElevation = 12.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Button(
                        onClick = viewModel::finish,
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Terminar sesión", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }

    if (showReopen) {
        AlertDialog(
            onDismissRequest = { showReopen = false },
            title = { Text("Editar actividad") },
            text = { Text("La sesión volverá a estar en curso para que puedas añadir o corregir bloques. Al terminar, podrás cerrarla de nuevo.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showReopen = false
                        viewModel.reopen {}
                    },
                ) { Text("Reabrir sesión") }
            },
            dismissButton = {
                TextButton(onClick = { showReopen = false }) { Text("Cancelar") }
            },
        )
    }

    editingAscent?.let { ascent ->
        AscentEditDialog(
            ascent = ascent,
            onDismiss = { editingAscent = null },
            onSave = { status, attempts, notes ->
                viewModel.updateAscent(ascent, status, attempts, notes)
                editingAscent = null
            },
        )
    }

    if (showExerciseDialog) {
        ExerciseDialog(
            exercise = null,
            sense = sense,
            onStartSense = viewModel::startSenseCapture,
            onStopSense = viewModel::stopSenseCapture,
            onNewSet = viewModel::newSenseSet,
            onClearSense = viewModel::clearSenseCapture,
            onDismiss = {
                viewModel.stopSenseCapture()
                viewModel.clearSenseCapture()
                showExerciseDialog = false
            },
            onSave = { type, sets, reps, weight, notes, protocol, edge, hand, grip, added, body ->
                viewModel.addExercise(
                    type, sets, reps, weight, notes, protocol, edge, hand, grip, added, body,
                )
                showExerciseDialog = false
            },
        )
    }

    if (showWorkoutPicker) {
        WorkoutPickerDialog(
            onDismiss = { showWorkoutPicker = false },
            onStart = { workout ->
                showWorkoutPicker = false
                onStartWorkout(workout.id)
            },
        )
    }

    editingExercise?.let { exercise ->
        ExerciseDialog(
            exercise = exercise,
            sense = sense,
            onStartSense = viewModel::startSenseCapture,
            onStopSense = viewModel::stopSenseCapture,
            onNewSet = viewModel::newSenseSet,
            onClearSense = viewModel::clearSenseCapture,
            onDismiss = {
                viewModel.stopSenseCapture()
                viewModel.clearSenseCapture()
                editingExercise = null
            },
            onSave = { type, sets, reps, weight, notes, protocol, edge, hand, grip, added, body ->
                viewModel.updateExercise(
                    exercise, type, sets, reps, weight, notes,
                    protocol, edge, hand, grip, added, body,
                )
                editingExercise = null
            },
        )
    }

    if (showRename) {
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("Editar título") },
            text = {
                Column {
                    OutlinedTextField(
                        value = renameValue,
                        onValueChange = { renameValue = it },
                        label = { Text("Título de la sesión") },
                        singleLine = true,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = renameSubtitle,
                        onValueChange = { renameSubtitle = it },
                        label = { Text("Subtítulo (opcional)") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRename = false
                        viewModel.rename(renameValue, renameSubtitle) {}
                    },
                ) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { showRename = false }) { Text("Cancelar") }
            },
        )
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Eliminar sesión") },
            text = { Text("Se borrará la sesión y sus bloques. Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDelete = false
                        viewModel.delete(onBack)
                    },
                ) { Text("Eliminar", color = Color(0xFFEF4444)) }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text("Cancelar") }
            },
        )
    }

    stravaMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { stravaMessage = null },
            title = { Text("Strava") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { stravaMessage = null }) { Text("Entendido") }
            },
        )
    }
}

@Composable
private fun GradeGrid(
    grades: List<GradeEntity>,
    selected: Int?,
    onSelect: (Int) -> Unit,
) {
    grades.chunked(3).forEach { rowGrades ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            rowGrades.forEach { grade ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(90.dp)
                        .background(parseColor(grade.colorHex), RoundedCornerShape(12.dp))
                        .border(
                            width = if (selected == grade.id) 3.dp else 1.dp,
                            color = if (selected == grade.id) ChalkinInk else ChalkinBorder.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(12.dp),
                        )
                        .clickable { onSelect(grade.id) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = grade.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = textColor(parseColor(grade.colorHex)),
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            repeat(3 - rowGrades.size) { Spacer(Modifier.weight(1f)) }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun StatusSelector(
    selected: String,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(
            Triple(AscentStatus.FLASH, "Flash", Icons.Default.Bolt),
            Triple(AscentStatus.SEND, "Send", Icons.Default.Check),
            Triple(AscentStatus.REPEAT, "Repetición", Icons.Default.Refresh),
            Triple(AscentStatus.PROJECT, "Proyecto", Icons.Default.Flag),
        ).forEach { (status, label, icon) ->
            val isSelected = selected == status
            val color = when (status) {
                AscentStatus.FLASH, AscentStatus.PROJECT -> Color(0xFFF59E0B)
                AscentStatus.SEND -> ChalkinSuccess
                else -> ChalkinTeal
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) color else ChalkinBorder,
                        shape = RoundedCornerShape(8.dp),
                    )
                    .background(
                        if (isSelected) color.copy(alpha = 0.09f) else Color.Transparent,
                        RoundedCornerShape(8.dp),
                    )
                    .clickable { onSelect(status) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (isSelected) color else ChalkinMuted,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkinInk,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SessionStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = ChalkinInk,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
        Text(label, style = MaterialTheme.typography.bodySmall, color = ChalkinMuted)
    }
}

@Composable
private fun CompletedActions(
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onStrava: () -> Unit,
    onShare: () -> Unit,
    onCopyLink: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ActionButton("Compartir\nactividad", Icons.Default.Share, ChalkinTeal, Modifier.weight(1f), onShare)
        OutlinedActionButton("Subir a\nStrava", Icons.Default.Upload, ChalkinOrange, Modifier.weight(1f), onStrava)
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ActionButton("Editar\nactividad", Icons.Default.Edit, ChalkinTeal, Modifier.weight(1f), onEdit)
        ActionButton("Eliminar\nsesión", Icons.Default.Delete, Color(0xFFEF4444), Modifier.weight(1f), onDelete)
    }
    TextButton(
        onClick = onCopyLink,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            "Copiar enlace de la actividad",
            color = ChalkinTeal,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun BlockRow(
    ascent: LocalAscentEntity,
    grade: GradeEntity?,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            color = parseColor(grade?.colorHex),
            shape = RoundedCornerShape(8.dp),
        ) {
            Text(
                text = grade?.label ?: "Grado ${ascent.gradeId}",
                style = MaterialTheme.typography.labelMedium,
                color = textColor(parseColor(grade?.colorHex)),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = statusLabel(ascent.status),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            val discipline = grade?.discipline ?: "boulder"
            if (discipline == "rope") {
                Text(
                    "Cuerda · ${grade?.label ?: "Grado"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkinTeal,
                    fontWeight = FontWeight.SemiBold,
                )
            } else if (discipline == "board") {
                Text(
                    buildString {
                        append(boardLabel(ascent.boardType ?: grade?.boardType))
                        ascent.climbName?.takeIf { it.isNotBlank() }?.let {
                            append(" · “$it”")
                        }
                        append(" · ${grade?.label ?: "Grado"}")
                        ascent.angle?.let { append(" · $it°") }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkinTeal,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (ascent.competitionId != null) {
                Text(
                    "Liga #${ascent.competitionBlock ?: ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkinTeal,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (ascent.attempts > 1) {
                Text("${ascent.attempts} intentos", style = MaterialTheme.typography.bodySmall, color = ChalkinMuted)
            }
        }
        if (ascent.status in setOf(AscentStatus.FLASH, AscentStatus.SEND, AscentStatus.REPEAT)) {
            Icon(Icons.Default.Check, contentDescription = null, tint = ChalkinSuccess)
        }
        IconButton(onClick = onEdit) {
            Icon(Icons.Default.Edit, contentDescription = "Editar bloque", tint = ChalkinMuted)
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = "Borrar bloque", tint = ChalkinMuted)
        }
    }
    Hairline()
}

@Composable
private fun ActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(62.dp),
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color),
    ) {
        Icon(icon, contentDescription = null)
        Spacer(Modifier.width(5.dp))
        Text(label, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun OutlinedActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(62.dp),
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, color),
    ) {
        Icon(icon, contentDescription = null, tint = color)
        Spacer(Modifier.width(5.dp))
        Text(label, color = color, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

private fun parseColor(hex: String?): Color =
    runCatching { Color(AndroidColor.parseColor(hex)) }.getOrDefault(ChalkinMuted)

private fun textColor(background: Color): Color =
    if (background.luminance() > 0.6f) ChalkinInk else Color.White

private fun boardLabel(boardType: String?): String = when (boardType) {
    "kilter" -> "Kilter Board"
    "moonboard" -> "MoonBoard"
    "tension" -> "Tension"
    "shiny_wall" -> "Shiny Wall"
    else -> "Otra placa"
}

private fun statusLabel(status: String): String = when (status) {
    AscentStatus.FLASH -> "Flash"
    AscentStatus.SEND -> "Send"
    AscentStatus.REPEAT -> "Repetición"
    AscentStatus.PROJECT -> "Proyecto"
    else -> "Intento"
}

private fun longDate(epochMs: Long): String =
    Instant.ofEpochMilli(epochMs)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es")))
        .replaceFirstChar { it.lowercase() }

private fun durationMinutes(start: Long, end: Long): Long =
    ((end - start) / 60_000).coerceAtLeast(0)


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseDialog(
    exercise: es.chalkin.app.data.local.LocalExerciseEntity?,
    sense: SenseCaptureState,
    onStartSense: () -> Unit,
    onStopSense: () -> Unit,
    onNewSet: () -> Unit,
    onClearSense: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, Int?, String?, Double?, String?, String?, Int?, String?, String?, Double?, Double?) -> Unit,
) {
    var type by remember { mutableStateOf(exercise?.exerciseType.orEmpty()) }
    var sets by remember { mutableStateOf(exercise?.sets?.toString().orEmpty()) }
    var reps by remember { mutableStateOf(exercise?.reps.orEmpty()) }
    var weight by remember { mutableStateOf(exercise?.weight?.toString().orEmpty()) }
    var notes by remember { mutableStateOf(exercise?.notes.orEmpty()) }
    var protocol by remember { mutableStateOf(exercise?.protocol.orEmpty()) }
    var edge by remember { mutableStateOf(exercise?.edgeDepthMm?.toString().orEmpty()) }
    var hand by remember { mutableStateOf(exercise?.hand.orEmpty()) }
    var grip by remember { mutableStateOf(exercise?.grip.orEmpty()) }
    var added by remember { mutableStateOf(exercise?.addedWeightKg?.toString().orEmpty()) }
    var body by remember { mutableStateOf(exercise?.bodyWeightKg?.toString().orEmpty()) }
    LaunchedEffect(sense.reps.size, type, sense.connected) {
        if (type == "block" && sense.connected && sense.reps.isNotEmpty()) {
            sense.reps.mapNotNull { it.peakForceKg }.maxOrNull()?.let {
                weight = "%.1f".format(it)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (exercise == null) "Añadir ejercicio" else "Editar ejercicio") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        "pullups" to "Dominadas",
                        "campus" to "Campus",
                        "fingerboard" to "Fingerboard",
                        "block" to "Levantamiento",
                        "other" to "Otro",
                    ).forEach { (value, label) ->
                        AssistChip(
                            onClick = { type = value },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = if (type == value) ChalkinOrange.copy(alpha = 0.16f)
                                else MaterialTheme.colorScheme.surface,
                                labelColor = if (type == value) ChalkinOrange else ChalkinInk,
                            ),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = type,
                    onValueChange = { type = it },
                    label = { Text("Ejercicio (dominadas, campus…)") },
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sets,
                        onValueChange = { sets = it.filter(Char::isDigit) },
                        label = { Text("Series") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = reps,
                        onValueChange = { reps = it },
                        label = { Text("Reps") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = weight,
                    onValueChange = { weight = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                    label = { Text("Peso (kg)") },
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "left" to "Izq.",
                        "right" to "Der.",
                        "both" to "Ambas",
                    ).forEach { (value, label) ->
                        AssistChip(
                            onClick = { hand = if (hand == value) "" else value },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = if (hand == value) ChalkinTeal.copy(alpha = 0.16f)
                                else MaterialTheme.colorScheme.surface,
                                labelColor = if (hand == value) ChalkinTeal else ChalkinInk,
                            ),
                        )
                    }
                    Box {
                        var gripMenu by remember { mutableStateOf(false) }
                        AssistChip(
                            onClick = { gripMenu = true },
                            label = {
                                Text(
                                    gripLabel(grip),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                        )
                        DropdownMenu(
                            expanded = gripMenu,
                            onDismissRequest = { gripMenu = false },
                        ) {
                            listOf(
                                "" to "Agarre",
                                "semi_arch" to "Semiarqueo",
                                "extension" to "Extensión",
                                "open" to "Abierta",
                                "half_crimp" to "Semicrimp",
                                "full_crimp" to "Crimp",
                                "pinch" to "Pinza",
                                "mono" to "Mono",
                                "two_finger" to "2 dedos",
                                "other" to "Otra",
                            ).forEach { (value, label) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = {
                                        grip = value
                                        gripMenu = false
                                    },
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = protocol,
                    onValueChange = { protocol = it },
                    label = { Text("Protocolo (opcional)") },
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = edge,
                        onValueChange = { edge = it.filter(Char::isDigit) },
                        label = { Text("Canto") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = added,
                        onValueChange = { added = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                        label = { Text("Lastre") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                        label = { Text("Peso corp.") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                SenseCaptureSection(
                    sense = sense,
                    onStart = onStartSense,
                    onStop = onStopSense,
                    onNewSet = onNewSet,
                    onClear = onClearSense,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notas") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        type.trim(),
                        sets.toIntOrNull(),
                        reps.trim().takeIf { it.isNotBlank() },
                        weight.replace(',', '.').toDoubleOrNull(),
                        notes.trim().takeIf { it.isNotBlank() },
                        protocol.trim().takeIf { it.isNotBlank() },
                        edge.toIntOrNull(),
                        hand.takeIf { it.isNotBlank() },
                        grip.takeIf { it.isNotBlank() },
                        added.replace(',', '.').toDoubleOrNull(),
                        body.replace(',', '.').toDoubleOrNull(),
                    )
                },
                enabled = type.isNotBlank(),
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}


@Composable
private fun AscentEditDialog(
    ascent: LocalAscentEntity,
    onDismiss: () -> Unit,
    onSave: (String, Int, String?) -> Unit,
) {
    var status by remember { mutableStateOf(ascent.status) }
    var attempts by remember { mutableStateOf(ascent.attempts.toString()) }
    var notes by remember { mutableStateOf(ascent.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar bloque") },
        text = {
            Column {
                StatusSelector(selected = status, onSelect = { status = it })
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = attempts,
                    onValueChange = { attempts = it.filter(Char::isDigit) },
                    label = { Text("Intentos") },
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notas") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        status,
                        attempts.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                        notes.trim().takeIf { it.isNotBlank() },
                    )
                },
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}


@Composable
private fun SenseCaptureSection(
    sense: SenseCaptureState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onNewSet: () -> Unit,
    onClear: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ChalkinTeal.copy(alpha = 0.06f), RoundedCornerShape(8.dp))
            .padding(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "CHALKIN SENSE",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = ChalkinTeal,
            )
            Text(
                when {
                    sense.recording -> "Grabando · ${"%.1f".format(sense.currentKg)} kg"
                    sense.connected -> "Conectado"
                    else -> "Sin conexión"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (sense.recording) ChalkinOrange else ChalkinMuted,
            )
        }
        if (!sense.connected) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Conecta el sensor en Ajustes → Chalkin Sense para registrar reps.",
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
            )
            return@Column
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (sense.recording) {
                TextButton(onClick = onStop) { Text("Parar", color = ChalkinOrange) }
            } else {
                TextButton(onClick = onStart) { Text("Grabar rep", color = ChalkinTeal) }
            }
            if (sense.reps.isNotEmpty()) {
                TextButton(onClick = onNewSet) {
                    Text("Nueva serie (${sense.setIndex + 1})", color = ChalkinMuted)
                }
                TextButton(onClick = onClear) { Text("Limpiar", color = ChalkinMuted) }
            }
        }
        sense.reps.takeLast(5).forEach { rep ->
            Text(
                "Serie ${rep.setIndex} · rep ${rep.repIndex} · " +
                    (rep.peakForceKg?.let { "${"%.1f".format(it)} kg" } ?: "—") +
                    (rep.rfdKgS?.let { " · RFD ${it.roundToInt()}" } ?: "") +
                    (rep.tutS?.let { " · TUT ${"%.1f".format(it)} s" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
            )
        }
        sense.error?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = ChalkinOrange)
        }
    }
}


internal fun gripLabel(value: String): String = when (value) {
    "semi_arch" -> "Semiarqueo"
    "extension" -> "Extensión"
    "open" -> "Abierta"
    "half_crimp" -> "Semicrimp"
    "full_crimp" -> "Crimp"
    "pinch" -> "Pinza"
    "mono" -> "Mono"
    "two_finger" -> "2 dedos"
    "other" -> "Otra"
    else -> "Agarre"
}
