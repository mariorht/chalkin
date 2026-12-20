package es.chalkin.app.ui.home

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.layout.heightIn
import kotlin.math.roundToInt
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.alpha
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.Canvas
import android.graphics.Typeface
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.R
import es.chalkin.app.data.remote.CompetitionDto
import es.chalkin.app.ui.components.FlatStat
import es.chalkin.app.ui.components.Hairline
import es.chalkin.app.ui.components.SectionKicker
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinDark
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinNavy
import es.chalkin.app.ui.theme.ChalkinOrange
import es.chalkin.app.ui.theme.ChalkinSuccess
import es.chalkin.app.ui.theme.ChalkinTeal
import es.chalkin.app.ui.theme.ChalkinWarning
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
fun HomeScreen(
    refreshKey: Int = 0,
    newSessionKey: Int = 0,
    onOpenSession: (Long) -> Unit,
    onOpenFeed: () -> Unit,
    onOpenFriends: () -> Unit,
    onOpenCompetitions: () -> Unit,
    onOpenWrapped: (Int?) -> Unit,
    onOpenSense: () -> Unit,
    onOpenWorkouts: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    LaunchedEffect(refreshKey) {
        if (refreshKey > 0) {
            viewModel.refresh()
            listState.animateScrollToItem(0)
        }
    }
    val started by viewModel.startedSession.collectAsStateWithLifecycle()
    var showStart by remember { mutableStateOf(false) }

    LaunchedEffect(newSessionKey) {
        if (newSessionKey > 0) showStart = true
    }

    LaunchedEffect(started) {
        started?.let {
            viewModel.consumeStartedSession()
            onOpenSession(it)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 18.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item {
                SectionKicker("Resumen")
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    StatCard(
                        icon = Icons.Default.LocalFireDepartment,
                        label = "ENCADENADOS ESTA SEMANA",
                        value = state.sendsThisWeek.toString(),
                        highlight = true,
                        modifier = Modifier.weight(1f),
                    )
                    StatCard(
                        icon = Icons.Default.Bolt,
                        label = "FLASHES",
                        value = state.flashesThisWeek.toString(),
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(22.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    StatCard(
                        icon = Icons.Default.CalendarMonth,
                        label = "SESIONES TOTALES",
                        value = state.totalSessions.toString(),
                        modifier = Modifier.weight(1f),
                    )
                    StatCard(
                        icon = Icons.Default.EmojiEvents,
                        label = "GRADO MÁXIMO",
                        value = state.maxGrade,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (state.ropeTotal + state.boardTotal > 0) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        buildString {
                            append("${state.boardTotal} placas")
                            append(" · ${state.ropeTotal} vías")
                            state.summary?.boardStats?.maxGrade?.let { append(" · máx. placa $it") }
                            state.summary?.ropeStats?.maxGrade?.let { append(" · máx. cuerda $it") }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = es.chalkin.app.ui.theme.ChalkinMuted,
                    )
                }
                Spacer(Modifier.height(24.dp))
                Hairline()
                Spacer(Modifier.height(24.dp))
            }

            if (state.friendRequests.isNotEmpty()) {
                item {
                    FriendRequestsCard(
                        requests = state.friendRequests,
                        onOpenAll = onOpenFriends,
                        onAccept = viewModel::acceptRequest,
                        onReject = viewModel::rejectRequest,
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }

            item {
                val active = state.active
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (active != null) {
                        Button(
                            onClick = { onOpenSession(active.session.localId) },
                            modifier = Modifier
                                .weight(2f)
                                .height(56.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ChalkinSuccess),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.home_continue), fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = { showStart = true },
                            modifier = Modifier
                                .weight(2f)
                                .height(56.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.home_start), fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenFriends,
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp),
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE5E7EB)),
                    ) {
                        Icon(Icons.Default.People, contentDescription = "Amigos")
                    }
                }
                Spacer(Modifier.height(24.dp))
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenWorkouts)
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "ENTRENAMIENTOS",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChalkinOrange,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "Fingerboard y hangboard con temporizador",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text("→", style = MaterialTheme.typography.titleMedium, color = ChalkinMuted)
                }
                Hairline()
                Spacer(Modifier.height(18.dp))
            }

            val wrapped = state.wrapped
            if (wrapped != null && wrapped.available) {
                item {
                    Hairline()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenWrapped(wrapped.year) }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "CHALKIN WRAPPED ${wrapped.year}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChalkinOrange,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "Vuelve a ver tu año en vertical",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            "→",
                            style = MaterialTheme.typography.titleMedium,
                            color = ChalkinMuted,
                        )
                    }
                    Hairline()
                    Spacer(Modifier.height(18.dp))
                }
            }

            if (state.pending > 0) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.sync_pending, state.pending),
                            style = MaterialTheme.typography.bodySmall,
                            color = ChalkinWarning,
                        )
                        TextButton(onClick = viewModel::syncNow) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.sync_now))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            if (state.competitions.isNotEmpty()) {
                item {
                    CompetitionCard(
                        competitions = state.competitions,
                        onOpenAll = onOpenCompetitions,
                    )
                    Spacer(Modifier.height(32.dp))
                }
            }

            item {
                CalendarSection(
                    counts = state.calendarCounts,
                    year = state.calendarYear,
                    monthNumber = state.calendarMonth,
                    streak = state.calendarStreak,
                    onMonthChange = viewModel::loadCalendar,
                )
                Spacer(Modifier.height(32.dp))
            }

            item {
                WeeklyActivityChart(
                    weeks = state.weeklyActivity,
                    hasSessions = state.weeklyActivity.any { it.sessions > 0 } ||
                        (state.summary?.totalSessions ?: state.sessions.size) > 0,
                )
                Spacer(Modifier.height(32.dp))
            }

            if (state.isAdmin) {
                item {
                    AdminLabCard(onOpen = onOpenSense)
                    Spacer(Modifier.height(22.dp))
                }
            }
        }
        ChristmasOverlay(modifier = Modifier.fillMaxSize())
    }

    if (showStart) {
        StartSessionDialog(
            gyms = state.gyms,
            onDismiss = { showStart = false },
            onStartHome = { title, subtitle, notes ->
                showStart = false
                viewModel.startSession(null, title, subtitle, notes)
            },
            onStartGym = { gymId, title, subtitle, notes ->
                showStart = false
                viewModel.startSession(gymId, title, subtitle, notes)
            },
            onRefresh = viewModel::refresh,
        )
    }
}

