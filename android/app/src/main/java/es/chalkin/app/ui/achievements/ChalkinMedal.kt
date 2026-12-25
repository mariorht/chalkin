package es.chalkin.app.ui.achievements

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import es.chalkin.app.data.remote.AchievementItemDto
import es.chalkin.app.data.remote.UserAchievementsDto
import es.chalkin.app.ui.theme.ChalkinInk
import es.chalkin.app.ui.theme.ChalkinMuted
import es.chalkin.app.ui.theme.ChalkinOrange
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private data class MedalPalette(
    val isLocked: Boolean,
    val field: Color,
    val lug: Color,
    val bevels: List<Color>,
    val hairline: Color,
    val icon: Color,
    val pillBg: Color,
    val pillText: Color,
    val pipFill: Color,
)

private fun parseColorHex(hex: String, fallback: Color = ChalkinOrange): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

private fun mixColor(c1: Color, c2: Color, t: Float): Color = Color(
    red = c1.red + (c2.red - c1.red) * t,
    green = c1.green + (c2.green - c1.green) * t,
    blue = c1.blue + (c2.blue - c1.blue) * t,
    alpha = 1f,
)

private fun medalPalette(displayTier: String, accent: Color): MedalPalette = when (displayTier) {
    "locked" -> MedalPalette(
        isLocked = true,
        field = Color(0xFFF4F5F7),
        lug = Color(0xFFE5E7EB),
        bevels = List(7) { Color(0xFFE5E7EB) },
        hairline = Color(0xFFCBD5E1),
        icon = Color(0xFF9CA3AF),
        pillBg = Color(0xFFE5E7EB),
        pillText = Color(0xFF6B7280),
        pipFill = Color(0xFFCBD5E1),
    )
    "single" -> MedalPalette(
        isLocked = false,
        field = Color(0xFF1A1A2E),
        lug = accent,
        bevels = listOf(
            mixColor(accent, Color.White, 0.25f),
            mixColor(accent, Color.White, 0.14f),
            accent,
            mixColor(accent, Color(0xFF0B0B12), 0.12f),
            mixColor(accent, Color(0xFF0B0B12), 0.22f),
            mixColor(accent, Color(0xFF0B0B12), 0.30f),
            mixColor(accent, Color(0xFF0B0B12), 0.38f),
        ),
        hairline = mixColor(accent, Color(0xFFF6F1E7), 0.45f),
        icon = Color(0xFFF6F1E7),
        pillBg = accent,
        pillText = Color.White,
        pipFill = accent,
    )
    "t1" -> MedalPalette(
        isLocked = false,
        field = Color(0xFFF6F1E7),
        lug = Color(0xFF94A3B8),
        bevels = listOf(
            Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0xFFB8C4D4),
            Color(0xFF94A3B8), Color(0xFF8292A7), Color(0xFF708198), Color(0xFF64748B),
        ),
        hairline = accent,
        icon = Color(0xFF1A1A2E),
        pillBg = Color(0xFF1A1A2E),
        pillText = Color(0xFFF6F1E7),
        pipFill = accent,
    )
    "t2" -> MedalPalette(
        isLocked = false,
        field = Color(0xFF1E1A26),
        lug = Color(0xFFD96B38),
        bevels = listOf(
            Color(0xFFF2986B), Color(0xFFE57745), Color(0xFFD26232),
            Color(0xFFC25D2F), Color(0xFFA84D24), Color(0xFF91401D), Color(0xFF7D3618),
        ),
        hairline = Color(0xFFF2986B),
        icon = Color(0xFFF6F1E7),
        pillBg = Color(0xFFC25D2F),
        pillText = Color.White,
        pipFill = Color(0xFFFF6B35),
    )
    "t3" -> MedalPalette(
        isLocked = false,
        field = Color(0xFF1A1A2E),
        lug = Color(0xFFF5B301),
        bevels = listOf(
            Color(0xFFFDE068), Color(0xFFFACC15), Color(0xFFF5B301),
            Color(0xFFE29B00), Color(0xFFC98300), Color(0xFFB36E00), Color(0xFF995B00),
        ),
        hairline = Color(0xFFFDE068),
        icon = Color(0xFFF5B301),
        pillBg = Color(0xFFF5B301),
        pillText = Color(0xFF1A1A2E),
        pipFill = Color(0xFFF5B301),
    )
    else -> MedalPalette(
        isLocked = false,
        field = Color(0xFF0B0B12),
        lug = Color(0xFFFF6B35),
        bevels = listOf(
            Color(0xFFFF8559), Color(0xFFFF6B35), Color(0xFF2EC4B6),
            Color(0xFF22A397), Color(0xFF1E293B), Color(0xFF161E2E), Color(0xFF0F172A),
        ),
        hairline = Color(0xFF2EC4B6),
        icon = Color(0xFFF6F1E7),
        pillBg = Color(0xFFFF6B35),
        pillText = Color.White,
        pipFill = Color(0xFF2EC4B6),
    )
}

