package es.chalkin.app.ui.stats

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.data.remote.FriendsGymDto
import es.chalkin.app.data.remote.FriendsLeaderboardDto
import es.chalkin.app.ui.components.GradientAvatar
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
                        .width(70.dp)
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
    SectionHeader("Resumen general", Icons.Default.TrendingUp)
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

    SectionHeader("Distribución por grado", Icons.Default.BarChart)
    Spacer(Modifier.height(14.dp))
    val distribution = stats?.gradeDistribution.orEmpty()
        .filter { it.count > 0 }
        .sortedBy { it.relativeDifficulty }
    if (distribution.isEmpty()) {
        Text(
            "Aún no hay grados registrados.",
            style = MaterialTheme.typography.bodySmall,
            color = ChalkinMuted,
        )
    } else {
        distribution.take(10).forEach { grade ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GradeDot(grade.colorHex, 12.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    grade.label,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    grade.count.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Hairline()
        }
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
    SectionHeader("Último año", Icons.Default.TrendingUp)
    Spacer(Modifier.height(16.dp))
    StatGrid(
        left = "Sesiones" to (yearly?.totalSessions ?: state.localSessions).toString(),
        right = "Bloques" to (yearly?.totalSends ?: state.localBlocks).toString(),
        left2 = "Flashes" to (yearly?.totalFlashes ?: 0).toString(),
        right2 = "Mejor grado" to (yearly?.maxGrade ?: "—"),
    )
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


@Composable
private fun FriendsTab(
    state: StatsUiState,
    onPeriod: (String) -> Unit,
) {
    Spacer(Modifier.height(16.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PeriodChip("Total", state.friendsPeriod == "total") { onPeriod("total") }
        PeriodChip("Último año", state.friendsPeriod == "year") { onPeriod("year") }
    }
    Spacer(Modifier.height(16.dp))

    if (state.friendsLoading) {
        Text("Cargando ranking…", color = ChalkinMuted)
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
            "Añade amigos para comparar vuestros bloques.",
            color = ChalkinMuted,
            style = MaterialTheme.typography.bodyMedium,
        )
        return
    }
    val hasFriends = gyms.any { it.userTotals.size > 1 }
    if (!hasFriends) {
        Text(
            "Añade amigos para comparar vuestros bloques.",
            color = ChalkinMuted,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(12.dp))
    }
    gyms.forEach { gym ->
        FriendsGymCard(gym)
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun PeriodChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) ChalkinInk else ChalkinMuted,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
        Spacer(Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .width(58.dp)
                .height(2.dp)
                .background(if (selected) ChalkinOrange else Color.Transparent),
        )
    }
}

@Composable
private fun FriendsGymCard(gym: FriendsGymDto) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        shadowElevation = 2.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, ChalkinBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Home, contentDescription = null, tint = ChalkinOrange, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    gym.gymName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(12.dp))
            val totals = gym.userTotals.sortedByDescending { it.totalSends }.take(4)
            val max = totals.maxOfOrNull { it.totalSends }?.coerceAtLeast(1) ?: 1
            totals.forEachIndexed { index, user ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GradientAvatar(user.username, size = 30.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        user.username + if (user.isCurrentUser) " (tú)" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (user.isCurrentUser) ChalkinOrange else ChalkinInk,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${user.totalSends}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .background(ChalkinBorder, CircleShape),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(user.totalSends.toFloat() / max)
                            .height(5.dp)
                            .background(
                                listOf(ChalkinOrange, ChalkinTeal, ChalkinSuccess, Color(0xFF7C3AED))[index % 4],
                                CircleShape,
                            ),
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
