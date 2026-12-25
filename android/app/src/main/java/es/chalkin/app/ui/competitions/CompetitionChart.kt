package es.chalkin.app.ui.competitions

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.chalkin.app.data.remote.CompetitionWeekDto
import es.chalkin.app.data.remote.LeaderboardEntryDto
import es.chalkin.app.ui.theme.ChalkinBorder
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinNavy
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

private val ChartColors = listOf(
    "#6826C5", "#C443DB", "#C52698", "#DB436E",
    "#C53D26", "#DB9C43", "#C2C526", "#96DB43",
    "#38C526", "#43DB73", "#26C59D", "#43BFDB",
)
private val ColorOrder = listOf(0, 2, 4, 6, 8, 10, 1, 3, 5, 7, 9, 11)
private const val MaxChips = 6
private const val MaxSelected = 8

/**
 * Cumulative points chart, mirroring the web competition detail.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompetitionChart(
    weeks: List<CompetitionWeekDto>,
    weekly: List<List<LeaderboardEntryDto>>,
    total: List<LeaderboardEntryDto>,
) {
    if (weeks.isEmpty() || total.isEmpty()) return

    val palette = remember(total) {
        val pool = ColorOrder.map { ChartColors[it] }
        val taken = mutableSetOf<String>()
        total.associate { entry ->
            var color = pool.firstOrNull { it !in taken } ?: pool[taken.size % pool.size]
            taken.add(color)
            entry.userId to color
        }
    }
    fun colorFor(userId: Int): Color =
        runCatching { Color(android.graphics.Color.parseColor(palette[userId])) }
            .getOrDefault(Color(0xFF6826C5))

    var selected by remember(total) {
        val initial = total.take(MaxChips).map { it.userId }.toMutableSet()
        total.firstOrNull { it.isMe }?.let { initial.add(it.userId) }
        mutableStateOf<Set<Int>>(initial.toSet())
    }
    var showPeople by remember { mutableStateOf(false) }
    var hintOverride by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(hintOverride) {
        if (hintOverride != null) {
            kotlinx.coroutines.delay(2000)
            hintOverride = null
        }
    }

    fun toggle(userId: Int) {
        if (selected.contains(userId)) {
            if (selected.size <= 1) return
            selected = selected - userId
        } else {
            if (selected.size >= MaxSelected) {
                hintOverride = "Máximo $MaxSelected a la vez"
                return
            }
            selected = selected + userId
        }
    }

    val series = remember(weeks, weekly, total) {
        total.associate { entry ->
            val points = mutableListOf<Int>()
            val perWeek = mutableListOf<Int?>()
            var accumulated = 0
            weeks.forEachIndexed { index, week ->
                val weekPoints = weekly.getOrNull(index)
                    ?.firstOrNull { it.userId == entry.userId }
                    ?.points
                    ?: 0
                if (week.isRest) {
                    perWeek.add(null)
                    points.add(accumulated)
                } else {
                    accumulated += weekPoints
                    perWeek.add(weekPoints)
                    points.add(accumulated)
                }
            }
            entry.userId to (points to perWeek)
        }
    }

    var lastIndex = -1
    total.forEach { entry ->
        weeks.forEachIndexed { index, week ->
            if (!week.isRest && (weekly.getOrNull(index)
                    ?.firstOrNull { it.userId == entry.userId }
                    ?.points ?: 0) > 0
            ) {
                lastIndex = max(lastIndex, index)
            }
        }
    }

    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, shape)
            .background(Color.White, shape)
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                "Puntos acumulados",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = ChalkinInk,
            )
            Text(
                hintOverride ?: "${selected.size} de ${total.size} · toca a quién comparar",
                fontSize = 12.sp,
                color = if (hintOverride != null) Color(0xFFEF4444) else ChalkinMuted,
            )
        }
        Spacer(Modifier.height(12.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            total.take(MaxChips).forEach { entry ->
                val on = selected.contains(entry.userId)
                PersonChip(
                    username = entry.username,
                    color = colorFor(entry.userId),
                    selected = on,
                ) { toggle(entry.userId) }
            }
            if (total.size > MaxChips) {
                Surface(
                    color = Color(0xFFF3F4F6),
                    shape = RoundedCornerShape(999.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ChalkinBorder),
                    modifier = Modifier.clickable { showPeople = true },
                ) {
                    Text(
                        "+${total.size - MaxChips} más",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ChalkinMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        if (lastIndex < 0) {
            Text(
                "Todavía no hay puntos por semana que representar.",
                color = ChalkinMuted,
                fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
            )
        } else {
            val axisPaint = remember {
                android.graphics.Paint().apply {
                    isAntiAlias = true
                    typeface = android.graphics.Typeface.DEFAULT
                }
            }
            val seriesPath = remember { Path() }
            Canvas(
                modifier = Modifier.fillMaxWidth().height(210.dp),
            ) {
                val padL = 38.dp.toPx()
                val padR = 14.dp.toPx()
                val padT = 14.dp.toPx()
                val padB = 34.dp.toPx()
                val plotW = size.width - padL - padR
                val plotH = size.height - padT - padB
                val n = weeks.size
                val x = { index: Int ->
                    if (n > 1) padL + plotW * index / (n - 1)
                    else padL + plotW / 2f
                }
                val chosen = total.filter { selected.contains(it.userId) }
                var maxValue = 0
                chosen.forEach { entry ->
                    val points = series[entry.userId]?.first.orEmpty()
                    points.forEachIndexed { index, value ->
                        if (index <= lastIndex && value > maxValue) maxValue = value
                    }
                }
                val top = niceMax(maxValue)
                val y = { value: Int -> padT + plotH - (plotH * value) / top.toFloat() }

                // Rest week bands.
                weeks.forEachIndexed { index, week ->
                    if (!week.isRest) return@forEachIndexed
                    val half = if (n > 1) plotW / (n - 1f) / 2f else plotW / 2f
                    drawRect(
                        color = Color(0xFFF3F4F6),
                        topLeft = Offset(max(padL - 4.dp.toPx(), x(index) - half), padT),
                        size = androidx.compose.ui.geometry.Size(max(half * 2, 8.dp.toPx()), plotH),
                    )
                }

                drawIntoCanvas { canvas ->
                    axisPaint.textSize = 10.sp.toPx()
                    for (g in 0..4) {
                        val value = (top / 4f * g).roundToInt()
                        val gy = y(value)
                        drawLine(
                            color = Color(0xFFE5E7EB),
                            start = Offset(padL, gy),
                            end = Offset(size.width - padR, gy),
                            strokeWidth = 1.dp.toPx(),
                        )
                        axisPaint.color = Color(0xFF9CA3AF).toArgb()
                        axisPaint.textAlign = android.graphics.Paint.Align.RIGHT
                        canvas.nativeCanvas.drawText(
                            value.toString(),
                            padL - 7.dp.toPx(),
                            gy + 3.dp.toPx(),
                            axisPaint,
                        )
                    }
                    val stepLabel = if (n > 8) 2 else 1
                    weeks.forEachIndexed { index, week ->
                        if (index % stepLabel != 0 && index != lastIndex) return@forEachIndexed
                        axisPaint.textAlign = android.graphics.Paint.Align.CENTER
                        axisPaint.textSize = if (week.isRest) 9.sp.toPx() else 10.sp.toPx()
                        axisPaint.color = if (week.isRest) Color(0xFFEF4444).toArgb()
                        else Color(0xFF6B7280).toArgb()
                        canvas.nativeCanvas.drawText(
                            if (week.isRest) "descanso" else "S${week.week}",
                            x(index),
                            size.height - 14.dp.toPx(),
                            axisPaint,
                        )
                    }
                }

                chosen.forEach { entry ->
                    val color = colorFor(entry.userId)
                    val points = series[entry.userId]?.first.orEmpty()
                    val perWeek = series[entry.userId]?.second.orEmpty()
                    seriesPath.reset()
                    var started = false
                    points.forEachIndexed { index, value ->
                        if (index > lastIndex) return@forEachIndexed
                        if (!started) {
                            seriesPath.moveTo(x(index), y(value))
                            started = true
                        } else {
                            seriesPath.lineTo(x(index), y(value))
                        }
                    }
                    if (started) {
                        drawPath(
                            seriesPath,
                            color,
                            style = Stroke(
                                width = 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    }
                    points.forEachIndexed { index, value ->
                        if (index > lastIndex) return@forEachIndexed
                        val center = Offset(x(index), y(value))
                        if (perWeek.getOrNull(index) == null) {
                            drawCircle(Color.White, 3.dp.toPx(), center)
                            drawCircle(
                                color,
                                3.dp.toPx(),
                                center,
                                style = Stroke(width = 2.dp.toPx()),
                            )
                        } else {
                            drawCircle(color, 3.dp.toPx(), center)
                        }
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                total.filter { selected.contains(it.userId) }.forEach { entry ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .width(14.dp)
                                .height(3.dp)
                                .background(colorFor(entry.userId), RoundedCornerShape(2.dp)),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            entry.username,
                            fontSize = 12.sp,
                            color = ChalkinMuted,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            entry.points.toString(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = ChalkinInk,
                        )
                    }
                }
            }
        }
    }

    if (showPeople) {
        PeopleDialog(
            total = total,
            selected = selected,
            colorFor = ::colorFor,
            onToggle = ::toggle,
            onDismiss = { showPeople = false },
        )
    }
}

@Composable
private fun PersonChip(
    username: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = if (selected) ChalkinNavy else Color.White,
        shape = RoundedCornerShape(999.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) ChalkinNavy else ChalkinBorder,
        ),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).background(color, CircleShape))
            Spacer(Modifier.width(5.dp))
            Text(
                username,
                fontSize = 12.sp,
                color = if (selected) Color.White else ChalkinMuted,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeopleDialog(
    total: List<LeaderboardEntryDto>,
    selected: Set<Int>,
    colorFor: (Int) -> Color,
    onToggle: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, total) {
        val term = query.trim().lowercase()
        if (term.isBlank()) total else total.filter { it.username.lowercase().contains(term) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Comparar con…") },
        text = {
            Column(Modifier.heightIn(max = 420.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar persona…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn {
                    items(filtered, key = { it.userId }) { entry ->
                        val on = selected.contains(entry.userId)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggle(entry.userId) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(10.dp).background(colorFor(entry.userId), CircleShape))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                entry.username,
                                fontSize = 14.sp,
                                color = ChalkinInk,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                entry.points.toString(),
                                fontSize = 13.sp,
                                color = ChalkinMuted,
                            )
                            Spacer(Modifier.width(10.dp))
                            Icon(
                                if (on) Icons.Default.Check else Icons.Default.Close,
                                contentDescription = null,
                                tint = if (on) ChalkinNavy else ChalkinBorder,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Listo") }
        },
    )
}

private fun niceMax(value: Int): Int {
    if (value <= 5) return 5
    val magnitude = 10.0.pow(floor(log10(value.toDouble()))).toInt()
    val step = max(magnitude / 2, 1)
    return (ceil(value.toDouble() / step) * step).toInt()
}