private fun polygonPath(points: List<Pair<Float, Float>>): Path = Path().apply {
    if (points.isEmpty()) return@apply
    moveTo(points[0].first, points[0].second)
    for (i in 1 until points.size) {
        lineTo(points[i].first, points[i].second)
    }
    close()
}

private val OUTER_PTS = listOf(
    30f to 22f, 90f to 22f, 106f to 44f, 102f to 98f, 60f to 128f, 18f to 98f, 14f to 44f,
)
private val INNER_PTS = listOf(
    35f to 29f, 85f to 29f, 98f to 46.5f, 94.5f to 93.5f, 60f to 118.5f, 25.5f to 93.5f, 22f to 46.5f,
)
private val FACET_PATHS: List<Path> by lazy {
    listOf(
        listOf(OUTER_PTS[0], OUTER_PTS[1], INNER_PTS[1], INNER_PTS[0]),
        listOf(OUTER_PTS[6], OUTER_PTS[0], INNER_PTS[0], INNER_PTS[6]),
        listOf(OUTER_PTS[1], OUTER_PTS[2], INNER_PTS[2], INNER_PTS[1]),
        listOf(OUTER_PTS[5], OUTER_PTS[6], INNER_PTS[6], INNER_PTS[5]),
        listOf(OUTER_PTS[2], OUTER_PTS[3], INNER_PTS[3], INNER_PTS[2]),
        listOf(OUTER_PTS[4], OUTER_PTS[5], INNER_PTS[5], INNER_PTS[4]),
        listOf(OUTER_PTS[3], OUTER_PTS[4], INNER_PTS[4], INNER_PTS[3]),
    ).map(::polygonPath)
}
private val OUTER_PATH: Path by lazy { polygonPath(OUTER_PTS) }
private val INNER_PATH: Path by lazy { polygonPath(INNER_PTS) }
private val PILL_PATH: Path by lazy {
    polygonPath(listOf(41f to 88f, 79f to 88f, 83f to 96.5f, 79f to 105f, 41f to 105f, 37f to 96.5f))
}
private val LUG_PATH: Path by lazy {
    PathParser().parsePathString(
        "M44 23 L47.5 9.5 Q49.2 4 55.5 4 L64.5 4 Q70.8 4 72.5 9.5 L76 23 Z " +
            "M52.5 16.5 L54 11.5 Q55 9 60 9 Q65 9 66 11.5 L67.5 16.5 Q68 19 64.8 19 L55.2 19 Q52 19 52.5 16.5 Z"
    ).toPath().apply { fillType = PathFillType.EvenOdd }
}
private val HAIRLINE_PATH: Path by lazy {
    PathParser().parsePathString(
        "M92.5 55 L94.5 47.5 L83.5 32.5 L36.5 32.5 L25.5 47.5 L28.5 91.5 L60 114.2 L91.5 91.5 L92.8 75"
    ).toPath()
}

