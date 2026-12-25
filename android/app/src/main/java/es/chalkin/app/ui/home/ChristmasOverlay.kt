package es.chalkin.app.ui.home

import android.animation.ValueAnimator
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import es.chalkin.app.R
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private const val SLEIGH_VIEWBOX_W = 2601.09f
private const val SLEIGH_VIEWBOX_H = 734.135f
private const val SLEIGH_CYCLE_MS = 14_000f
private const val SLEIGH_START_DELAY_RATIO = 3.4f / 14f
private const val TWO_PI = 6.2831855f

private val sleighGradient = Brush.linearGradient(
    0f to Color(0xFFFFBE7A),
    0.32f to Color(0xFFFF8B3D),
    0.66f to Color(0xFFFF6B35),
    1f to Color(0xFFBD4510),
    start = Offset(0f, 0f),
    end = Offset(SLEIGH_VIEWBOX_W, SLEIGH_VIEWBOX_H),
)

internal fun isChristmasSeason(date: LocalDate = LocalDate.now()): Boolean {
    val month = date.monthValue
    val day = date.dayOfMonth
    return (month == 12 && day >= 20) || (month == 1 && day <= 6)
}

@Composable
private fun rememberAnimationTimeMillis(): State<Long> {
    return produceState(initialValue = 0L) {
        var start = -1L
        while (true) {
            withInfiniteAnimationFrameMillis { frameTime ->
                if (start < 0L) start = frameTime
                value = frameTime - start
            }
        }
    }
}

@Composable
fun ChristmasOverlay(modifier: Modifier = Modifier) {
    if (!isChristmasSeason()) return
    if (!remember { ValueAnimator.areAnimatorsEnabled() }) return

    val context = LocalContext.current
    val sleighPath by produceState<Path?>(initialValue = null, key1 = context) {
        value = withContext(Dispatchers.Default) {
            val pathData = context.resources.openRawResource(R.raw.santa_sleigh_path)
                .bufferedReader()
                .use { it.readText() }
            PathParser().parsePathString(pathData).toPath()
        }
    }
    val snow = remember { createSnowParticles() }
    val snowPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
    }
    val sparkles = remember { createSparkles() }
    val starPath = remember { Path() }
    val timeMillis = rememberAnimationTimeMillis()

    Canvas(modifier = modifier.fillMaxSize()) {
        val now = timeMillis.value
        drawSnow(now, snow, snowPaint)
        sleighPath?.let { path -> drawSleigh(now, path, sparkles, starPath) }
    }
}

private data class SnowParticle(
    val x: Float,
    val phase: Float,
    val durationMs: Float,
    val drift: Float,
    val sizeDp: Float,
    val alpha: Float,
    val flake: Boolean,
)

private fun createSnowParticles(): List<SnowParticle> {
    val random = Random(3301)
    return List(36) { index ->
        val flake = index % 4 == 0
        SnowParticle(
            x = random.nextFloat(),
            phase = random.nextFloat(),
            durationMs = 9_000f + random.nextFloat() * 8_000f,
            drift = random.nextFloat() * 50f - 25f,
            sizeDp = if (flake) 11f + random.nextFloat() * 11f else 1.25f + random.nextFloat() * 2.25f,
            alpha = 0.35f + random.nextFloat() * 0.5f,
            flake = flake,
        )
    }
}

private fun DrawScope.drawSnow(
    now: Long,
    particles: List<SnowParticle>,
    paint: Paint,
) {
    val width = size.width
    val height = size.height
    val topPad = 40.dp.toPx()
    val travel = height + topPad * 2f
    val glowRadius = 7.dp.toPx()
    val dotGlowRadius = 6.dp.toPx()

    drawIntoCanvas { canvas ->
        val nativeCanvas = canvas.nativeCanvas
        particles.forEach { particle ->
            val progress = ((now.toFloat() / particle.durationMs + particle.phase) % 1f + 1f) % 1f
            val fade = min(progress / 0.08f, (1f - progress) / 0.08f).coerceIn(0f, 1f)
            if (fade <= 0f) return@forEach

            val x = particle.x * width + particle.drift * progress
            val y = -topPad + progress * travel

            if (particle.flake) {
                val textSize = particle.sizeDp.dp.toPx()
                val haloAlpha = (0.28f * fade * 255f).toInt().coerceIn(0, 255)
                paint.style = Paint.Style.FILL
                paint.color = android.graphics.Color.argb(haloAlpha, 255, 255, 255)
                nativeCanvas.drawCircle(x, y, glowRadius, paint)

                val colorAlpha = (0.72f * particle.alpha * fade * 255f).toInt().coerceIn(0, 255)
                paint.textSize = textSize
                paint.color = android.graphics.Color.argb(colorAlpha, 0x84, 0xB2, 0xEC)
                val metrics = paint.fontMetrics
                val baseline = y - (metrics.ascent + metrics.descent) / 2f
                nativeCanvas.save()
                nativeCanvas.rotate(progress * 360f, x, y)
                nativeCanvas.drawText("\u2744\uFE0E", x, baseline, paint)
                nativeCanvas.restore()
            } else {
                val radius = particle.sizeDp.dp.toPx()
                val haloAlpha = (0.24f * fade * 255f).toInt().coerceIn(0, 255)
                paint.style = Paint.Style.FILL
                paint.color = android.graphics.Color.argb(haloAlpha, 255, 255, 255)
                nativeCanvas.drawCircle(x, y, dotGlowRadius, paint)

                val colorAlpha = (0.80f * particle.alpha * fade * 255f).toInt().coerceIn(0, 255)
                paint.color = android.graphics.Color.argb(colorAlpha, 0x96, 0xC3, 0xF5)
                nativeCanvas.drawCircle(x, y, radius, paint)
            }
        }
    }
}

