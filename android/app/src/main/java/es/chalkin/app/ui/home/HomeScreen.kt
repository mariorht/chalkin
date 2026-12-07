package es.chalkin.app.ui.home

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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.R
import es.chalkin.app.data.local.SessionWithAscents
import es.chalkin.app.data.local.SyncState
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
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                DashboardStat(
                    icon = Icons.Default.LocalFireDepartment,
                    label = "SENDS ESTA\nSEMANA",
                    value = state.sendsThisWeek.toString(),
                    valueColor = ChalkinOrange,
                    modifier = Modifier.weight(1f),
                )
                DashboardStat(
                    icon = Icons.Default.Bolt,
                    label = "FLASHES",
                    value = state.flashesThisWeek.toString(),
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                DashboardStat(
                    icon = Icons.Default.CalendarMonth,
                    label = "SESIONES\nTOTALES",
                    value = state.totalSessions.toString(),
                    modifier = Modifier.weight(1f),
                )
                DashboardStat(
                    icon = Icons.Default.EmojiEvents,
                    label = "GRADO MÁXIMO",
                    value = state.maxGrade,
                    modifier = Modifier.weight(1f),
                    big = true,
                )
            }
            Spacer(Modifier.height(16.dp))
            Hairline()
            Spacer(Modifier.height(16.dp))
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
                        Text("Continuar actividad", fontWeight = FontWeight.Bold)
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
                        Icon(Icons.Default.Add, contentDescription = null)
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
                    border = androidx.compose.foundation.BorderStroke(1.dp, ChalkinBorder),
                ) {
                    Icon(Icons.Default.People, contentDescription = "Amigos")
                }
            }
            Spacer(Modifier.height(16.dp))
            Hairline()
            Spacer(Modifier.height(16.dp))
        }

        if (state.friendRequests.isNotEmpty()) {
            item {
                FriendRequestsCard(
                    requests = state.friendRequests,
                    onOpenAll = onOpenFriends,
                    onAccept = viewModel::acceptRequest,
                    onReject = viewModel::rejectRequest,
                )
                Spacer(Modifier.height(10.dp))
            }
        }

        item {
            val wrapped = state.wrapped
            if (wrapped == null || wrapped.available) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenWrapped(wrapped?.year) }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "CHALKIN WRAPPED" + (wrapped?.let { " ${it.year}" } ?: ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = ChalkinOrange,
                        )
                        Text(
                            wrapped?.let { "Tu ${it.year}, en vertical." }
                                ?: "Vuelve a ver tu año en vertical",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (wrapped != null) {
                            Text(
                                "${wrapped.sessions} sesiones · ${wrapped.blocks} bloques · " +
                                    "máx. ${wrapped.maxGrade ?: "—"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ChalkinMuted,
                            )
                        }
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = ChalkinMuted,
                    )
                }
                Hairline()
                Spacer(Modifier.height(8.dp))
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
                Spacer(Modifier.height(22.dp))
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
            Spacer(Modifier.height(22.dp))
        }

        if (state.weeklyActivity.isNotEmpty()) {
            item {
                WeeklyActivityChart(state.weeklyActivity)
                Spacer(Modifier.height(22.dp))
            }
        }

        item {
            SectionKicker("Tus sesiones")
            Spacer(Modifier.height(8.dp))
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
            items(state.sessions.take(5), key = { it.session.localId }) { item ->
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
private fun DashboardStat(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = ChalkinInk,
    big: Boolean = false,
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                icon,
                contentDescription = null,
                tint = ChalkinMuted,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ChalkinMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = value,
            style = if (big) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displayMedium,
            color = valueColor,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
private fun WeeklyActivityChart(weeks: List<WeekActivity>) {
    val max = maxOf(
        1,
        weeks.maxOfOrNull { maxOf(it.sessions, it.blocks) } ?: 1,
    )
    Column(Modifier.fillMaxWidth()) {
        Text(
            "Actividad últimas 8 semanas",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth().height(130.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            weeks.forEach { week ->
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Box(
                            Modifier
                                .width(9.dp)
                                .fillMaxHeight((week.blocks.toFloat() / max).coerceIn(.02f, 1f))
                                .background(ChalkinOrange, RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)),
                        )
                        Box(
                            Modifier
                                .width(9.dp)
                                .fillMaxHeight((week.sessions.toFloat() / max).coerceIn(.02f, 1f))
                                .background(ChalkinTeal, RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)),
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(week.label, style = MaterialTheme.typography.labelSmall, color = ChalkinMuted, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(ChalkinOrange, CircleShape))
            Spacer(Modifier.width(4.dp))
            Text("Bloques", style = MaterialTheme.typography.labelSmall, color = ChalkinMuted)
            Spacer(Modifier.width(12.dp))
            Box(Modifier.size(8.dp).background(ChalkinTeal, CircleShape))
            Spacer(Modifier.width(4.dp))
            Text("Sesiones", style = MaterialTheme.typography.labelSmall, color = ChalkinMuted)
            Spacer(Modifier.weight(1f))
            Text(
                "${weeks.sumOf { it.blocks }} bloques · ${weeks.sumOf { it.sessions }} sesiones",
                style = MaterialTheme.typography.labelSmall,
                color = ChalkinMuted,
            )
        }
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
        Spacer(Modifier.height(8.dp))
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
                Text(
                    request.userUsername ?: "Usuario",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { onReject(request) },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Rechazar",
                        tint = ChalkinMuted,
                    )
                }
                IconButton(
                    onClick = { onAccept(request) },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Aceptar",
                        tint = ChalkinSuccess,
                    )
                }
            }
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
    val countsByDate = remember(counts) {
        counts.mapNotNull { (key, value) ->
            runCatching { LocalDate.parse(key) to value }.getOrNull()
        }.toMap()
    }
    val dates = countsByDate.keys.toList()
    val firstDay = month.atDay(1)
    val offset = firstDay.dayOfWeek.value - 1
    val days = month.lengthOfMonth()
    val rows = ((offset + days) + 6) / 7

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Default.CalendarMonth,
            contentDescription = null,
            tint = ChalkinTeal,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "Calendario de actividad",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
    }

    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        Surface(color = ChalkinOrange, shape = CircleShape) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Default.LocalFireDepartment,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "$streak semanas consecutivas",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        }
    }

    Spacer(Modifier.height(18.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = {
            val previous = month.minusMonths(1)
            onMonthChange(previous.year, previous.monthValue)
        }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Mes anterior")
        }
        Text(
            text = month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("es")))
                .replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        IconButton(onClick = {
            val next = month.plusMonths(1)
            onMonthChange(next.year, next.monthValue)
        }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Mes siguiente")
        }
    }

    val monthSessions = countsByDate.entries
        .filter { YearMonth.from(it.key) == month }
        .sumOf { it.value }
    Text(
        if (monthSessions == 0) "Sin actividad este mes"
        else "$monthSessions sesión${if (monthSessions == 1) "" else "es"} este mes",
        style = MaterialTheme.typography.bodySmall,
        color = ChalkinMuted,
        modifier = Modifier.padding(bottom = 8.dp),
    )

    Row(Modifier.fillMaxWidth()) {
        listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom").forEach {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                color = ChalkinMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
    Spacer(Modifier.height(4.dp))

    repeat(rows) { row ->
        Row(Modifier.fillMaxWidth()) {
            repeat(7) { column ->
                val dayNumber = row * 7 + column - offset + 1
                val date = runCatching { month.atDay(dayNumber) }.getOrNull()
                val count = date?.let { countsByDate[it] } ?: 0
                val active = count > 0
                val today = date == LocalDate.now()
                val background = when {
                    count >= 4 -> ChalkinOrange
                    count == 3 -> Color(0xFFFF8B72)
                    count == 2 -> Color(0xFFFFB8A8)
                    count == 1 -> Color(0xFFFFE4DE)
                    date != null -> Color(0xFFF3F4F6)
                    else -> Color.Transparent
                }
                val contentColor = when {
                    count >= 4 -> Color.White
                    active -> ChalkinInk
                    else -> ChalkinMuted
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .padding(2.dp)
                        .background(background, RoundedCornerShape(6.dp))
                        .then(
                            if (today) {
                                Modifier.border(2.dp, ChalkinOrange, RoundedCornerShape(6.dp))
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (date != null) {
                        Text(
                            text = dayNumber.toString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor,
                            fontWeight = if (active || today) FontWeight.Bold else FontWeight.Normal,
                        )
                        if (active) {
                            Box(
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 4.dp)
                                    .size(4.dp)
                                    .background(
                                        if (count >= 4) Color.White else ChalkinOrange,
                                        CircleShape,
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Menos", style = MaterialTheme.typography.labelSmall, color = ChalkinMuted)
        Spacer(Modifier.width(6.dp))
        listOf(
            Color(0xFFF3F4F6),
            Color(0xFFFFE4DE),
            Color(0xFFFFB8A8),
            Color(0xFFFF8B72),
            ChalkinOrange,
        ).forEach { color ->
            Box(
                Modifier
                    .padding(horizontal = 2.dp)
                    .size(13.dp)
                    .background(color, RoundedCornerShape(3.dp)),
            )
        }
        Spacer(Modifier.width(6.dp))
        Text("Más", style = MaterialTheme.typography.labelSmall, color = ChalkinMuted)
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
            .padding(vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = formatDate(item.session.date),
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkinMuted,
                )
                Text(
                    text = item.session.title?.takeIf { it.isNotBlank() } ?: gymName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                item.session.subtitle?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = ChalkinMuted,
                    )
                }
                Text(
                    text = blocksLabel(item.ascents.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkinMuted,
                )
            }
            Text(
                text = when (item.session.syncState) {
                    SyncState.SYNCED -> "Sincronizada"
                    SyncState.ERROR -> "Error"
                    else -> "Pendiente"
                },
                style = MaterialTheme.typography.labelSmall,
                color = when (item.session.syncState) {
                    SyncState.SYNCED -> ChalkinSuccess
                    SyncState.ERROR -> MaterialTheme.colorScheme.error
                    else -> ChalkinWarning
                },
            )
        }
        Spacer(Modifier.height(8.dp))
        Hairline()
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

private fun consecutiveWeeks(dates: List<LocalDate>): Int {
    if (dates.isEmpty()) return 0
    val weeks = dates.map {
        val fields = WeekFields.ISO
        it.get(fields.weekBasedYear()) to it.get(fields.weekOfWeekBasedYear())
    }.distinct().sortedWith(compareBy({ it.first }, { it.second }))
    var best = 1
    var current = 1
    for (i in 1 until weeks.size) {
        val (py, pw) = weeks[i - 1]
        val (y, w) = weeks[i]
        val consecutive = (y == py && w == pw + 1) || (y == py + 1 && pw >= 52 && w == 1)
        current = if (consecutive) current + 1 else 1
        best = maxOf(best, current)
    }
    return best
}

private fun blocksLabel(count: Int): String =
    "$count bloque${if (count == 1) "" else "s"}"

private fun formatDate(iso: String): String = runCatching {
    LocalDate.parse(iso).format(
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es"))
    )
}.getOrDefault(iso)

private fun shortDate(iso: String): String = runCatching {
    LocalDate.parse(iso)
        .format(DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es")))
        .removeSuffix(".")
}.getOrDefault(iso)
