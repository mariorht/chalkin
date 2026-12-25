package es.chalkin.app.ui.competitions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.data.remote.CompetitionDto
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinNavy
import es.chalkin.app.ui.theme.ChalkinOrange
import es.chalkin.app.ui.theme.ChalkinTeal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun CompetitionsScreen(
    onBack: () -> Unit,
    onOpenCompetition: (Int) -> Unit,
    viewModel: CompetitionsViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(start = 6.dp, top = 8.dp, end = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "Ligas",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(14.dp))
                Text(
                    "Eventos y competiciones en tus gimnasios",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkinMuted,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
        }

        when {
            state.loading -> Text(
                "Cargando…",
                color = ChalkinMuted,
                modifier = Modifier.padding(20.dp),
            )
            state.error != null -> Text(
                state.error ?: "",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(20.dp),
            )
            state.items.isEmpty() -> Text(
                "No hay ligas publicadas.",
                color = ChalkinMuted,
                modifier = Modifier.padding(20.dp),
            )
            else -> LazyColumn(
                modifier = Modifier.padding(horizontal = 20.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.items, key = { it.id }) { competition ->
                    CompetitionCard(
                        competition = competition,
                        onClick = { onOpenCompetition(competition.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CompetitionCard(
    competition: CompetitionDto,
    onClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        shadowElevation = 2.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, ChalkinBorder),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                competition.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                buildString {
                    competition.gymName?.let { append(it).append(" · ") }
                    append(shortDate(competition.startDate))
                    append(" – ")
                    append(shortDate(competition.endDate))
                },
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(
                    text = when {
                        competition.isRunning -> "EN CURSO"
                        competition.status == "finished" -> "FINALIZADA"
                        else -> "PRÓXIMAMENTE"
                    },
                    background = if (competition.isRunning) {
                        ChalkinOrange.copy(alpha = 0.14f)
                    } else {
                        ChalkinMuted.copy(alpha = 0.12f)
                    },
                    color = if (competition.isRunning) ChalkinOrange else ChalkinMuted,
                )
                Pill(
                    text = "${competition.totalWeeks} SEMANAS",
                    background = ChalkinTeal.copy(alpha = 0.14f),
                    color = ChalkinTeal,
                )
            }
        }
    }
}

@Composable
private fun Pill(text: String, background: androidx.compose.ui.graphics.Color, color: androidx.compose.ui.graphics.Color) {
    Surface(color = background, shape = CircleShape) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

private fun shortDate(iso: String): String = runCatching {
    LocalDate.parse(iso)
        .format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es")))
        .replace(".", "")
}.getOrDefault(iso)