@Composable
private fun StatCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (highlight) ChalkinOrange else ChalkinMuted,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = ChalkinMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = value,
            fontSize = 36.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (highlight) ChalkinOrange else ChalkinInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
private fun WeeklyActivityChart(
    weeks: List<WeekActivity>,
    hasSessions: Boolean,
) {
    Column(Modifier.fillMaxWidth()) {
        Hairline()
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.BarChart,
                contentDescription = null,
                tint = Color(0xFF4A5568),
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "Actividad últimas 8 semanas",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ChalkinInk,
            )
        }
        Spacer(Modifier.height(12.dp))

        if (!hasSessions) {
            Box(
                modifier = Modifier.fillMaxWidth().height(180.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("No hay datos", color = ChalkinMuted)
            }
        } else {
            var selected by remember(weeks) { mutableStateOf<Int?>(null) }
            val maxBlocks = (weeks.maxOfOrNull { it.blocks } ?: 0).coerceAtLeast(1)
            val maxSessions = (weeks.maxOfOrNull { it.sessions } ?: 0).coerceAtLeast(1)

            selected?.let { index ->
                val week = weeks.getOrNull(index)
                if (week != null) {
                    Surface(
                        color = Color(0xFF1F2937),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                "Semana ${week.label}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "${week.blocks} bloques · ${week.sessions} sesiones",
                                color = Color.White.copy(alpha = 0.82f),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(185.dp)
                    .pointerInput(weeks) {
                        detectTapGestures { offset ->
                            val left = 35.dp.toPx()
                            val right = 35.dp.toPx()
                            val step = (size.width - left - right) / 7f
                            if (step > 0f) {
                                val index = ((offset.x - left) / step)
                                    .roundToInt()
                                    .coerceIn(0, 7)
                                selected = if (selected == index) null else index
                            }
                        }
                    },
            ) {
                val left = 35.dp.toPx()
                val right = 35.dp.toPx()
                val top = 18.dp.toPx()
                val bottom = 18.dp.toPx()
                val chartWidth = size.width - left - right
                val chartHeight = size.height - top - bottom
                val bottomY = top + chartHeight
                val step = chartWidth / 7f

                val grid = Color(0xFFE5E7EB)
                val dash = PathEffect.dashPathEffect(
                    floatArrayOf(4.dp.toPx(), 4.dp.toPx()),
                    0f,
                )
                listOf(0f, 0.5f, 1f).forEach { pct ->
                    drawLine(
                        color = grid.copy(alpha = 0.5f),
                        start = Offset(left, top + chartHeight * pct),
                        end = Offset(size.width - right, top + chartHeight * pct),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dash,
                    )
                }

                fun points(values: List<Int>, max: Int): List<Offset> =
                    values.mapIndexed { index, value ->
                        Offset(
                            x = left + index * step,
                            y = top + chartHeight -
                                (value.toFloat() / max) * chartHeight * 0.85f,
                        )
                    }

                fun smoothPath(points: List<Offset>): Path {
                    val path = Path()
                    if (points.isEmpty()) return path
                    path.moveTo(points.first().x, points.first().y)
                    for (i in 1 until points.size) {
                        val previous = points[i - 1]
                        val current = points[i]
                        val controlX = (previous.x + current.x) / 2f
                        path.cubicTo(
                            controlX,
                            previous.y,
                            controlX,
                            current.y,
                            current.x,
                            current.y,
                        )
                    }
                    return path
                }

                fun areaPath(points: List<Offset>): Path {
                    val path = smoothPath(points)
                    if (points.isNotEmpty()) {
                        path.lineTo(points.last().x, bottomY)
                        path.lineTo(points.first().x, bottomY)
                        path.close()
                    }
                    return path
                }

                val blockPoints = points(weeks.map { it.blocks }, maxBlocks)
                val sessionPoints = points(weeks.map { it.sessions }, maxSessions)

                drawPath(areaPath(blockPoints), ChalkinOrange.copy(alpha = 0.15f))
                drawPath(areaPath(sessionPoints), ChalkinTeal.copy(alpha = 0.10f))
                drawPath(
                    smoothPath(blockPoints),
                    ChalkinOrange,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )
                drawPath(
                    smoothPath(sessionPoints),
                    ChalkinTeal,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )

                blockPoints.forEach { point ->
                    drawCircle(ChalkinOrange, radius = 4.dp.toPx(), center = point)
                    drawCircle(
                        Color.White,
                        radius = 4.dp.toPx(),
                        center = point,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
                sessionPoints.forEach { point ->
                    drawCircle(ChalkinTeal, radius = 4.dp.toPx(), center = point)
                    drawCircle(
                        Color.White,
                        radius = 4.dp.toPx(),
                        center = point,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }

                drawIntoCanvas { canvas ->
                    val paint = android.graphics.Paint().apply {
                        isAntiAlias = true
                        textSize = 10.sp.toPx()
                        typeface = Typeface.DEFAULT_BOLD
                    }
                    fun label(value: Int, x: Float, y: Float, color: Color, align: android.graphics.Paint.Align) {
                        paint.color = color.toArgb()
                        paint.textAlign = align
                        canvas.nativeCanvas.drawText(value.toString(), x, y, paint)
                    }
                    val blockLabels = listOf(0, Math.round(maxBlocks / 2f), maxBlocks)
                    val sessionLabels = listOf(0, Math.round(maxSessions / 2f), maxSessions)
                    label(blockLabels[2], left - 5.dp.toPx(), top + 4.dp.toPx(), ChalkinOrange, android.graphics.Paint.Align.RIGHT)
                    label(blockLabels[1], left - 5.dp.toPx(), top + chartHeight * 0.5f + 4.dp.toPx(), ChalkinOrange, android.graphics.Paint.Align.RIGHT)
                    label(blockLabels[0], left - 5.dp.toPx(), top + chartHeight + 4.dp.toPx(), ChalkinOrange, android.graphics.Paint.Align.RIGHT)
                    label(sessionLabels[2], size.width - right + 5.dp.toPx(), top + 4.dp.toPx(), ChalkinTeal, android.graphics.Paint.Align.LEFT)
                    label(sessionLabels[1], size.width - right + 5.dp.toPx(), top + chartHeight * 0.5f + 4.dp.toPx(), ChalkinTeal, android.graphics.Paint.Align.LEFT)
                    label(sessionLabels[0], size.width - right + 5.dp.toPx(), top + chartHeight + 4.dp.toPx(), ChalkinTeal, android.graphics.Paint.Align.LEFT)
                }
            }

            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                weeks.forEach { week ->
                    Text(
                        text = week.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = ChalkinMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Hairline()
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChartLegendDot(ChalkinOrange, "Bloques únicos")
                Spacer(Modifier.width(24.dp))
                ChartLegendDot(ChalkinTeal, "Sesiones")
            }
            Spacer(Modifier.height(14.dp))
            Hairline()
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth()) {
                ChartSummary(
                    value = weeks.sumOf { it.blocks }.toString(),
                    label = "Bloques únicos",
                    modifier = Modifier.weight(1f),
                )
                ChartSummary(
                    value = weeks.sumOf { it.sessions }.toString(),
                    label = "Sesiones",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).background(color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = ChalkinMuted)
    }
}

@Composable
private fun ChartSummary(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = ChalkinInk,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = ChalkinMuted,
        )
    }
}

@Composable
private fun FriendRequestsCard(
    requests: List<es.chalkin.app.data.remote.FriendshipRequestDto>,
    onOpenAll: () -> Unit,
    onAccept: (es.chalkin.app.data.remote.FriendshipRequestDto) -> Unit,
    onReject: (es.chalkin.app.data.remote.FriendshipRequestDto) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Solicitudes de amistad",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "Ver todas",
                style = MaterialTheme.typography.labelLarge,
                color = ChalkinOrange,
                modifier = Modifier.clickable(onClick = onOpenAll),
            )
        }
        Spacer(Modifier.height(6.dp))
        requests.take(3).forEach { request ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                es.chalkin.app.ui.components.ProfileAvatar(
                    request.userUsername ?: "?",
                    request.userProfilePicture,
                    size = 40.dp,
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        request.userUsername ?: "Usuario",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "quiere ser tu amigo",
                        style = MaterialTheme.typography.bodySmall,
                        color = ChalkinMuted,
                    )
                }
                Button(
                    onClick = { onAccept(request) },
                    modifier = Modifier.height(34.dp),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = 10.dp,
                        vertical = 0.dp,
                    ),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF28A745)),
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Aceptar", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.width(6.dp))
                Surface(
                    color = ChalkinMuted.copy(alpha = 0.14f),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(34.dp)
                        .clickable { onReject(request) },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Rechazar",
                            tint = ChalkinMuted,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
        if (requests.size > 3) {
            Text(
                "Ver ${requests.size - 3} más…",
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenAll).padding(top = 4.dp),
            )
        }
        Hairline()
    }
}