private val ICON_PATH_STRINGS: Map<String, List<Pair<String, Float>>> = mapOf(
    "carabiner" to listOf(
        "M15.8 15.6c-.5 1.8-1.8 4.4-4.7 5.6-2.7 1.1-5.8.1-6.9-2.2-.9-1.9-1.1-4.8-1.1-7.4 0-2.8.3-5.6 1.5-7.4C5.9 2.2 8.7 1.8 11.4 2.5c3.1.8 6.4 3.4 6.4 6.9 0 1.4-.5 2.4-1.6 2.5-1 .1-1.7-.4-1.7-1.4 0-1.9-1.9-3.9-4.1-4.6-1.5-.5-3-.2-3.5 1.1-.6 1.4-.7 3.6-.7 5.5 0 2 .2 4.1.9 5.3.7 1.2 2.7 1.2 4-.1.7-.7 1.3-2 1.6-3l3.1.9z" to 1f,
        "M12.5 13.5l4.4 1-.6 2.2-4.2-.9z" to 1f,
    ),
    "holds" to listOf(
        "M7.5 4L13 6.2 12 11.5 6 12 3.5 8Z M15.5 7L20.5 9.5 19.5 14.5 14.5 14Z M8 14L14.5 14.5 15.5 20 7 20.5 4.5 17Z" to 1f,
    ),
    "session" to listOf(
        "M5 4h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zm0 4v10h14V8H5zm5.2 7.8L7.4 13l1.4-1.4 1.4 1.4 4.2-4.2 1.4 1.4-5.6 5.6z" to 1f,
    ),
    "stack" to listOf(
        "M12 3L3 8l9 5 9-5-9-5zm-9 8.5l9 5 9-5v2.4l-9 5-9-5v-2.4zm0 4.5l9 5 9-5v2.3l-9 5-9-5V16z" to 1f,
    ),
    "trend" to listOf(
        "M15 5h6v6h-2.2V8.6l-6.1 6.1-3.5-3.5-5.6 5.6L2 15.2l7.2-7.2 3.5 3.5 4.5-4.5H15V5z" to 1f,
    ),
    "pyramid" to listOf(
        "M12 3.5L15.8 9H8.2ZM7.4 10.5H16.6L18.8 14.5H5.2ZM4.4 16H19.6L21.5 19.8H2.5Z" to 1f,
    ),
    "flash" to listOf(
        "M13.2 2L4.5 13.2h5.7L8.8 22l10.7-12h-5.8L15.4 2h-2.2z" to 1f,
    ),
    "tripleFlash" to listOf(
        "M7.2 4L3 11.5h3.2L5.2 18l5.8-7.2H7.8L9 4H7.2zm6.4 0l-4.2 7.5h3.2L11.6 18l5.8-7.2h-3.2L15.4 4h-1.8zm5.6 2.5L16.3 12h2.4l-.8 4.8L22 11.5h-2.4l.9-5h-1.3z" to 1f,
    ),
    "flame" to listOf(
        "M13.4 2.2c.4 2.1-.3 4-1.6 5.2-.9.8-1.2 1.9-.9 3-1.4-.6-2.1-1.9-2.1-3.4C6.4 8.8 5 11.5 5 14.3 5 18.4 8.2 21.5 12 21.5s7-3.1 7-7.2c0-4.4-2.4-8.9-5.6-12.1zm-1.4 16.5c-1.8 0-3.2-1.4-3.2-3.2 0-1.6 1-2.8 2.4-3.3.2 1.1.9 2 1.9 2.4-.1-1 .3-2.1 1.1-2.8.7 1 1 2.2 1 3.7 0 1.8-1.4 3.2-3.2 3.2z" to 1f,
    ),
    "calendar" to listOf(
        "M7 2v2H5a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6a2 2 0 0 0-2-2h-2V2h-2v2H9V2H7zm-2 7h14v10H5V9zm2.5 2.5v2.2h2.2v-2.2H7.5zm3.4 0v2.2h2.2v-2.2h-2.2zm3.4 0v2.2h2.2v-2.2h-2.2zm-6.8 3.4v2.2h2.2v-2.2H7.5zm3.4 0v2.2h2.2v-2.2h-2.2z" to 1f,
    ),
    "comeback" to listOf(
        "M12 5V2L7 6.5 12 11V8c3.3 0 6 2.7 6 6s-2.7 6-6 6-6-2.7-6-6H3.8c0 4.5 3.7 8.2 8.2 8.2s8.2-3.7 8.2-8.2S16.5 5 12 5z" to 1f,
    ),
    "compass" to listOf(
        "M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20zm0 17.8A7.8 7.8 0 1 1 12 4.2a7.8 7.8 0 0 1 0 15.6z" to 1f,
        "M15.8 8.2L13.4 13.4 8.2 15.8 10.6 10.6Z" to 1f,
    ),
    "pin" to listOf(
        "M12 2.5c-4.1 0-7.5 3.3-7.5 7.4 0 5.4 7.5 11.6 7.5 11.6s7.5-6.2 7.5-11.6c0-4.1-3.4-7.4-7.5-7.4zm0 10.2a2.8 2.8 0 1 1 0-5.6 2.8 2.8 0 0 1 0 5.6z" to 1f,
    ),
    "home" to listOf(
        "M12 3.2L3 11h2.6v9h4.6v-5.5h3.6V20h4.6v-9H21L12 3.2z" to 1f,
    ),
    "rope" to listOf(
        "M12 3.2c-2.8 0-5 2-5 4.5 0 1.8 1.2 3.2 2.8 4.2-1.8 1.1-3.2 2.6-3.2 4.6 0 2.5 2.4 4.3 5.4 4.3s5.4-1.8 5.4-4.3c0-2-1.4-3.5-3.2-4.6 1.6-1 2.8-2.4 2.8-4.2 0-2.5-2.2-4.5-5-4.5zm0 2.4c1.3 0 2.4.9 2.4 2.1 0 1-.8 1.8-2.4 2.6-1.6-.8-2.4-1.6-2.4-2.6 0-1.2 1.1-2.1 2.4-2.1zm0 12.8c-1.5 0-2.8-.9-2.8-2.1 0-1.1.9-2 2.8-2.9 1.9.9 2.8 1.8 2.8 2.9 0 1.2-1.3 2.1-2.8 2.1z" to 1f,
    ),
    "board" to listOf(
        "M4 4h4.2v4.2H4z M9.9 4h4.2v4.2H9.9z M15.8 4H20v4.2h-4.2z M4 9.9h4.2v4.2H4z M15.8 9.9H20v4.2h-4.2z M9.9 15.8h4.2V20H9.9z M15.8 15.8H20V20h-4.2z" to 1f,
        "M9.9 9.9h4.2v4.2H9.9z M4 15.8h4.2V20H4z" to 0.45f,
    ),
    "hangboard" to listOf(
        "M3 7.5C3 6.1 4.1 5 5.5 5h13C19.9 5 21 6.1 21 7.5v9c0 1.4-1.1 2.5-2.5 2.5h-13C4.1 19 3 17.9 3 16.5v-9zm3 1.8v2.2h4.2V9.3H6zm7.8 0v2.2H18V9.3h-4.2zM6 13.8V16h3v-2.2H6zm4.5 0V16h3v-2.2h-3zm4.5 0V16h3v-2.2h-3z" to 1f,
    ),
    "timer" to listOf(
        "M9 2h6v2H9V2zm3 3a8 8 0 1 0 0 16 8 8 0 0 0 0-16zm0 13.8a5.8 5.8 0 1 1 0-11.6 5.8 5.8 0 0 1 0 11.6zm1-9.3h-2v4.6l3.4 2 1-1.7-2.4-1.4V9.5z" to 1f,
    ),
    "sense" to listOf(
        "M12 9.4a2.6 2.6 0 1 0 0 5.2 2.6 2.6 0 1 0 0-5.2z M12 5.2a6.8 6.8 0 0 1 6.8 6.8h-2.1A4.7 4.7 0 0 0 12 7.3V5.2zm0 13.6a6.8 6.8 0 0 1-6.8-6.8h2.1A4.7 4.7 0 0 0 12 16.7v2.1z" to 1f,
        "M12 2a10 10 0 0 1 10 10h-2.1A7.9 7.9 0 0 0 12 4.1V2zm0 20A10 10 0 0 1 2 12h2.1A7.9 7.9 0 0 0 12 19.9V22z" to 0.65f,
    ),
    "trophy" to listOf(
        "M18.5 5H17V3H7v2H5.5C4.1 5 3 6.1 3 7.5v1.3c0 2.4 1.8 4.4 4.2 4.8.7 1.4 2 2.4 3.6 2.8V19H7.5v2h9v-2h-3.3v-2.6c1.6-.4 2.9-1.4 3.6-2.8 2.4-.4 4.2-2.4 4.2-4.8V7.5C21 6.1 19.9 5 18.5 5zM5.2 8.8V7.5c0-.2.1-.3.3-.3H7v4.1c-1.1-.4-1.8-1.4-1.8-2.5zm13.6 0c0 1.1-.7 2.1-1.8 2.5V7.2h1.5c.2 0 .3.1.3.3v1.3z" to 1f,
    ),
    "profile" to listOf(
        "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zm0 2c-3.8 0-7.5 1.9-7.5 4.8V20h15v-1.2c0-2.9-3.7-4.8-7.5-4.8z" to 1f,
    ),
    "friends" to listOf(
        "M9 11a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7zm7.5 1a2.8 2.8 0 1 0 0-5.6 2.8 2.8 0 0 0 0 5.6zM9 13c-3 0-6.5 1.5-6.5 4.2V19h13v-1.8C15.5 14.5 12 13 9 13zm7.5.8c-.6 0-1.2.1-1.8.3 1.4 1 2.3 2.3 2.3 3.9V19h4.5v-1.5c0-2.1-2.5-3.7-5-3.7z" to 1f,
    ),
)

