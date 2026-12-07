package es.chalkin.app.ui.wrapped

import android.content.Intent
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.data.remote.WrappedDto
import es.chalkin.app.data.remote.WrappedGradeDto
import es.chalkin.app.data.remote.WrappedLeagueDto
import es.chalkin.app.data.remote.WrappedTribeDto
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import es.chalkin.app.ui.theme.ChalkinSuccess
import es.chalkin.app.ui.theme.ChalkinTeal
import kotlinx.coroutines.launch

private val Cream = Color(0xFFF6F1E7)
private val Ink = Color(0xFF0B0B12)
private val Amber = Color(0xFFF5B301)
private val Yellow = Color(0xFFEAB308)
private val PaleMuted = Color(0x8CF6F1E7)
private val Line = Color(0x24F6F1E7)
private val Palette = listOf(
    Color(0xFFFF6B35),
    Amber,
    ChalkinTeal,
    ChalkinSuccess,
    Color(0xFF6B7280),
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WrappedScreen(
    onClose: () -> Unit,
    viewModel: WrappedViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val data = state.data
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val slides = remember(data) {
        val result = mutableListOf<@Composable () -> Unit>()
        if (data == null || !data.available) return@remember result
        result.add { CoverPage(data) }
        result.add { TotalsPage(data) }
        if (data.topGym != null) result.add { GymPage(data) }
        if (data.topGrade != null) result.add { GradePage(data) }
        if (data.status.blocks > 0) result.add { StylePage(data) }
        if (data.bestMonth != null) result.add { MonthPage(data) }
        if (data.totals.daysActive > 0) result.add { ConsistencyPage(data) }
        if (data.firstGrade != null && data.hardestGrade != null && data.progression.size > 1) {
            result.add { ProgressionPage(data) }
        }
        if (data.tribe != null) result.add { TribePage(data) }
        if (data.league != null) result.add { LeaguePage(data) }
        result
    }

    val pageCount = if (data?.available == true) (slides.size + 1).coerceAtLeast(1) else 1
    val pagerState = rememberPagerState(pageCount = { pageCount })

    Box(Modifier.fillMaxSize().background(Ink)) {
        when {
            state.loading -> Text(
                "CARGANDO TU AÑO…",
                color = PaleMuted,
                fontSize = 10.sp,
                letterSpacing = 2.4.sp,
                modifier = Modifier.align(Alignment.Center),
            )

            data == null || !data.available -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Ink)
                        .padding(horizontal = 26.dp, vertical = 78.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Kicker("Chalkin Wrapped · " + data?.year?.toString().orEmpty(), ChalkinOrange)
                    Column {
                        Text(
                            if (state.error != null) "Algo no" else "Aún no hay",
                            color = Cream,
                            fontSize = 52.sp,
                            fontWeight = FontWeight.Black,
                            lineHeight = 46.sp,
                        )
                        Text(
                            if (state.error != null) "cuadra." else "wrap.",
                            color = Cream,
                            fontSize = 52.sp,
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic,
                            lineHeight = 52.sp,
                        )
                        Spacer(Modifier.height(18.dp))
                        val emptyCopy = if (state.error != null) {
                            "No hemos podido cargar tu año. Inténtalo de nuevo en un momento."
                        } else {
                            "Entrena un poco este " + data?.year?.toString().orEmpty() +
                                " y vuelve para verlo todo en vertical."
                        }
                        Text(
                            emptyCopy,
                            color = Cream.copy(alpha = .78f),
                            fontSize = 16.sp,
                            lineHeight = 23.sp,
                        )
                    }
                    Button(
                        onClick = onClose,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
                    ) {
                        Text("Volver al dashboard", fontWeight = FontWeight.Bold)
                    }
                }
            }

            else -> {
                VerticalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                    if (page < slides.size) {
                        slides[page]()
                    } else {
                        val shareText = "${data.totals.blocks} bloques después. " +
                            "${data.totals.sessions} sesiones y ${data.totals.hours} horas en Chalkin."
                        FinalPage(
                            data = data,
                            onShare = {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(intent, "Compartir mi año"))
                            },
                            onRestart = {
                                scope.launch { pagerState.animateScrollToPage(0) }
                            },
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 22.dp, vertical = 12.dp),
                ) {
                    LinearProgressIndicator(
                        progress = { (pagerState.currentPage + 1) / pageCount.toFloat() },
                        modifier = Modifier.fillMaxWidth().height(2.dp),
                        color = Cream,
                        trackColor = Color.White.copy(alpha = 0.12f),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .background(ChalkinOrange, CircleShape),
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            "CHALKIN",
                            color = Cream,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.4.sp,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            "${(pagerState.currentPage + 1).toString().padStart(2, '0')} / " +
                                pageCount.toString().padStart(2, '0'),
                            color = PaleMuted,
                            fontSize = 10.sp,
                            letterSpacing = 1.6.sp,
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            data.year.toString(),
                            color = PaleMuted,
                            fontSize = 10.sp,
                            letterSpacing = 1.6.sp,
                        )
                        TextButton(onClick = onClose) {
                            Text("✕", color = PaleMuted, fontSize = 16.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WrappedPage(
    accent: Color,
    accent2: Color = ChalkinTeal,
    ghost: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(listOf(Ink, Color(0xFF0D0D14), Ink)),
                ),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.30f), Color.Transparent),
                        center = Offset(760f, -80f),
                        radius = 760f,
                    ),
                ),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(accent2.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(-80f, 2100f),
                        radius = 820f,
                    ),
                ),
        )
        Text(
            text = ghost,
            style = TextStyle(
                color = Color.Transparent,
                fontSize = 230.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-18).sp,
                lineHeight = 180.sp,
                drawStyle = Stroke(width = 2f),
            ),
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 0.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 26.dp, end = 26.dp, top = 54.dp, bottom = 26.dp),
            content = content,
        )
    }
}

