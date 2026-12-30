package es.chalkin.app.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.data.remote.FriendsGymDto
import es.chalkin.app.ui.components.GradeDot
import es.chalkin.app.ui.components.Hairline
import es.chalkin.app.ui.components.SectionHeader
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinSuccess
import es.chalkin.app.ui.theme.ChalkinTeal
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import java.util.Locale

@Composable
fun StatsScreen(viewModel: StatsViewModel = hiltViewModel()) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose {}
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 0.dp),
    ) {
        StatsTabs(
            selected = state.tab,
            onSelect = viewModel::selectTab,
        )

        when (state.tab) {
            StatsTab.FRIENDS -> FriendsTab(
                state = state,
                onPeriod = viewModel::setFriendsPeriod,
            )
            StatsTab.TOTAL -> TotalStats(state)
            StatsTab.YEAR -> YearStats(state)
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun StatsTabs(selected: StatsTab, onSelect: (StatsTab) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceAround,
    ) {
        listOf(
            StatsTab.TOTAL to "Total",
            StatsTab.YEAR to "Último año",
            StatsTab.FRIENDS to "Amigos",
        ).forEach { (tab, label) ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSelect(tab) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected == tab) ChalkinInk else ChalkinMuted,
                    fontWeight = if (selected == tab) FontWeight.Bold else FontWeight.Medium,
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(if (selected == tab) ChalkinOrange else Color.Transparent),
                )
            }
        }
    }
    Hairline()
}