private val PARSED_ICONS: Map<String, List<Pair<Path, Float>>> by lazy {
    ICON_PATH_STRINGS.mapValues { (_, list) ->
        list.map { (d, alpha) ->
            PathParser().parsePathString(d).toPath() to alpha
        }
    }
}

private fun pipsCount(displayTier: String): Int = when (displayTier) {
    "single", "t1" -> 1
    "t2" -> 2
    "t3" -> 3
    "t4" -> 4
    else -> 0
}

fun displayTierName(displayTier: String): String = when (displayTier) {
    "locked" -> "Bloqueado"
    "single" -> "Único"
    "t1" -> "Nivel I · Caliza"
    "t2" -> "Nivel II · Terracota"
    "t3" -> "Nivel III · Ámbar"
    "t4" -> "Nivel IV · Obsidiana"
    else -> ""
}

fun formatAchievementDate(iso: String?): String {
    if (iso.isNullOrBlank()) return ""
    val fmt = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es"))
    return runCatching { OffsetDateTime.parse(iso).toLocalDate().format(fmt) }
        .recoverCatching { LocalDateTime.parse(iso).toLocalDate().format(fmt) }
        .getOrDefault(iso.take(10))
}

@Composable
fun ChalkinMedal(
    displayTier: String,
    colorHex: String,
    icon: String,
    pill: String,
    width: Dp = 80.dp,
    modifier: Modifier = Modifier,
) {
    val height = width * (146f / 120f)
    val accent = remember(colorHex) { parseColorHex(colorHex) }
    val palette = remember(displayTier, accent) { medalPalette(displayTier, accent) }
    val iconPaths = remember(icon) { PARSED_ICONS[icon] ?: PARSED_ICONS.getValue("carabiner") }
    val pips = remember(displayTier) { pipsCount(displayTier) }
    val showPill = pill.isNotBlank()
    val pillTextPaint = remember(palette.pillText) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.pillText.toArgb()
            textSize = 13f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
    }
    val pipPaths = remember(pips) {
        if (pips <= 0) {
            emptyList()
        } else {
            val spacing = 11f
            val startX = 60f - ((pips - 1) * spacing) / 2f
            val cy = 138.5f
            List(pips) { i ->
                val cx = startX + i * spacing
                Path().apply {
                    moveTo(cx, cy - 3.5f)
                    lineTo(cx + 3.5f, cy)
                    lineTo(cx, cy + 3.5f)
                    lineTo(cx - 3.5f, cy)
                    close()
                }
            }
        }
    }

    Canvas(modifier = modifier.size(width = width, height = height)) {
        val sx = size.width / 120f
        val sy = size.height / 146f

        withTransform({ scale(sx, sy, pivot = Offset.Zero) }) {
            // 1. Top bolt-hanger lug with real EvenOdd cutout
            drawPath(path = LUG_PATH, color = palette.lug)
            if (palette.isLocked) {
                drawPath(
                    path = LUG_PATH,
                    color = Color(0xFFCBD5E1),
                    style = Stroke(
                        width = 1.2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 2f)),
                    ),
                )
            }

            // 2. Faceted bevel frame
            if (palette.isLocked) {
                drawPath(path = OUTER_PATH, color = Color(0xFFF9FAFB))
                drawPath(
                    path = OUTER_PATH,
                    color = Color(0xFFCBD5E1),
                    style = Stroke(
                        width = 1.6f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 3f)),
                    ),
                )
            } else {
                FACET_PATHS.forEachIndexed { index, facet ->
                    drawPath(path = facet, color = palette.bevels[index])
                }
            }

            // 3. Clean flat inner field
            drawPath(path = INNER_PATH, color = palette.field)

            // 4. Inner architectural hairline + C-gate dot
            drawPath(
                path = HAIRLINE_PATH,
                color = palette.hairline.copy(alpha = if (palette.isLocked) 0.5f else 0.7f),
                style = Stroke(width = 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawCircle(
                color = if (palette.isLocked) Color(0xFFCBD5E1) else accent,
                radius = 2.1f,
                center = Offset(93.2f, 65f),
            )

            // 5. Central icon
            val iconScale = if (showPill) 1.8f else 2.05f
            val iconX = 60f - 12f * iconScale
            val iconY = if (showPill) 41f else 48f
            val baseAlpha = if (palette.isLocked) 0.55f else 1f
            withTransform({
                translate(left = iconX, top = iconY)
                scale(iconScale, iconScale, pivot = Offset.Zero)
            }) {
                iconPaths.forEach { (p, alpha) ->
                    drawPath(path = p, color = palette.icon.copy(alpha = baseAlpha * alpha))
                }
            }

            // 6. Milestone pill
            if (showPill) {
                drawPath(path = PILL_PATH, color = palette.pillBg)
                drawContext.canvas.nativeCanvas.drawText(pill, 60f, 101f, pillTextPaint)
            }

            // 7. Tier diamond pips underneath the bottom vertex
            if (!palette.isLocked && pipPaths.isNotEmpty()) {
                pipPaths.forEach { pip ->
                    drawPath(path = pip, color = palette.pipFill)
                }
            }
        }
    }
}

@Composable
fun AchievementsPreviewSection(
    data: UserAchievementsDto,
    onSeeAll: () -> Unit,
    onOpenMedal: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Logros",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = ChalkinInk,
                )
                Text(
                    text = "  ${data.unlockedCount}/${data.totalCount}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ChalkinMuted,
                )
            }
            Text(
                text = "Ver todos",
                style = MaterialTheme.typography.labelLarge,
                color = ChalkinOrange,
                modifier = Modifier
                    .clickable(onClick = onSeeAll)
                    .padding(vertical = 6.dp, horizontal = 4.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        val preview = data.recentUnlocks.take(4)
        if (preview.isEmpty()) {
            Text(
                text = "Todavía no hay logros desbloqueados.",
                style = MaterialTheme.typography.bodySmall,
                color = ChalkinMuted,
                modifier = Modifier.padding(vertical = 6.dp),
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                preview.forEach { item ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenMedal(item.key) }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ChalkinMedal(
                            displayTier = item.displayTier,
                            colorHex = item.color,
                            icon = item.icon,
                            pill = item.pill,
                            width = 64.dp,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = ChalkinInk,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                // Pad remaining slots if fewer than 4 unlocked so medals stay well-sized
                repeat((4 - preview.size).coerceAtLeast(0)) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