@Composable
private fun Kicker(text: String, color: Color) {
    Text(
        text = text.uppercase(),
        color = color,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 2.sp,
    )
}

@Composable
private fun Stretch(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
        content = content,
    )
}

@Composable
private fun CoverPage(data: WrappedDto) {
    WrappedPage(ChalkinOrange, ChalkinTeal, (data.year % 100).toString()) {
        Stretch {
            Kicker("Chalkin Wrapped · ${data.year}", ChalkinOrange)
            Column(Modifier.padding(top = 2.dp)) {
                Text(
                    "Tu ${data.year}",
                    color = Cream,
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-2.5).sp,
                    lineHeight = 49.sp,
                )
                Text(
                    "en vertical.",
                    color = Cream,
                    fontSize = 56.sp,
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    letterSpacing = (-1).sp,
                    lineHeight = 56.sp,
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    "${data.totals.sessions} sesiones. ${data.totals.blocks} bloques.\nUna forma de escalar.",
                    color = Cream.copy(alpha = .78f),
                    fontSize = 16.sp,
                    lineHeight = 23.sp,
                )
            }
            Column {
                Canvas(Modifier.fillMaxWidth().height(110.dp)) {
                    val path = Path().apply {
                        moveTo(size.width * .019f, size.height * .90f)
                        cubicTo(
                            size.width * .17f, size.height * .20f,
                            size.width * .35f, size.height * .08f,
                            size.width * .50f, size.height * .32f,
                        )
                        cubicTo(
                            size.width * .64f, size.height * .54f,
                            size.width * .73f, size.height * .86f,
                            size.width * .98f, size.height * .55f,
                        )
                    }
                    drawPath(path, Color.White.copy(alpha = .6f), style = Stroke(2f, cap = StrokeCap.Round))
                    drawCircle(ChalkinOrange, 7f, Offset(size.width * .24f, size.height * .52f))
                    drawCircle(ChalkinTeal, 5f, Offset(size.width * .50f, size.height * .32f))
                    drawCircle(Amber, 6f, Offset(size.width * .76f, size.height * .58f))
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).background(ChalkinOrange, CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        (data.user?.username ?: "") +
                            (data.topGym?.let { gym -> " · " + gym.name } ?: ""),
                        color = PaleMuted,
                        fontSize = 10.5.sp,
                        letterSpacing = 1.6.sp,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "DESLIZA ↑",
                    color = PaleMuted,
                    fontSize = 10.sp,
                    letterSpacing = 2.sp,
                )
            }
        }
    }
}