@Composable
private fun TotalStats(state: StatsUiState) {
    val stats = state.stats
    Spacer(Modifier.height(20.dp))
    SectionHeader("Resumen general", Icons.AutoMirrored.Filled.TrendingUp)
    Spacer(Modifier.height(16.dp))
    StatGrid(
        left = "Sesiones" to (stats?.totalSessions ?: state.localSessions).toString(),
        right = "Bloques únicos" to (stats?.uniqueAscents ?: state.localBlocks).toString(),
        left2 = "Encadenados" to (stats?.totalSends ?: 0).toString(),
        right2 = "Flashes" to (stats?.totalFlashes ?: 0).toString(),
    )
    Spacer(Modifier.height(22.dp))

    SectionHeader("Mejor grado", Icons.Default.EmojiEvents)
    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        BestGrade(
            value = stats?.maxGradeEver ?: "—",
            label = buildString {
                append("MÁXIMO HISTÓRICO")
                stats?.maxGradeEverGym?.let { append("\n($it)") }
            },
            color = ChalkinOrange,
            modifier = Modifier.weight(1f),
        )
        BestGrade(
            value = stats?.currentMaxGrade ?: "—",
            label = buildString {
                append("ÚLTIMO MES")
                stats?.currentMaxGradeGym?.let { append("\n($it)") }
            },
            color = ChalkinInk,
            modifier = Modifier.weight(1f),
        )
    }
    Spacer(Modifier.height(22.dp))

    SectionHeader("Distribución por grado.", Icons.Default.BarChart, tint = ChalkinMuted)
    Spacer(Modifier.height(12.dp))
    Text(
        "Bloques únicos",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
    )
    Spacer(Modifier.height(8.dp))
    Hairline()
    Spacer(Modifier.height(12.dp))

    val distribution = stats?.gradeDistribution.orEmpty().filter { it.count > 0 }
    val byGym = distribution
        .groupBy { it.gymName ?: "Sin gimnasio" }
        .toList()
        .sortedByDescending { pair -> pair.second.sumOf { it.count } }
    if (byGym.isEmpty()) {
        Text(
            "Aún no hay grados registrados.",
            style = MaterialTheme.typography.bodySmall,
            color = ChalkinMuted,
        )
    } else {
        byGym.forEach { (gymName, grades) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Home,
                    contentDescription = null,
                    tint = ChalkinTeal,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    gymName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(8.dp))
            Hairline()
            Spacer(Modifier.height(10.dp))
            val max = grades.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
            grades.sortedBy { it.relativeDifficulty }.forEach { grade ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.width(84.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GradeDot(grade.colorHex, 10.dp)
                        Spacer(Modifier.width(7.dp))
                        Text(
                            grade.label,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(18.dp)
                            .background(Color(0xFFF0F0F0)),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(grade.count.toFloat() / max)
                                .fillMaxHeight()
                                .background(ChalkinOrange),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        grade.count.toString(),
                        modifier = Modifier.width(28.dp),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End,
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
        }
    }

    val rope = stats?.ropeStats
    if (rope != null && rope.totalAscents > 0) {
        SectionHeader("Cuerda", Icons.AutoMirrored.Filled.TrendingUp, tint = ChalkinTeal)
        Spacer(Modifier.height(12.dp))
        StatGrid(
            left = "Vías" to rope.totalAscents.toString(),
            right = "Encadenadas" to rope.sends.toString(),
            left2 = "Flashes" to rope.flashes.toString(),
            right2 = "Máx. grado" to (rope.maxGrade ?: "—"),
        )
        Spacer(Modifier.height(22.dp))
    }

    val boards = stats?.boardStats
    if (boards != null && boards.totalAscents > 0) {
        SectionHeader("Placas", Icons.Default.Home, tint = ChalkinOrange)
        Spacer(Modifier.height(12.dp))
        StatGrid(
            left = "Bloques" to boards.totalAscents.toString(),
            right = "Encadenados" to boards.sends.toString(),
            left2 = "Flashes" to boards.flashes.toString(),
            right2 = "Máx. grado" to (boards.maxGrade ?: "—"),
        )
        Spacer(Modifier.height(12.dp))
        boards.byType.forEach { type ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    boardLabel(type.boardType),
                    modifier = Modifier.weight(1f),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                )
                Text(
                    "${type.totalAscents} · máx. ${type.maxGrade ?: "—"}",
                    color = ChalkinMuted,
                    fontSize = 12.5.sp,
                )
            }
            Hairline()
        }
        Spacer(Modifier.height(22.dp))
    }

    SectionHeader("Por gimnasio", Icons.Default.Home, tint = ChalkinTeal)
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth()) {
        Text(
            "GIMNASIO",
            modifier = Modifier.weight(1f),
            fontSize = 10.5.sp,
            letterSpacing = 1.sp,
            color = ChalkinMuted,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "SESIONES",
            modifier = Modifier.width(88.dp),
            fontSize = 10.5.sp,
            letterSpacing = 1.sp,
            color = ChalkinMuted,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            "BLOQUES",
            modifier = Modifier.width(88.dp),
            fontSize = 10.5.sp,
            letterSpacing = 1.sp,
            color = ChalkinMuted,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
    Spacer(Modifier.height(8.dp))
    Hairline()
    stats?.gymBreakdown.orEmpty().forEach { gym ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                gym.gymName,
                modifier = Modifier.weight(1f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                gym.totalSessions.toString(),
                modifier = Modifier.width(88.dp),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                gym.totalAscents.toString(),
                modifier = Modifier.width(88.dp),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
        Hairline()
    }

    state.error?.let {
        Spacer(Modifier.height(10.dp))
        Text(it, style = MaterialTheme.typography.bodySmall, color = ChalkinMuted)
    }
}

@Composable
private fun YearStats(state: StatsUiState) {
    val yearly = state.yearly
    Spacer(Modifier.height(20.dp))
    SectionHeader("Último año (bloques únicos)", Icons.Default.DateRange, tint = ChalkinMuted)
    Spacer(Modifier.height(16.dp))
    StatGrid(
        left = "Sesiones" to (yearly?.totalSessions ?: state.localSessions).toString(),
        right = "Bloques únicos" to (yearly?.totalAscents ?: state.localBlocks).toString(),
        left2 = "Encadenados" to (yearly?.totalSends ?: 0).toString(),
        right2 = "Flashes" to (yearly?.totalFlashes ?: 0).toString(),
    )
    Spacer(Modifier.height(22.dp))

    SectionHeader("Mejor grado del año", Icons.Default.EmojiEvents, tint = Color(0xFFB8860B))
    Spacer(Modifier.height(14.dp))
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            yearly?.maxGrade ?: "—",
            style = MaterialTheme.typography.headlineLarge,
            color = ChalkinOrange,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            "GRADO MÁXIMO",
            style = MaterialTheme.typography.labelSmall,
            color = ChalkinMuted,
            fontWeight = FontWeight.Bold,
        )
    }
    Spacer(Modifier.height(22.dp))

    SectionHeader("Evolución mensual (bloques únicos)", Icons.AutoMirrored.Filled.TrendingUp, tint = ChalkinMuted)
    Spacer(Modifier.height(14.dp))
    val months = yearly?.monthlyStats.orEmpty()
    if (months.isEmpty()) {
        Text("Aún no hay datos mensuales.", style = MaterialTheme.typography.bodySmall, color = ChalkinMuted)
    } else {
        val max = months.maxOfOrNull {
            if (it.uniqueAscents > 0) it.uniqueAscents else it.sends
        }?.coerceAtLeast(1) ?: 1
        Row(
            modifier = Modifier.fillMaxWidth().height(170.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            months.forEach { month ->
                val value = if (month.uniqueAscents > 0) month.uniqueAscents else month.sends
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Text(
                        value.toString(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = ChalkinInk,
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        Modifier
                            .width(18.dp)
                            .height((value.toFloat() / max * 120).dp.coerceAtLeast(2.dp))
                            .background(
                                ChalkinOrange,
                                RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp),
                            ),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(month.month, fontSize = 9.sp, color = ChalkinMuted)
                }
            }
        }
    }
    if (state.error != null) {
        Spacer(Modifier.height(12.dp))
        Text(state.error ?: "", style = MaterialTheme.typography.bodySmall, color = ChalkinMuted)
    }
}

@Composable
private fun StatGrid(
    left: Pair<String, String>,
    right: Pair<String, String>,
    left2: Pair<String, String>,
    right2: Pair<String, String>,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        StatValue(left.first, left.second, Modifier.weight(1f))
        StatValue(right.first, right.second, Modifier.weight(1f))
    }
    Spacer(Modifier.height(20.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        StatValue(left2.first, left2.second, Modifier.weight(1f))
        StatValue(right2.first, right2.second, Modifier.weight(1f))
    }
}

@Composable
private fun StatValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.displayMedium,
            color = ChalkinInk,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = label.uppercase(Locale.forLanguageTag("es")),
            style = MaterialTheme.typography.labelSmall,
            color = ChalkinMuted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun BestGrade(
    value: String,
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineLarge,
            color = color,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ChalkinMuted,
        )
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FriendsTab(
    state: StatsUiState,
    onPeriod: (String) -> Unit,
) {
    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth()) {
        PeriodButton(
            text = "Total",
            icon = Icons.Default.BarChart,
            selected = state.friendsPeriod == "total",
            modifier = Modifier.weight(1f),
        ) { onPeriod("total") }
        PeriodButton(
            text = "Último año",
            icon = Icons.Default.DateRange,
            selected = state.friendsPeriod == "year",
            modifier = Modifier.weight(1f),
        ) { onPeriod("year") }
    }
    Spacer(Modifier.height(22.dp))

    if (state.friendsLoading) {
        Text("Cargando…", color = ChalkinMuted)
        return
    }
    val leaderboard = state.friends
    if (leaderboard == null) {
        Text(state.error ?: "No se pudo cargar el ranking.", color = ChalkinMuted)
        return
    }
    val gyms = leaderboard.gyms.sortedByDescending { gym ->
        gym.userTotals.sumOf { it.totalSends }
    }
    if (gyms.isEmpty()) {
        Text(
            "Añade amigos para comparar.",
            color = ChalkinMuted,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
            textAlign = TextAlign.Center,
        )
        return
    }
    gyms.forEachIndexed { index, gym ->
        if (index > 0) {
            Spacer(Modifier.height(26.dp))
            Box(Modifier.fillMaxWidth().height(3.dp).background(ChalkinBorder))
            Spacer(Modifier.height(20.dp))
        }
        FriendsGymCard(gym)
    }
}

