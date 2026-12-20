package es.chalkin.app.ui.feed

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.data.remote.FeedItemDto
import es.chalkin.app.ui.components.ProfileAvatar
import es.chalkin.app.ui.components.formatCompactDurationMinutes
import es.chalkin.app.ui.components.Hairline
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinSuccess
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun FeedScreen(
    onOpenRemoteSession: (Int) -> Unit = {},
    onOpenLocalSession: (Long) -> Unit = {},
    onOpenUser: (Int) -> Unit = {},
    onOpenFriends: () -> Unit = {},
    viewModel: FeedViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose {}
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        if (state.loading) {
            item {
                Text(
                    "Cargando actividad…",
                    color = ChalkinMuted,
                    modifier = Modifier.padding(top = 20.dp),
                )
            }
        } else if (state.error != null) {
            item {
                Text(
                    state.error ?: "",
                    color = ChalkinMuted,
                    modifier = Modifier.padding(top = 20.dp),
                )
            }
        } else if (state.items.isEmpty()) {
            item {
                Text(
                    "Todavía no hay actividad.",
                    color = ChalkinMuted,
                    modifier = Modifier.padding(top = 20.dp),
                )
            }
        } else {
            if (!state.hasFriends) {
                item {
                    androidx.compose.material3.Surface(
                        color = ChalkinMuted.copy(alpha = 0.08f),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Añade amigos para ver su actividad en el feed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ChalkinMuted,
                                modifier = Modifier.weight(1f),
                            )
                            androidx.compose.material3.TextButton(onClick = onOpenFriends) {
                                Text("Buscar amigos", color = ChalkinInk)
                            }
                        }
                    }
                }
            }
            items(state.items, key = { it.sessionId }) { item ->
                FeedRow(
                    item = item,
                    onClick = {
                        if (item.isOwn) {
                            viewModel.openSession(item) { localId ->
                                onOpenLocalSession(localId)
                            }
                        } else {
                            onOpenRemoteSession(item.sessionId)
                        }
                    },
                    onOpenUser = { onOpenUser(item.userId) },
                )
            }
            if (state.hasMore) {
                item {
                    androidx.compose.material3.TextButton(
                        onClick = viewModel::loadMore,
                        enabled = !state.loadingMore,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            if (state.loadingMore) "Cargando…" else "Cargar más actividad",
                            color = ChalkinMuted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FeedRow(
    item: FeedItemDto,
    onDelete: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    onOpenUser: ((Int) -> Unit)? = null,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
            .padding(vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier.then(
                    if (onOpenUser != null) {
                        Modifier.clickable { onOpenUser(item.userId) }
                    } else {
                        Modifier
                    }
                ),
            ) {
                ProfileAvatar(item.username, item.profilePicture, size = 56.dp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.username,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = if (onOpenUser != null) {
                            Modifier.clickable { onOpenUser(item.userId) }
                        } else {
                            Modifier
                        },
                    )
                    if (item.isOwn) {
                        Text(
                            text = " (tú)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF4F6BFF),
                        )
                    }
                    if (item.activityType == "home") {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            color = ChalkinMuted.copy(alpha = 0.12f),
                            shape = CircleShape,
                        ) {
                            Text(
                                "En casa",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChalkinMuted,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                item.title?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                item.subtitle?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = ChalkinMuted,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Place,
                        contentDescription = null,
                        tint = ChalkinMuted,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = item.gymName ?: "Entrenamiento en casa",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChalkinMuted,
                    )
                }
                if (item.endedAt != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.AccessTime,
                            contentDescription = null,
                            tint = ChalkinMuted,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = durationLabel(item),
                            style = MaterialTheme.typography.bodySmall,
                            color = ChalkinMuted,
                        )
                    }
                } else {
                    Spacer(Modifier.height(5.dp))
                    Surface(color = ChalkinSuccess.copy(alpha = 0.14f), shape = CircleShape) {
                        Text(
                            "● En curso",
                            color = ChalkinSuccess,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = dateLabel(item.date),
                    style = MaterialTheme.typography.labelMedium,
                    color = ChalkinMuted,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = shortDate(item.date),
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkinMuted,
                )
                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Borrar sesión",
                            tint = ChalkinMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            FeedStat(
                item.totalAscents.toString(),
                if (item.ropeAscents + item.boardAscents > 0) "REGISTROS" else "BLOQUES",
            )
            FeedStat(item.flashes.toString(), "FLASHES")
            FeedStat(item.sends.toString(), "ENCADENADOS")
            FeedStat(item.maxGradeLabel ?: "—", "MÁX.\nGRADO")
        }
        if (item.ropeAscents + item.boardAscents > 0) {
            Spacer(Modifier.height(8.dp))
            Text(
                "${item.boulderAscents} bloques · ${item.ropeAscents} vías · ${item.boardAscents} placas",
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
            )
        }
        Spacer(Modifier.height(14.dp))
        Hairline()
    }
}

@Composable
private fun FeedStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.headlineMedium,
            color = ChalkinInk,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = ChalkinMuted,
            textAlign = TextAlign.Center,
        )
    }
}

private fun dateLabel(iso: String): String {
    val date = runCatching { LocalDate.parse(iso) }.getOrNull() ?: return ""
    return when (date) {
        LocalDate.now() -> "Hoy"
        LocalDate.now().minusDays(1) -> "Ayer"
        else -> date.format(DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es")))
    }
}

private fun shortDate(iso: String): String {
    val date = runCatching { LocalDate.parse(iso) }.getOrNull() ?: return iso
    return date.format(DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es")))
        .removeSuffix(".")
}

private fun durationLabel(item: FeedItemDto): String {
    val start = item.startedAt?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
    val end = item.endedAt?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
    if (start == null || end == null) return "—"
    val minutes = Duration.between(start, end).toMinutes().coerceAtLeast(0)
    return formatCompactDurationMinutes(minutes)
}