@Composable
private fun TotalsPage(data: WrappedDto) {
    WrappedPage(ChalkinTeal, ChalkinOrange, data.totals.blocks.toString()) {
        Stretch {
            Kicker("El año en números", ChalkinTeal)
            Column(Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                Row(Modifier.fillMaxWidth()) {
                    TotalCell(data.totals.sessions.toString(), "sesiones", Modifier.weight(1f))
                    Box(Modifier.width(1.dp).height(96.dp).background(Line))
                    TotalCell(
                        data.totals.blocks.toString(),
                        "bloques",
                        Modifier.weight(1f),
                        startPadding = 14.dp,
                    )
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
                Row(Modifier.fillMaxWidth()) {
                    TotalCell(data.totals.hours.toString(), "horas", Modifier.weight(1f))
                    Box(Modifier.width(1.dp).height(96.dp).background(Line))
                    TotalCell(
                        data.totals.gyms.toString(),
                        "gimnasios",
                        Modifier.weight(1f),
                        startPadding = 14.dp,
                    )
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
            }
            Text(
                buildString {
                    append("${data.totals.daysActive} días en el rocódromo y ")
                    append("${data.totals.weeksActive} semanas activas.\n")
                    append("El resto también cuenta: se llama descansar.")
                },
                color = Cream.copy(alpha = .62f),
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
            )
        }
    }
}

@Composable
private fun TotalCell(
    value: String,
    label: String,
    modifier: Modifier,
    startPadding: androidx.compose.ui.unit.Dp = 0.dp,
) {
    Column(
        modifier = modifier.padding(start = startPadding, top = 14.dp, bottom = 14.dp),
    ) {
        Text(
            value,
            color = Cream,
            fontSize = 40.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-1.5).sp,
            lineHeight = 42.sp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            label.uppercase(),
            color = PaleMuted,
            fontSize = 10.sp,
            letterSpacing = 1.4.sp,
        )
    }
}

@Composable
private fun GymPage(data: WrappedDto) {
    val top = data.topGym ?: return
    WrappedPage(Amber, ChalkinOrange, top.sharePct.toString()) {
        Stretch {
            Kicker("Tu segunda casa", Amber)
            Column {
                Text(
                    top.name,
                    color = Cream,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1.8).sp,
                    lineHeight = 38.sp,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = Cream)) {
                            append("${top.sessions} de ${data.totals.sessions}")
                        }
                        append(" sesiones.\nEl ${top.sharePct}% de tu año.")
                    },
                    color = Cream.copy(alpha = .78f),
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                )
            }
            Column(Modifier.fillMaxWidth()) {
                data.gyms.take(4).forEachIndexed { index, gym ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(gym.name, color = Cream.copy(alpha = .82f), fontSize = 12.5.sp)
                        Text(
                            gym.sessions.toString(),
                            color = Cream,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .background(Color.White.copy(alpha = .10f), CircleShape),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(
                                    (gym.sessions.toFloat() / top.sessions.coerceAtLeast(1))
                                        .coerceIn(.02f, 1f),
                                )
                                .height(7.dp)
                                .background(Palette[index % Palette.size], CircleShape),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                }
                Text(
                    if (data.gyms.size > 1) {
                        "Tu año se reparte entre ${data.gyms.size} gimnasios."
                    } else {
                        "Todo tu año, en el mismo sitio."
                    },
                    color = Cream.copy(alpha = .62f),
                    fontSize = 12.5.sp,
                )
            }
        }
    }
}