private data class Sparkle(
    val localX: Float,
    val localY: Float,
    val durationMs: Float,
    val delayMs: Float,
    val sizeDp: Float,
    val star: Boolean,
)

private fun createSparkles(): List<Sparkle> {
    val random = Random(771)
    return List(12) { index ->
        Sparkle(
            localX = -0.30f + random.nextFloat() * 0.32f,
            localY = 0.24f + random.nextFloat() * 0.62f,
            durationMs = 1_300f + random.nextFloat() * 1_800f,
            delayMs = random.nextFloat() * 2_200f,
            sizeDp = if (index % 3 == 0) 4.5f else 1.2f + random.nextFloat() * 1.6f,
            star = index % 3 == 0,
        )
    }
}

private fun DrawScope.drawSleigh(
    now: Long,
    path: Path,
    sparkles: List<Sparkle>,
    starPath: Path,
) {
    val width = size.width
    val height = size.height
    val progress = ((now % SLEIGH_CYCLE_MS.toLong()).toFloat() / SLEIGH_CYCLE_MS +
        SLEIGH_START_DELAY_RATIO) % 1f
    val alpha = min(progress / 0.07f, (1f - progress) / 0.07f).coerceIn(0f, 1f)
    if (alpha <= 0f) return

    val sleighWidth = min(width * 0.66f, 300.dp.toPx())
    val sleighHeight = sleighWidth * (SLEIGH_VIEWBOX_H / SLEIGH_VIEWBOX_W)
    val left = -0.38f * width + 1.60f * width * progress
    val top = 0.61f * height - 0.22f * height * progress
    val wave = sin((now % 4_000L).toFloat() / 4_000f * TWO_PI)
    val tilt = -6.5f - 2.5f * wave
    val bob = 4.dp.toPx() * wave
    val center = Offset(left + sleighWidth / 2f, top + sleighHeight / 2f + bob)

    withTransform({
        translate(center.x, center.y)
        rotate(tilt, pivot = Offset.Zero)
        scale(
            scaleX = sleighWidth / SLEIGH_VIEWBOX_W,
            scaleY = sleighHeight / SLEIGH_VIEWBOX_H,
            pivot = Offset.Zero,
        )
        translate(-SLEIGH_VIEWBOX_W / 2f, -SLEIGH_VIEWBOX_H / 2f)
    }) {
        drawPath(
            path = path,
            color = Color(0xFFFF8C46),
            alpha = 0.22f * alpha,
            style = Stroke(
                width = 36f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
        drawPath(
            path = path,
            brush = sleighGradient,
            alpha = alpha,
        )
    }

    drawSparkles(center, tilt, sleighWidth, sleighHeight, now, sparkles, alpha, starPath)
}

private fun DrawScope.drawSparkles(
    center: Offset,
    tiltDegrees: Float,
    sleighWidth: Float,
    sleighHeight: Float,
    now: Long,
    sparkles: List<Sparkle>,
    alpha: Float,
    starPath: Path,
) {
    val radians = tiltDegrees * (PI.toFloat() / 180f)
    val cosTilt = cos(radians)
    val sinTilt = sin(radians)

    sparkles.forEach { sparkle ->
        val cycle = ((now + sparkle.delayMs.toLong()) % sparkle.durationMs.toLong()).toFloat() /
            sparkle.durationMs
        val wave = (sin(cycle * TWO_PI) + 1f) * 0.5f
        val opacity = (0.25f + 0.75f * wave) * alpha
        val scale = 0.75f + 0.40f * wave
        val dx = sparkle.localX * sleighWidth - sleighWidth / 2f
        val dy = sparkle.localY * sleighHeight - sleighHeight / 2f
        val x = center.x + dx * cosTilt - dy * sinTilt
        val y = center.y + dx * sinTilt + dy * cosTilt
        val radius = sparkle.sizeDp.dp.toPx() * scale

        if (sparkle.star) {
            starPath.reset()
            starPath.moveTo(x, y - radius)
            starPath.lineTo(x + radius * 0.28f, y - radius * 0.28f)
            starPath.lineTo(x + radius, y)
            starPath.lineTo(x + radius * 0.28f, y + radius * 0.28f)
            starPath.lineTo(x, y + radius)
            starPath.lineTo(x - radius * 0.28f, y + radius * 0.28f)
            starPath.lineTo(x - radius, y)
            starPath.lineTo(x - radius * 0.28f, y - radius * 0.28f)
            starPath.close()
            drawPath(path = starPath, color = Color(0xFFFFD08A), alpha = opacity)
        } else {
            val position = Offset(x, y)
            drawCircle(
                color = Color(0xFFFF8C3C),
                radius = radius * 2.2f,
                center = position,
                alpha = 0.22f * opacity,
            )
            drawCircle(
                color = Color(0xFFFFD08A),
                radius = radius,
                center = position,
                alpha = opacity,
            )
        }
    }
}
