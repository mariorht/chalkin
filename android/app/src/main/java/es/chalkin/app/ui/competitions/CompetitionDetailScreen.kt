package es.chalkin.app.ui.competitions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.data.remote.CompetitionLeaderboardDto
import es.chalkin.app.data.remote.LeaderboardEntryDto
import es.chalkin.app.ui.components.Hairline
import es.chalkin.app.ui.components.ProfileAvatar
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import es.chalkin.app.ui.theme.ChalkinSuccess
import es.chalkin.app.ui.theme.ChalkinTeal

@Composable
fun CompetitionDetailScreen(
    onBack: () -> Unit,
    viewModel: CompetitionDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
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
                Icon(Icons.Default.ArrowBack, contentDescription = "Volver")
            }
            Text(
                "Liga",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }

        if (state.loading) {
            Text("Cargando…", color = ChalkinMuted, modifier = Modifier.padding(vertical = 24.dp))
            return@Column
        }
        val data = state.data
        if (data == null) {
            Text(
                state.error ?: "No se pudo cargar la liga.",
                color = ChalkinMuted,
                modifier = Modifier.padding(vertical = 24.dp),
            )
            return@Column
        }

        Spacer(Modifier.height(8.dp))
        Text(
            data.competitionName,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
        )
        data.gymName?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = ChalkinMuted)
        }
        state.competition?.description?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = ChalkinMuted)
        }
        state.competition?.let { competition ->
            Spacer(Modifier.height(4.dp))
            Text(
                "${competition.startDate} – ${competition.endDate} · ${competition.totalWeeks} semanas",
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(
                if (data.status == "finished") "FINALIZADA"
                else if (data.status == "draft") "BORRADOR"
                else "EN CURSO",
                if (data.status == "active") ChalkinTeal.copy(alpha = 0.14f) else ChalkinMuted.copy(alpha = 0.12f),
                if (data.status == "active") ChalkinTeal else ChalkinMuted,
            )
            Pill(
                "${data.weeks.size} SEMANAS",
                ChalkinMuted.copy(alpha = 0.12f),
                ChalkinMuted,
            )
        }

        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WeekChip("Total", state.week == 0) { viewModel.selectWeek(0) }
            data.weeks.forEach { week ->
                WeekChip(
                    text = if (week.isRest) "S${week.week} · descanso" else "S${week.week}",
                    selected = state.week == week.week,
                    highlight = week.isCurrent,
                ) { viewModel.selectWeek(week.week) }
            }
        }
        state.competition?.points?.takeIf { it.isNotEmpty() }?.let { points ->
            Spacer(Modifier.height(14.dp))
            Text("Puntos por grado", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                points.forEach { point ->
                    Surface(
                        color = gradeColor(point.colorHex).copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            "${point.label ?: "Grado"} · ${point.points} pts",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
        if (state.restricted) {
            Spacer(Modifier.height(16.dp))
            Text(
                "Solo los participantes pueden ver la clasificación de esta liga.",
                color = ChalkinMuted,
            )
        } else {
        val weeklyTotals = data.weekly.map { week -> week.sumOf { it.points } }
        var participantId by remember(data.competitionId) { mutableStateOf<Int?>(null) }
        val participants = data.total
        val series = if (participantId == null) {
            weeklyTotals
        } else {
            var accumulated = 0
            data.weekly.map { week ->
                accumulated += week.firstOrNull { it.userId == participantId }?.points ?: 0
                accumulated
            }
        }
        val selectedName = participants.firstOrNull { it.userId == participantId }?.username
        if (participants.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text("Progreso por semana", fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf<Pair<Int?, String>>(null to "Todos") +
                    participants.map { it.userId to if (it.isMe) "Tú" else it.username }
                .forEach { (id, label) ->
                    Surface(
                        color = if (participantId == id) {
                            ChalkinOrange.copy(alpha = 0.16f)
                        } else {
                            ChalkinMuted.copy(alpha = 0.10f)
                        },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.clickable { participantId = id },
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (participantId == id) ChalkinOrange else ChalkinMuted,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        if (series.any { it > 0 } || participantId != null) {
            if (selectedName != null) {
                Text(
                    "Acumulado de $selectedName",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkinMuted,
                )
                Spacer(Modifier.height(6.dp))
            }
            val maxWeek = series.maxOrNull()?.coerceAtLeast(1) ?: 1
            Row(
                modifier = Modifier.fillMaxWidth().height(90.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                series.forEachIndexed { index, total ->
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Box(
                            Modifier
                                .width(12.dp)
                                .height((total.toFloat() / maxWeek * 64).dp.coerceAtLeast(2.dp))
                                .background(
                                    if (state.week == index + 1) ChalkinOrange else ChalkinTeal,
                                    RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp),
                                ),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "S${index + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChalkinMuted,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Hairline()
        Spacer(Modifier.height(10.dp))

        val entries = if (state.week == 0) {
            data.total
        } else {
            data.weekly.getOrNull(state.week - 1).orEmpty()
        }
        val selectedWeek = data.weeks.firstOrNull { it.week == state.week }
        if (selectedWeek?.isRest == true) {
            Text(
                "Semana de descanso: no hay puntos en juego.",
                color = ChalkinMuted,
                modifier = Modifier.padding(vertical = 20.dp),
            )
        } else if (entries.isEmpty()) {
            Text(
                "Todavía no hay puntos registrados.",
                color = ChalkinMuted,
                modifier = Modifier.padding(vertical = 20.dp),
            )
        } else {
            entries.forEachIndexed { index, entry ->
                LeaderboardRow(index + 1, entry)
                if (state.week == 0 && entry.breakdown.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 34.dp, bottom = 8.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        entry.breakdown.forEach { grade ->
                            Surface(
                                color = gradeColor(grade.colorHex).copy(alpha = 0.18f),
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    "${grade.label ?: "Grado"} ×${grade.count}",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
                Hairline()
            }
        }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun LeaderboardRow(rank: Int, entry: LeaderboardEntryDto) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            rank.toString(),
            modifier = Modifier.width(24.dp),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = when (rank) {
                1 -> Color(0xFFF59E0B)
                2 -> Color(0xFF9CA3AF)
                3 -> Color(0xFFB45309)
                else -> ChalkinMuted
            },
        )
        ProfileAvatar(entry.username, entry.profilePicture, size = 38.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                entry.username + if (entry.isMe) " (tú)" else "",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (entry.isMe) ChalkinOrange else ChalkinInk,
            )
            Text(
                "${entry.scoredBoulders} bloque${if (entry.scoredBoulders == 1) "" else "s"}",
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
            )
        }
        Text(
            "${entry.points}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
        )
        Spacer(Modifier.width(4.dp))
        Text("pts", style = MaterialTheme.typography.bodySmall, color = ChalkinMuted)
    }
}

@Composable
private fun WeekChip(text: String, selected: Boolean, highlight: Boolean = false, onClick: () -> Unit) {
    Surface(
        color = if (selected) ChalkinOrange else Color.Transparent,
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (highlight && !selected) ChalkinTeal else ChalkinBorder,
        ),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Color.White else ChalkinInk,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun Pill(text: String, background: Color, color: Color) {
    Surface(color = background, shape = CircleShape) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

private fun gradeColor(hex: String?): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(ChalkinTeal)