@Composable
private fun GradePage(data: WrappedDto) {
    val top = data.topGrade ?: return
    val ladder = if (data.gradeDistribution.size > 7) {
        data.gradeDistribution.sortedByDescending { it.count }.take(7)
            .sortedBy { it.relativeDifficulty }
    } else {
        data.gradeDistribution
    }
    val max = ladder.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
    WrappedPage(Yellow, ChalkinOrange, top.count.toString()) {
        Stretch {
            Kicker("Tu zona de confort", Yellow)
            Column {
                Row(verticalAlignment = Alignment.Bottom) {
                    Box(
                        Modifier
                            .size(22.dp)
                            .background(gradedColor(top.colorHex), RoundedCornerShape(6.dp))
                            .padding(bottom = 2.dp),
                    )
                    Spacer(Modifier.width(11.dp))
                    Text(
                        top.label,
                        color = Cream,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-1.4).sp,
                        lineHeight = 38.sp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        top.count.toString(),
                        color = Yellow,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 38.sp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "BLOQUES",
                        color = PaleMuted,
                        fontSize = 10.sp,
                        letterSpacing = 1.4.sp,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
            }
            Column(Modifier.fillMaxWidth()) {
                ladder.forEach { grade ->
                    val isFav = grade.label == top.label
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            grade.label,
                            color = if (isFav) Cream else Cream.copy(alpha = .62f),
                            fontSize = 11.5.sp,
                            fontWeight = if (isFav) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.width(64.dp),
                            maxLines = 1,
                        )
                        Box(
                            Modifier
                                .weight(1f)
                                .height(6.dp)
                                .background(Color.White.copy(alpha = .09f), CircleShape),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(
                                        (grade.count.toFloat() / max).coerceIn(.02f, 1f),
                                    )
                                    .height(6.dp)
                                    .background(gradedColor(grade.colorHex), CircleShape),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            grade.count.toString(),
                            color = Cream.copy(alpha = .8f),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(24.dp),
                            textAlign = TextAlign.End,
                        )
                    }
                }
            }
            Text(
                data.hardestGrade?.let { grade ->
                    "Tu techo este año: " + grade.label +
                        (grade.firstDate?.let { date -> ", el " + formatDay(date) + "." } ?: ".")
                } ?: "Tu grado más repetido del año.",
                color = Cream.copy(alpha = .62f),
                fontSize = 12.5.sp,
            )
        }
    }
}

@Composable
private fun StylePage(data: WrappedDto) {
    val status = data.status
    val pct = status.flashPct
    val copy = when {
        pct >= 99 -> "Todos tus bloques, a la primera."
        pct >= 50 -> "1 de cada ${(100f / pct.coerceAtLeast(1)).toInt()} bloques los haces flash."
        else -> "$pct% de tus bloques, a la primera."
    }
    WrappedPage(ChalkinOrange, ChalkinTeal, pct.toString()) {
        Stretch {
            Kicker("Cómo escalas", ChalkinOrange)
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                Canvas(Modifier.size(226.dp)) {
                    val stroke = 14.dp.toPx()
                    drawArc(
                        color = Color.White.copy(alpha = .10f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = ChalkinOrange,
                        startAngle = -90f,
                        sweepAngle = 360f * pct / 100f,
                        useCenter = false,
                        style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            pct.toString(),
                            color = Cream,
                            fontSize = 43.sp,
                            fontWeight = FontWeight.Black,
                            lineHeight = 43.sp,
                        )
                        Text(
                            "%",
                            color = Cream,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                    Text(
                        "A LA PRIMERA",
                        color = PaleMuted,
                        fontSize = 9.5.sp,
                        letterSpacing = 1.4.sp,
                    )
                }
            }
            Text(
                copy,
                color = Cream.copy(alpha = .82f),
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LegendDot(ChalkinOrange, "${status.flash} flash")
                    Spacer(Modifier.width(14.dp))
                    LegendDot(ChalkinSuccess, "${status.send} send")
                    Spacer(Modifier.width(14.dp))
                    LegendDot(ChalkinTeal, "${status.repeat} rep")
                    Spacer(Modifier.width(14.dp))
                    LegendDot(Color(0xFF6B7280), "${status.project} proy")
                }
                if (status.attempt > 0) {
                    Spacer(Modifier.height(8.dp))
                    LegendDot(Color(0xFF4B5563), "${status.attempt} intento")
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).background(color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(text, color = PaleMuted, fontSize = 10.5.sp)
    }
}

@Composable
private fun MonthPage(data: WrappedDto) {
    val best = data.bestMonth ?: return
    val max = data.months.maxOfOrNull { it.blocks }?.coerceAtLeast(1) ?: 1
    WrappedPage(ChalkinTeal, Amber, best.blocks.toString()) {
        Stretch {
            Kicker("Tu mejor mes", ChalkinTeal)
            Column {
                Text(
                    best.name,
                    color = Cream,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1.8).sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = Cream)) {
                            append("${best.blocks} bloques")
                        }
                        append(". Tu pico del año.")
                    },
                    color = Cream.copy(alpha = .78f),
                    fontSize = 16.sp,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(150.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                data.months.forEach { month ->
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Box(
                            Modifier
                                .width(20.dp)
                                .height(
                                    ((month.blocks.toFloat() / max) * 118).dp
                                        .coerceAtLeast(2.dp),
                                )
                                .background(
                                    if (month.month == best.month) ChalkinTeal
                                    else Color.White.copy(alpha = .22f),
                                    RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                                ),
                        )
                        Spacer(Modifier.height(7.dp))
                        Text(
                            month.short.take(1),
                            color = if (month.month == best.month) ChalkinTeal else PaleMuted,
                            fontSize = 9.sp,
                        )
                    }
                }
            }
            Text(
                data.bestDay?.let { day ->
                    buildAnnotatedString {
                        append("El " + formatDay(day.date) + " hiciste ")
                        withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = Cream)) {
                            append("${day.blocks} bloques")
                        }
                        append(".\nTu día más fuerte del año.")
                    }
                } ?: buildAnnotatedString { append("La constancia también se entrena.") },
                color = Cream.copy(alpha = .62f),
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
            )
        }
    }
}

