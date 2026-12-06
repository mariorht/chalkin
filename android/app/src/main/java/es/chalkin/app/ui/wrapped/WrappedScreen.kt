package es.chalkin.app.ui.wrapped

import android.content.Intent
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import es.chalkin.app.data.remote.WrappedDto
import es.chalkin.app.data.remote.WrappedGradeDto
import es.chalkin.app.data.remote.WrappedMonthDto
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import es.chalkin.app.ui.theme.ChalkinSuccess
import es.chalkin.app.ui.theme.ChalkinTeal

private val Cream = Color(0xFFF6F1E7)
private val Ink = Color(0xFF0B0B12)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WrappedScreen(
    onClose: () -> Unit,
    viewModel: WrappedViewModel = hiltViewModel(),
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val data = state.data
    val context = LocalContext.current
    val pagerState = rememberPagerState(pageCount = { if (data?.available == true) 8 else 1 })

    Box(Modifier.fillMaxSize().background(Ink)) {
        if (state.loading) {
            Text(
                "Cargando tu Wrapped…",
                color = Cream,
                modifier = Modifier.align(Alignment.Center),
            )
        } else if (data == null || !data.available) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Aún no hay Wrapped.", color = Cream, style = MaterialTheme.typography.headlineMedium)
                Text(
                    state.error ?: "Entrena un poco y vuelve.",
                    color = ChalkinMuted,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            VerticalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                when (page) {
                    0 -> CoverPage(data)
                    1 -> TotalsPage(data)
                    2 -> GymPage(data)
                    3 -> GradePage(data)
                    4 -> StylePage(data)
                    5 -> MonthPage(data)
                    6 -> ConsistencyPage(data)
                    else -> FinalPage(data) {
                        val text = data.totals.blocks.toString() + " bloques después. " +
                            data.totals.sessions + " sesiones y " + data.totals.hours + " horas en Chalkin."
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(intent, "Compartir mi año"))
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "CHALKIN WRAPPED · ${data.year}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChalkinOrange,
                        letterSpacing = 1.sp,
                    )
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onClose) {
                        Text("Cerrar", color = ChalkinMuted)
                    }
                }
                LinearProgressIndicator(
                    progress = { (pagerState.currentPage + 1) / 8f },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = Cream,
                    trackColor = Color.White.copy(alpha = 0.12f),
                )
            }
        }
    }
}

@Composable
private fun WrappedPage(accent: Color, content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Ink, Color(0xFF15151E), Ink)
                )
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 28.dp, end = 28.dp, top = 100.dp, bottom = 36.dp),
        ) {
            content()
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 80.dp, end = 16.dp)
                .size(130.dp)
                .background(
                    Brush.radialGradient(listOf(accent.copy(alpha = 0.12f), Color.Transparent)),
                    CircleShape,
                ),
        )
    }
}