@Composable
private fun PeriodButton(
    text: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(top = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) ChalkinInk else ChalkinMuted,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text,
                fontSize = 14.sp,
                color = if (selected) ChalkinInk else ChalkinMuted,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(7.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(if (selected) ChalkinOrange else Color.Transparent),
        )
    }
}

private val FriendUserColors = listOf(
    Color(0xFFFF6B35),
    Color(0xFF2EC4B6),
    Color(0xFF7C3AED),
    Color(0xFFF59E0B),
    Color(0xFFEC4899),
    Color(0xFF10B981),
    Color(0xFF6366F1),
    Color(0xFFEF4444),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FriendsGymCard(gym: FriendsGymDto) {
    val currentUser = gym.userTotals.firstOrNull { it.isCurrentUser }
    val topFriends = gym.userTotals
        .filter { !it.isCurrentUser }
        .sortedByDescending { it.totalSends }
        .take(3)
    val users = (listOfNotNull(currentUser) + topFriends)
    val colorByUser = users.mapIndexed { index, user ->
        user.userId to FriendUserColors[index % FriendUserColors.size]
    }.toMap()

    val maxSends = gym.grades
        .flatMap { it.users }
        .filter { it.userId in colorByUser }
        .maxOfOrNull { it.sends }
        ?.coerceAtLeast(1) ?: 1

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.Home,
                contentDescription = null,
                tint = ChalkinTeal,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                gym.gymName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(9.dp))
        Hairline()
        Spacer(Modifier.height(14.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            users.forEach { user ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(12.dp)
                            .background(
                                colorByUser[user.userId] ?: ChalkinMuted,
                                RoundedCornerShape(3.dp),
                            ),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        user.username + if (user.isCurrentUser) " (tú)" else "",
                        fontSize = 12.5.sp,
                        color = if (user.isCurrentUser) ChalkinOrange else ChalkinInk,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        gym.grades.forEach { grade ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.width(84.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .background(gradeColor(grade.color), CircleShape),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        grade.label,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    users.forEach { user ->
                        val sends = grade.users
                            .firstOrNull { it.userId == user.userId }
                            ?.sends ?: 0
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(18.dp)
                                    .background(Color(0xFFF0F0F0)),
                            ) {
                                if (sends > 0) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth(sends.toFloat() / maxSends)
                                            .fillMaxHeight()
                                            .background(colorByUser[user.userId] ?: ChalkinMuted),
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                sends.toString(),
                                modifier = Modifier.width(28.dp),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.End,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Hairline()
        Spacer(Modifier.height(14.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.EmojiEvents,
                contentDescription = null,
                tint = ChalkinInk,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                "Total bloques únicos",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(8.dp))
        users.forEach { user ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    user.rank.toString(),
                    modifier = Modifier.width(24.dp),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = when (user.rank) {
                        1 -> Color(0xFFF59E0B)
                        2 -> Color(0xFF9CA3AF)
                        3 -> Color(0xFFB45309)
                        else -> ChalkinInk
                    },
                )
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .background(
                            colorByUser[user.userId] ?: ChalkinMuted,
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        user.username.firstOrNull()?.uppercase() ?: "?",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    user.username,
                    modifier = Modifier.weight(1f),
                    fontSize = 13.5.sp,
                    color = if (user.isCurrentUser) ChalkinOrange else ChalkinInk,
                    fontWeight = if (user.isCurrentUser) FontWeight.SemiBold else FontWeight.Medium,
                )
                Text(
                    user.totalSends.toString(),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

private fun boardLabel(boardType: String): String = when (boardType) {
    "kilter" -> "Kilter Board"
    "moonboard" -> "MoonBoard"
    "tension" -> "Tension"
    "shiny_wall" -> "Shiny Wall"
    "quantum" -> "Quantum Board"
    else -> "Otra placa"
}

private fun gradeColor(hex: String?): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(ChalkinMuted)