@Composable
private fun ConsistencyPage(data: WrappedDto) {
    val active = data.activeWeeks.toSet()
    val totalWeeks = data.isoWeeks.coerceAtLeast(1)
    val rows = (1..totalWeeks).chunked(13)
    WrappedPage(ChalkinSuccess, ChalkinTeal, data.totals.weeksActive.toString()) {
        Stretch {
            Kicker("Constancia", ChalkinSuccess)
            Column {
                Text(
                    "${data.totals.weeksActive} semanas",
                    color = Cream,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1.8).sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "activas. Tu mejor racha: ${data.totals.longestStreak} seguidas.",
                    color = Cream.copy(alpha = .78f),
                    fontSize = 16.sp,
                )
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                rows.forEach { row ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        row.forEach { week ->
                            Box(
                                Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .background(
                                        if (week in active) ChalkinSuccess
                                        else Color.White.copy(alpha = .09f),
                                        RoundedCornerShape(3.dp),
                                    ),
                            )
                        }
                        repeat(13 - row.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            Text(
                "${data.totals.daysActive} días en el rocódromo.\nLa constancia también se entrena.",
                color = Cream.copy(alpha = .62f),
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
            )
        }
    }
}

@Composable
private fun ProgressionPage(data: WrappedDto) {
    val first = data.firstGrade ?: return
    val hardest = data.hardestGrade ?: return
    val same = first.label == hardest.label
    val progression = data.progression.ifEmpty { listOf(first, hardest) }
    WrappedPage(ChalkinOrange, Amber, hardest.relativeDifficulty.toInt().toString()) {
        Stretch {
            Kicker("Progresión", ChalkinOrange)
            Column {
                if (same) {
                    Text(
                        "Tu año en",
                        color = Cream,
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-1.6).sp,
                        lineHeight = 38.sp,
                    )
                    Text(
                        "${hardest.label}.",
                        color = Cream,
                        fontSize = 38.sp,
                        fontFamily = FontFamily.Serif,
                        fontStyle = FontStyle.Italic,
                    )
                } else {
                    Text(
                        "De ${first.label}",
                        color = Cream,
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-1.6).sp,
                        lineHeight = 38.sp,
                    )
                    Text(
                        "a ${hardest.label}.",
                        color = Cream,
                        fontSize = 38.sp,
                        fontFamily = FontFamily.Serif,
                        fontStyle = FontStyle.Italic,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    hardest.firstDate?.let { "Tu primer ${hardest.label} llegó el ${formatDay(it)}." }
                        ?: "Cada bloque, un paso más.",
                    color = Cream.copy(alpha = .78f),
                    fontSize = 15.sp,
                )
            }
            Column {
                Canvas(Modifier.fillMaxWidth().height(150.dp)) {
                    val points = progression.mapIndexed { index, _ ->
                        val fraction = if (progression.size <= 1) 0f
                        else index.toFloat() / (progression.size - 1)
                        Offset(
                            size.width * (0.03f + .92f * fraction),
                            size.height * (0.88f - .80f * fraction * fraction * .85f + .04f * fraction),
                        )
                    }
                    val path = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        for (i in 1 until points.size) {
                            val previous = points[i - 1]
                            val point = points[i]
                            cubicTo(
                                (previous.x + point.x) / 2f, previous.y,
                                (previous.x + point.x) / 2f, point.y,
                                point.x, point.y,
                            )
                        }
                    }
                    drawPath(path, Cream, style = Stroke(2.5f, cap = StrokeCap.Round))
                    progression.forEachIndexed { index, grade ->
                        val point = points[index]
                        val color = if (index == progression.lastIndex) Cream
                        else gradedColor(grade.colorHex)
                        drawCircle(color, if (index == progression.lastIndex) 6f else 5f, point)
                        drawCircle(Ink.copy(alpha = .55f), if (index == progression.lastIndex) 8f else 7f, point, style = Stroke(2f))
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        first.label.uppercase() +
                            (first.firstDate?.let { iso -> " · " + formatMonth(iso) } ?: ""),
                        color = PaleMuted,
                        fontSize = 9.5.sp,
                        letterSpacing = 1.2.sp,
                    )
                    Text(
                        hardest.label.uppercase() +
                            (hardest.firstDate?.let { iso -> " · " + formatMonth(iso) } ?: ""),
                        color = PaleMuted,
                        fontSize = 9.5.sp,
                        letterSpacing = 1.2.sp,
                    )
                }
            }
            Text(
                "No es solo el grado: es todo lo que aprendiste por el camino.",
                color = Cream.copy(alpha = .62f),
                fontSize = 12.5.sp,
            )
        }
    }
}