@Composable
private fun CompetitionCard(
    competitions: List<CompetitionDto>,
    onOpenAll: () -> Unit,
) {
    Surface(
        color = ChalkinNavy,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Ligas",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Ver todas",
                    style = MaterialTheme.typography.labelLarge,
                    color = ChalkinTeal,
                    modifier = Modifier.clickable(onClick = onOpenAll),
                )
            }
            Spacer(Modifier.height(10.dp))
            if (competitions.isEmpty()) {
                Text(
                    text = "No hay ligas publicadas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.65f),
                )
            } else {
                competitions.take(2).forEach { competition ->
                    val today = LocalDate.now()
                    val end = runCatching { LocalDate.parse(competition.endDate) }.getOrNull()
                    val start = runCatching { LocalDate.parse(competition.startDate) }.getOrNull()
                    val finished = competition.status == "finished" || (end != null && end < today)
                    val upcoming = !finished && start != null && start > today
                    val group = when {
                        competition.status == "draft" -> "BORRADORES"
                        finished -> "FINALIZADAS"
                        upcoming -> "PRÓXIMAS"
                        else -> "EN CURSO"
                    }
                    Text(
                        text = group,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.48f),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = competition.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (finished) {
                                "terminó ${shortDate(competition.endDate)}"
                            } else if (upcoming) {
                                "empieza ${shortDate(competition.startDate)}"
                            } else {
                                "hasta ${shortDate(competition.endDate)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.62f),
                        )
                    }

                }
            }
        }
    }
}

