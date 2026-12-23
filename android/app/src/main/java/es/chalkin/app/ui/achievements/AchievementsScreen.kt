package es.chalkin.app.ui.achievements

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.data.remote.AchievementItemDto
import es.chalkin.app.ui.components.Hairline
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import es.chalkin.app.ui.theme.ChalkinSurfaceVariant

private enum class StatusFilter { ALL, UNLOCKED, LOCKED }

@Composable
fun AchievementsScreen(
    onBack: () -> Unit,
    viewModel: AchievementsViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    var statusFilter by remember { mutableStateOf(StatusFilter.ALL) }
    var categoryFilter by remember { mutableStateOf<String?>(null) }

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
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
            }
            Text(
                text = if (state.isOwn) "Mis logros" else "Logros de ${state.data?.username ?: ""}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (state.loading) {
            Text(
                "Cargando logros…",
                color = ChalkinMuted,
                modifier = Modifier.padding(vertical = 24.dp),
            )
            return@Column
        }

        val data = state.data
        if (data == null) {
            Text(
                state.error ?: "No se pudieron cargar los logros.",
                color = ChalkinMuted,
                modifier = Modifier.padding(vertical = 24.dp),
            )
            return@Column
        }

        val pct = if (data.totalCount > 0) ((data.unlockedCount * 100f) / data.totalCount).roundToInt() else 0
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Column {
                Text(
                    "$pct% de medallas · ${data.unlockedTiersCount} de ${data.totalTiersCount} niveles",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkinMuted,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "${data.unlockedCount}",
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = ChalkinInk,
                    )
                    Text(
                        " / ${data.totalCount}",
                        style = MaterialTheme.typography.titleMedium,
                        color = ChalkinMuted,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                Text("MEDALLAS", style = MaterialTheme.typography.labelSmall, color = ChalkinMuted)
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(ChalkinSurfaceVariant),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(if (data.totalCount > 0) data.unlockedCount.toFloat() / data.totalCount else 0f)
                    .height(6.dp)
                    .background(ChalkinOrange),
            )
        }

        Spacer(Modifier.height(16.dp))
        // Status filter tabs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            StatusTab(
                label = "Todos (${data.totalCount})",
                active = statusFilter == StatusFilter.ALL,
                onClick = { statusFilter = StatusFilter.ALL },
            )
            StatusTab(
                label = "Conseguidos (${data.unlockedCount})",
                active = statusFilter == StatusFilter.UNLOCKED,
                onClick = { statusFilter = StatusFilter.UNLOCKED },
            )
            StatusTab(
                label = "Pendientes (${data.totalCount - data.unlockedCount})",
                active = statusFilter == StatusFilter.LOCKED,
                onClick = { statusFilter = StatusFilter.LOCKED },
            )
        }
        Hairline()
        Spacer(Modifier.height(10.dp))

        // Category chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CategoryChip(
                label = "Todas",
                dotColor = null,
                active = categoryFilter == null,
                onClick = { categoryFilter = null },
            )
            data.categories.forEach { cat ->
                val color = runCatching { Color(android.graphics.Color.parseColor(cat.color)) }
                    .getOrDefault(ChalkinOrange)
                CategoryChip(
                    label = "${cat.name} (${cat.unlockedCount}/${cat.totalCount})",
                    dotColor = color,
                    active = categoryFilter == cat.id,
                    onClick = { categoryFilter = cat.id },
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        val filtered = data.achievements.filter { item ->
            val statusOk = when (statusFilter) {
                StatusFilter.ALL -> true
                StatusFilter.UNLOCKED -> item.unlockedTier > 0
                StatusFilter.LOCKED -> item.unlockedTier == 0
            }
            val catOk = categoryFilter == null || item.category == categoryFilter
            statusOk && catOk
        }

        val groups = data.categories.mapNotNull { cat ->
            val list = filtered.filter { it.category == cat.id }
            if (list.isEmpty()) null else cat to list
        }

        if (groups.isEmpty()) {
            Text(
                "No hay logros en este filtro.",
                color = ChalkinMuted,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(vertical = 24.dp),
            )
        } else {
            groups.forEach { (cat, list) ->
                val catColor = runCatching { Color(android.graphics.Color.parseColor(cat.color)) }
                    .getOrDefault(ChalkinOrange)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .background(catColor, CircleShape),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            cat.name.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = ChalkinInk,
                        )
                    }
                    Text(
                        "${cat.unlockedCount} / ${cat.totalCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ChalkinMuted,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Hairline()
                Spacer(Modifier.height(12.dp))

                list.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowItems.forEach { item ->
                            MedalTile(
                                item = item,
                                onClick = { viewModel.openDetail(item.key) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat((3 - rowItems.size).coerceAtLeast(0)) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    val selected = state.selectedKey?.let { key ->
        state.data?.achievements?.firstOrNull { it.key == key }
    }
    if (selected != null) {
        val catName = state.data?.categories?.firstOrNull { it.id == selected.category }?.name
            ?: selected.category
        AchievementDetailDialog(
            item = selected,
            categoryName = catName,
            onDismiss = viewModel::closeDetail,
        )
    }
}

@Composable
private fun StatusTab(label: String, active: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clickable(onClick = onClick).padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (active) ChalkinInk else ChalkinMuted,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .width(44.dp)
                .height(2.dp)
                .background(if (active) ChalkinOrange else Color.Transparent),
        )
    }
}

@Composable
private fun CategoryChip(
    label: String,
    dotColor: Color?,
    active: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (active) ChalkinSurfaceVariant else Color.Transparent,
        border = BorderStroke(1.dp, if (active) ChalkinInk else ChalkinBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (dotColor != null) {
                Box(modifier = Modifier.size(8.dp).background(dotColor, CircleShape))
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) ChalkinInk else ChalkinMuted,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun MedalTile(
    item: AchievementItemDto,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unlocked = item.unlockedTier > 0
    Column(
        modifier = modifier.clickable(onClick = onClick).padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ChalkinMedal(
            displayTier = item.displayTier,
            colorHex = item.color,
            icon = item.icon,
            pill = item.pill,
            width = 78.dp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (unlocked) ChalkinInk else ChalkinMuted,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = if (unlocked) formatAchievementDate(item.unlockedAt) else item.progressText,
            style = MaterialTheme.typography.labelSmall,
            color = ChalkinMuted,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AchievementDetailDialog(
    item: AchievementItemDto,
    categoryName: String,
    onDismiss: () -> Unit,
) {
    val accent = runCatching { Color(android.graphics.Color.parseColor(item.color)) }
        .getOrDefault(ChalkinOrange)
    val tierNames = listOf(
        "Nivel I · Caliza",
        "Nivel II · Terracota",
        "Nivel III · Ámbar",
        "Nivel IV · Obsidiana",
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar", color = ChalkinOrange) }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    categoryName.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(Modifier.height(8.dp))
                ChalkinMedal(
                    displayTier = item.displayTier,
                    colorHex = item.color,
                    icon = item.icon,
                    pill = item.pill,
                    width = 124.dp,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = ChalkinInk,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkinMuted,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        displayTierName(item.displayTier),
                        style = MaterialTheme.typography.labelMedium,
                        color = ChalkinInk,
                    )
                    Text(
                        item.progressText,
                        style = MaterialTheme.typography.labelMedium,
                        color = ChalkinMuted,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .background(ChalkinSurfaceVariant),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(item.progressRatio.toFloat().coerceIn(0f, 1f))
                            .height(6.dp)
                            .background(accent),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Hairline()
                item.tiers.forEach { t ->
                    val label = if (item.kind == "single") {
                        "Hito único"
                    } else {
                        val base = tierNames.getOrElse(t.tier - 1) { "Nivel ${t.tier}" }
                        if (t.pill.isNotBlank()) "$base · ${t.pill}" else base
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (t.unlocked) FontWeight.Bold else FontWeight.Normal,
                            color = if (t.unlocked) ChalkinInk else ChalkinMuted,
                        )
                        Text(
                            if (t.unlocked) formatAchievementDate(t.unlockedAt) else "Pendiente",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (t.unlocked) ChalkinOrange else ChalkinMuted,
                        )
                    }
                    Hairline()
                }
            }
        },
    )
}