@Composable
private fun TribePage(data: WrappedDto) {
    val tribe = data.tribe ?: return
    val entries = tribe.entries
    if (entries.isEmpty()) return
    val me = entries.firstOrNull { it.isMe } ?: entries.first()
    val leader = entries.first()
    val max = entries.maxOfOrNull { it.blocks }?.coerceAtLeast(1) ?: 1
    val copy = if (tribe.rank == 1) {
        "Nadie te sigue el ritmo."
    } else {
        val diff = leader.blocks - me.blocks
        "${leader.username} te saca $diff bloque${if (diff == 1) "" else "s"}."
    }
    WrappedPage(ChalkinTeal, ChalkinOrange, tribe.rank.toString()) {
        Stretch {
            Kicker("Tu tribu", ChalkinTeal)
            Column {
                Text(
                    "${tribe.rank}º",
                    color = Cream,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1.8).sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "de tu gente. $copy",
                    color = Cream.copy(alpha = .78f),
                    fontSize = 16.sp,
                )
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                entries.forEachIndexed { index, person ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            (person.rank.takeIf { it > 0 } ?: (index + 1)).toString(),
                            color = PaleMuted,
                            fontSize = 10.5.sp,
                            modifier = Modifier.width(18.dp),
                        )
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(
                                    Palette[index % Palette.size],
                                    CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                person.username.trim().firstOrNull()?.uppercase() ?: "?",
                                color = Ink,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            person.username.trim(),
                            color = if (person.isMe) ChalkinOrange else Cream,
                            fontSize = 13.5.sp,
                            fontWeight = if (person.isMe) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            person.blocks.toString(),
                            color = if (person.isMe) ChalkinOrange else Cream,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 70.dp)
                            .height(4.dp)
                            .background(Color.White.copy(alpha = .09f), CircleShape),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(
                                    (person.blocks.toFloat() / max).coerceIn(.02f, 1f),
                                )
                                .height(4.dp)
                                .background(Palette[index % Palette.size], CircleShape),
                        )
                    }
                }
            }
            Text(
                if (tribe.rank == 1) "Este año, el listón lo pones tú."
                else "En ${data.year + 1}, a por más.",
                color = Cream.copy(alpha = .62f),
                fontSize = 12.5.sp,
            )
        }
    }
}