@Composable
private fun CalendarSection(
    counts: Map<String, Int>,
    year: Int,
    monthNumber: Int,
    streak: Int,
    onMonthChange: (Int, Int) -> Unit,
) {
    val month = YearMonth.of(year, monthNumber)
    val currentMonth = YearMonth.now()
    val countsByDate = remember(counts) {
        counts.mapNotNull { (key, value) ->
            runCatching { LocalDate.parse(key) to value }.getOrNull()
        }.toMap()
    }
    val maxCount = countsByDate.values.maxOrNull()?.coerceAtLeast(1) ?: 1
    fun level(count: Int): Int {
        if (count <= 0) return 0
        if (maxCount <= 1) return 4
        val ratio = count.toFloat() / maxCount
        return when {
            ratio >= 0.75f -> 4
            ratio >= 0.5f -> 3
            ratio >= 0.25f -> 2
            else -> 1
        }
    }

    val firstDay = month.atDay(1)
    val offset = firstDay.dayOfWeek.value - 1
    val days = month.lengthOfMonth()
    val previousMonth = month.minusMonths(1)
    val nextMonth = month.plusMonths(1)
    val cells = buildList {
        for (i in offset - 1 downTo 0) {
            add(previousMonth.atDay(previousMonth.lengthOfMonth() - i))
        }
        for (day in 1..days) add(month.atDay(day))
        val remaining = (7 - ((offset + days) % 7)) % 7
        for (day in 1..remaining) add(nextMonth.atDay(day))
    }

    Column(Modifier.fillMaxWidth()) {
        Hairline()
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.CalendarMonth,
                contentDescription = null,
                tint = ChalkinTeal,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "Calendario de actividad",
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ChalkinInk,
            )
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .background(
                    Brush.linearGradient(listOf(ChalkinOrange, Color(0xFFF55A2A))),
                    CircleShape,
                )
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.LocalFireDepartment,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    streak.toString(),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    if (streak == 1) "semana consecutiva" else "semanas consecutivas",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = month
                .format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("es")))
                .replaceFirstChar { it.uppercase() },
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = ChalkinInk,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom").forEach {
                Text(
                    text = it,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ChalkinMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    val inMonth = YearMonth.from(date) == month
                    val count = countsByDate[date] ?: 0
                    val cellLevel = level(count)
                    val background = when (cellLevel) {
                        4 -> ChalkinOrange
                        3 -> Color(0xFFFF8B72)
                        2 -> Color(0xFFFFB8A8)
                        1 -> Color(0xFFFFE4DE)
                        else -> Color(0xFFF3F4F6)
                    }
                    val contentColor = if (cellLevel == 4) Color.White else ChalkinInk
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .padding(2.dp)
                            .alpha(if (inMonth) 1f else 0.4f)
                            .background(background, RoundedCornerShape(0.dp))
                            .then(
                                if (inMonth && date == LocalDate.now()) {
                                    Modifier.border(2.dp, ChalkinOrange, RoundedCornerShape(0.dp))
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = date.dayOfMonth.toString(),
                            fontSize = 12.sp,
                            fontWeight = if (cellLevel > 0) FontWeight.Bold else FontWeight.Medium,
                            color = contentColor,
                        )
                        if (cellLevel > 0) {
                            Box(
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 4.dp)
                                    .size(4.dp)
                                    .background(
                                        if (cellLevel == 4) Color.White else ChalkinOrange,
                                        CircleShape,
                                    ),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = {
                    val previous = month.minusMonths(1)
                    onMonthChange(previous.year, previous.monthValue)
                },
                modifier = Modifier.size(36.dp),
                shape = RoundedCornerShape(0.dp),
                border = androidx.compose.foundation.BorderStroke(2.dp, ChalkinOrange),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ChalkinOrange),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Mes anterior",
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(16.dp))
            OutlinedButton(
                onClick = {
                    val next = month.plusMonths(1)
                    onMonthChange(next.year, next.monthValue)
                },
                enabled = month < currentMonth,
                modifier = Modifier
                    .size(36.dp)
                    .alpha(if (month < currentMonth) 1f else 0.3f),
                shape = RoundedCornerShape(0.dp),
                border = androidx.compose.foundation.BorderStroke(2.dp, ChalkinOrange),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ChalkinOrange),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Mes siguiente",
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun AdminLabCard(onOpen: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Chalkin Lab",
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = ChalkinInk,
        )
        Text(
            "Abrir",
            style = MaterialTheme.typography.labelLarge,
            color = ChalkinOrange,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clickable(onClick = onOpen),
        )
    }
}

@Composable
private fun StartSessionDialog(
    gyms: List<es.chalkin.app.data.local.GymEntity>,
    onDismiss: () -> Unit,
    onStartHome: (String, String, String) -> Unit,
    onStartGym: (Int, String, String, String) -> Unit,
    onRefresh: () -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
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
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Subtítulo (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notas (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                TextButton(
                    onClick = { onStartHome(title, subtitle, notes) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Entrenar en casa")
                }
                HorizontalDivider(color = ChalkinBorder)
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
                                onClick = { onStartGym(gym.id, title, subtitle, notes) },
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

private fun shortDate(iso: String): String = runCatching {
    LocalDate.parse(iso)
        .format(DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es")))
        .removeSuffix(".")
}.getOrDefault(iso)