@Composable
private fun CoverPage(data: WrappedDto) {
    WrappedPage(ChalkinOrange) {
        Spacer(Modifier.weight(1f))
        Text("Tu ${data.year}", style = MaterialTheme.typography.displayLarge, color = Cream)
        Text("en vertical.", style = MaterialTheme.typography.displayLarge, color = Cream, fontWeight = FontWeight.ExtraBold)
        Text(
            "${data.totals.sessions} sesiones · ${data.totals.blocks} bloques",
            style = MaterialTheme.typography.bodyLarge,
            color = ChalkinMuted,
            modifier = Modifier.padding(top = 14.dp),
        )
        Text(
            data.user?.username ?: "",
            style = MaterialTheme.typography.labelMedium,
            color = ChalkinOrange,
            modifier = Modifier.padding(top = 24.dp),
        )
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun TotalsPage(data: WrappedDto) {
    WrappedPage(ChalkinTeal) {
        Text("EL AÑO EN NÚMEROS", style = MaterialTheme.typography.labelSmall, color = ChalkinTeal)
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth()) {
            WrappedBigStat(data.totals.sessions.toString(), "sesiones", Modifier.weight(1f))
            WrappedBigStat(data.totals.blocks.toString(), "bloques", Modifier.weight(1f))
        }
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth()) {
            WrappedBigStat(data.totals.hours.toString(), "horas", Modifier.weight(1f))
            WrappedBigStat(data.totals.gyms.toString(), "gimnasios", Modifier.weight(1f))
        }
        Spacer(Modifier.weight(1f))
        Text(
            "${data.totals.daysActive} días y ${data.totals.weeksActive} semanas activas.",
            color = ChalkinMuted,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun GymPage(data: WrappedDto) {
    val top = data.top_gym ?: return
    WrappedPage(ChalkinOrange) {
        Text("TU SEGUNDA CASA", style = MaterialTheme.typography.labelSmall, color = ChalkinOrange)
        Spacer(Modifier.height(18.dp))
        Text(top.name, style = MaterialTheme.typography.displayMedium, color = Cream)
        Text(
            "${top.sessions} de ${data.totals.sessions} sesiones · ${top.sharePct}%",
            color = ChalkinMuted,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 8.dp),
        )
        Spacer(Modifier.height(28.dp))
        data.gyms.take(4).forEach { gym ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(gym.name, color = Cream, style = MaterialTheme.typography.bodyMedium)
                Text(gym.sessions.toString(), color = ChalkinMuted, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth().height(5.dp).background(Color.White.copy(alpha = .1f), CircleShape)) {
                Box(
                    Modifier
                        .fillMaxWidth(gym.sessions.toFloat() / top.sessions.coerceAtLeast(1))
                        .height(5.dp)
                        .background(ChalkinOrange, CircleShape)
                )
            }
            Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun GradePage(data: WrappedDto) {
    val top = data.top_grade ?: return
    WrappedPage(gradedColor(top.colorHex)) {
        Text("TU ZONA DE CONFORT", style = MaterialTheme.typography.labelSmall, color = ChalkinOrange)
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(22.dp).background(gradedColor(top.colorHex), RoundedCornerShape(5.dp)))
            Spacer(Modifier.width(10.dp))
            Text(top.label, style = MaterialTheme.typography.displayMedium, color = Cream)
        }
        Text("${top.count} bloques", color = ChalkinMuted, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(24.dp))
        data.gradeDistribution.sortedBy { it.relativeDifficulty }.take(7).forEach { grade ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(gradedColor(grade.colorHex), CircleShape))
                Spacer(Modifier.width(8.dp))
                Text(grade.label, color = Cream, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(grade.count.toString(), color = ChalkinMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.weight(1f))
        data.hardest_grade?.let {
            Text("Tu techo: ${it.label}", color = ChalkinMuted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun StylePage(data: WrappedDto) {
    WrappedPage(ChalkinOrange) {
        Text("CÓMO ESCALAS", style = MaterialTheme.typography.labelSmall, color = ChalkinOrange)
        Spacer(Modifier.height(20.dp))
        Text("${data.status.flashPct}%", style = MaterialTheme.typography.displayLarge, color = Cream)
        Text("de tus bloques, a la primera", color = ChalkinMuted, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(24.dp))
        listOf(
            "flash" to data.status.flash,
            "send" to data.status.send,
            "repetición" to data.status.repeat,
            "proyecto" to data.status.project,
        ).forEach { (label, count) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, color = Cream, style = MaterialTheme.typography.bodyMedium)
                Text(count.toString(), color = ChalkinMuted, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun MonthPage(data: WrappedDto) {
    val best = data.best_month ?: return
    WrappedPage(ChalkinTeal) {
        Text("TU MEJOR MES", style = MaterialTheme.typography.labelSmall, color = ChalkinTeal)
        Spacer(Modifier.height(16.dp))
        Text(best.name, style = MaterialTheme.typography.displayMedium, color = Cream)
        Text("${best.blocks} bloques", color = ChalkinMuted, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(26.dp))
        val max = data.months.maxOfOrNull { it.blocks }?.coerceAtLeast(1) ?: 1
        Row(
            modifier = Modifier.fillMaxWidth().height(150.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            data.months.forEach { month ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height((month.blocks.toFloat() / max * 118).dp)
                            .background(
                                if (month.month == best.month) ChalkinTeal else Color.White.copy(alpha = .18f),
                                RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp),
                            )
                    )
                    Text(month.short.take(1), color = ChalkinMuted, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        data.best_day?.let {
            Text("Tu día más fuerte: ${it.blocks} bloques.", color = ChalkinMuted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ConsistencyPage(data: WrappedDto) {
    WrappedPage(ChalkinSuccess) {
        Text("CONSTANCIA", style = MaterialTheme.typography.labelSmall, color = ChalkinSuccess)
        Spacer(Modifier.height(18.dp))
        Text("${data.totals.weeksActive} semanas", style = MaterialTheme.typography.displayMedium, color = Cream)
        Text("activas · mejor racha: ${data.totals.longestStreak}", color = ChalkinMuted)
        Spacer(Modifier.height(24.dp))
        val active = data.activeWeeks.toSet()
        for (row in 0 until ((data.isoWeeks + 12) / 13)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (column in 0 until 13) {
                    val week = row * 13 + column + 1
                    Box(
                        Modifier
                            .weight(1f)
                            .height(18.dp)
                            .background(
                                if (week in active) ChalkinSuccess else Color.White.copy(alpha = .09f),
                                RoundedCornerShape(2.dp),
                            )
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }
        Spacer(Modifier.weight(1f))
        Text("${data.totals.daysActive} días en el rocódromo.", color = ChalkinMuted)
    }
}

@Composable
private fun FinalPage(data: WrappedDto, onShare: () -> Unit) {
    WrappedPage(ChalkinOrange) {
        Spacer(Modifier.weight(1f))
        Text("${data.totals.blocks} bloques", style = MaterialTheme.typography.displayLarge, color = Cream)
        Text("después.", style = MaterialTheme.typography.displayLarge, color = Cream, fontWeight = FontWeight.ExtraBold)
        Text(
            "${data.totals.sessions} sesiones · ${data.totals.hours} horas${data.hardest_grade?.let { " · ${it.label}" } ?: ""}",
            color = ChalkinMuted,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 10.dp),
        )
        Spacer(Modifier.weight(1f))
        Button(
            onClick = onShare,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ChalkinOrange),
        ) {
            Icon(Icons.Default.Share, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Compartir mi año", fontWeight = FontWeight.Bold)
        }
        Text(
            "CHALKIN · ${data.year}",
            color = ChalkinMuted,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun WrappedBigStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.displayMedium, color = Cream, fontWeight = FontWeight.ExtraBold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = ChalkinMuted)
    }
}

private fun gradedColor(hex: String?): Color =
    runCatching { Color(AndroidColor.parseColor(hex)) }.getOrDefault(ChalkinMuted)

private fun contrastText(color: Color): Color =
    if (color.luminance() > .6f) Ink else Cream