@Composable
private fun LeaguePage(data: WrappedDto) {
    val league = data.league ?: return
    val podium = league.podium
    if (podium.isEmpty()) return
    val max = podium.maxOfOrNull { it.points }?.coerceAtLeast(1) ?: 1
    val order = when {
        podium.size >= 3 -> listOf(1, 0, 2)
        podium.size == 2 -> listOf(1, 0)
        else -> listOf(0)
    }
    WrappedPage(Amber, ChalkinOrange, league.points.toString()) {
        Stretch {
            Kicker(league.name, Amber)
            Column {
                Text(
                    "${league.rank}º",
                    color = Cream,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1.8).sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "de ${league.totalParticipants} participantes. ${league.points} puntos.",
                    color = Cream.copy(alpha = .78f),
                    fontSize = 16.sp,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(190.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                order.forEach { index ->
                    val person = podium.getOrNull(index) ?: return@forEach
                    val height = (130f * person.points / max).coerceAtLeast(10f)
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Text(
                            (index + 1).toString(),
                            color = PaleMuted,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            person.points.toString(),
                            color = if (person.isMe) ChalkinOrange else Cream,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            person.username,
                            color = PaleMuted,
                            fontSize = 9.5.sp,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(height.dp)
                                .background(
                                    when (index) {
                                        0 -> Amber
                                        1 -> Color.White.copy(alpha = .35f)
                                        else -> Color(0xFFB87333)
                                    },
                                    RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                                ),
                        )
                    }
                }
            }
            Text(
                buildString {
                    append("${league.scoredBoulders} bloques de liga.")
                    league.bestWeek?.let {
                        append("\nTu mejor semana: la $it, con ${league.bestWeekPoints} puntos.")
                    }
                },
                color = Cream.copy(alpha = .62f),
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
            )
        }
    }
}

@Composable
private fun FinalPage(data: WrappedDto, onShare: () -> Unit, onRestart: () -> Unit) {
    WrappedPage(ChalkinOrange, ChalkinTeal, data.totals.blocks.toString()) {
        Stretch {
            Kicker("Eso es tu ${data.year}", ChalkinOrange)
            Column {
                Text(
                    "${data.totals.blocks} bloques",
                    color = Cream,
                    fontSize = 46.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-2).sp,
                    lineHeight = 44.sp,
                )
                Text(
                    "después.",
                    color = Cream,
                    fontSize = 46.sp,
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                )
                Spacer(Modifier.height(12.dp))
                val hardestGrade = data.hardestGrade
                val hardestLine = if (hardestGrade != null) {
                    "\ny un " + hardestGrade.label + " que no olvidarás."
                } else {
                    "."
                }
                val finalCopy = data.totals.sessions.toString() + " sesiones · " +
                    data.totals.gyms + " gimnasios · " + data.totals.hours + " horas" +
                    hardestLine
                Text(
                    finalCopy,
                    color = Cream.copy(alpha = .78f),
                    fontSize = 16.sp,
                    lineHeight = 23.sp,
                )
            }
            Column {
                Button(
                    onClick = onShare,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Compartir mi año", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onRestart,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Line),
                ) {
                    Text("Volver a ver", color = PaleMuted, fontSize = 14.sp)
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    "CHALKIN · ${data.year}",
                    color = PaleMuted,
                    fontSize = 9.5.sp,
                    letterSpacing = 2.sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private fun gradedColor(hex: String?): Color =
    runCatching { Color(AndroidColor.parseColor(hex)) }.getOrDefault(Color(0xFF6B7280))

private fun formatDay(iso: String): String = runCatching {
    java.time.LocalDate.parse(iso).format(
        java.time.format.DateTimeFormatter.ofPattern("d 'de' MMMM", java.util.Locale.forLanguageTag("es"))
    )
}.getOrDefault(iso)

private fun formatMonth(iso: String): String = runCatching {
    java.time.LocalDate.parse(iso).format(
        java.time.format.DateTimeFormatter.ofPattern("MMMM", java.util.Locale.forLanguageTag("es"))
    )
}.getOrDefault(iso)
