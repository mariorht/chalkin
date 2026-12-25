package es.chalkin.app.ui.session

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import es.chalkin.app.BuildConfig
import es.chalkin.app.data.local.AscentStatus
import es.chalkin.app.data.local.GradeEntity
import es.chalkin.app.data.local.LocalExerciseEntity
import es.chalkin.app.data.local.SessionWithAscents
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val W = 1080
private const val H = 1920
private const val CREAM = 0xFFF6F1E7.toInt()
private const val ORANGE = 0xFFFF6B35.toInt()
private const val TEAL = 0xFF2EC4B6.toInt()
private const val MUTED = 0x8CF6F1E7.toInt()

suspend fun shareSessionCard(
    context: Context,
    session: SessionWithAscents,
    gymName: String,
    grades: List<GradeEntity>,
) {
    val file = withContext(Dispatchers.Default) {
        val bitmap = buildSessionCard(session, gymName, grades)
        try {
            withContext(Dispatchers.IO) {
                val dir = File(context.cacheDir, "shared").apply { mkdirs() }
                val target = File(dir, "chalkin-sesion-${session.session.localId}.png")
                FileOutputStream(target).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                pruneSharedCache(dir, keepName = target.name)
                target
            }
        } finally {
            bitmap.recycle()
        }
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val isWorkout = isWorkoutSession(session)
    val title = session.session.title?.takeIf { it.isNotBlank() } ?: gymName
    val workoutGroups = if (isWorkout) {
        session.exercises.groupBy { exercise ->
            exercise.workoutName?.takeIf { it.isNotBlank() } ?: "Entrenamiento"
        }
    } else {
        emptyMap()
    }
    val summary = if (isWorkout) {
        val work = session.exercises.sumOf { it.actualWorkSeconds ?: 0 }
        if (workoutGroups.size > 1) {
            "${workoutGroups.size} entrenamientos · ${session.exercises.size} bloques · " +
                "${formatWorkSeconds(work)} de trabajo"
        } else {
            "${session.exercises.size} bloques · ${formatWorkSeconds(work)} de trabajo"
        }
    } else {
        "${session.ascents.size} bloques registrados"
    }
    val link = sessionShareLink(session)
    val text = buildString {
        append("$title - $summary")
        if (link != null) append("\n\nVer sesión: $link")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, text)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    withContext(Dispatchers.Main) {
        context.startActivity(Intent.createChooser(intent, "Compartir actividad"))
    }
}

internal fun pruneSharedCache(dir: File, keepName: String, maxFiles: Int = 5) {
    val files = dir.listFiles()?.filter { it.isFile && it.name != keepName } ?: return
    if (files.size < maxFiles) return
    files.sortedByDescending { it.lastModified() }
        .drop(maxFiles - 1)
        .forEach { it.delete() }
}

fun sessionShareLink(session: SessionWithAscents): String? =
    session.session.serverId?.let {
        BuildConfig.API_BASE_URL.trimEnd('/') + "/sessions/$it"
    }

private fun isWorkoutSession(session: SessionWithAscents): Boolean =
    session.exercises.isNotEmpty() && session.ascents.isEmpty()

private fun formatWorkSeconds(totalSeconds: Int): String {
    val seconds = totalSeconds.coerceAtLeast(0)
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val rest = seconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, rest)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, rest)
    }
}

private fun buildSessionCard(
    session: SessionWithAscents,
    gymName: String,
    grades: List<GradeEntity>,
): Bitmap {
    val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(0xFF0B0B12.toInt())

    fun glow(cx: Float, cy: Float, radius: Float, color: Int, alpha: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = RadialGradient(
            cx,
            cy,
            radius,
            intArrayOf(
                Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color)),
                Color.TRANSPARENT,
            ),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), paint)
    }
    glow(980f, 90f, 760f, ORANGE, 78)
    glow(40f, 1840f, 820f, TEAL, 42)

    val sansBold = Typeface.create("sans-serif", Typeface.BOLD)
    val sansBlack = Typeface.create("sans-serif-black", Typeface.NORMAL)
    val serifItalic = Typeface.create("serif", Typeface.ITALIC)

    fun paint(size: Float, color: Int, typeface: Typeface = Typeface.DEFAULT): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            this.typeface = typeface
        }

    fun tracked(text: String, x: Float, y: Float, spacing: Float, p: Paint) {
        var cx = x
        text.forEach { ch ->
            canvas.drawText(ch.toString(), cx, y, p)
            cx += p.measureText(ch.toString()) + spacing
        }
    }

    val watermark = (session.session.serverId?.toLong() ?: session.session.localId) % 100L
    canvas.drawText(
        watermark.toString(),
        700f,
        2070f,
        paint(620f, 0x14F6F1E7.toInt(), sansBlack).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
        },
    )

    canvas.drawCircle(92f, 100f, 11f, paint(11f, ORANGE).apply { style = Paint.Style.FILL })
    tracked("CHALKIN", 126f, 116f, 6f, paint(34f, CREAM, sansBold))
    val date = runCatching {
        Instant.ofEpochMilli(session.session.startedAt)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es")))
    }.getOrDefault(session.session.date)
    val datePaint = paint(26f, MUTED, sansBold)
    canvas.drawText(date, 992f - datePaint.measureText(date), 116f, datePaint)
    val line = paint(2f, 0x1FF6F1E7).apply { strokeWidth = 2f }
    canvas.drawLine(88f, 168f, 992f, 168f, line)

    tracked(
        fitText("SESIÓN · $gymName", 850f, paint(26f, ORANGE, sansBold)),
        88f,
        260f,
        5f,
        paint(26f, ORANGE, sansBold),
    )

    val title = session.session.title?.takeIf { it.isNotBlank() } ?: gymName
    val titleSize = if (title.length > 18) 52f else 68f
    val titlePaint = paint(titleSize, CREAM, sansBlack)
    canvas.drawText(fitText(title, 900f, titlePaint), 78f, 380f, titlePaint)
    session.session.subtitle?.takeIf { it.isNotBlank() }?.let {
        val subtitlePaint = paint(28f, MUTED)
        canvas.drawText(fitText(it, 900f, subtitlePaint), 88f, 440f, subtitlePaint)
    }

    val isWorkout = isWorkoutSession(session)
    val workoutGroups = if (isWorkout) {
        session.exercises.groupBy { exercise ->
            exercise.workoutName?.takeIf { it.isNotBlank() } ?: "Entrenamiento"
        }
    } else {
        emptyMap()
    }
    val multipleWorkouts = isWorkout && workoutGroups.size > 1
    val blocks = if (isWorkout) session.exercises.size else session.ascents.size
    val bigNumber = if (multipleWorkouts) workoutGroups.size else blocks
    val bigLabel = if (multipleWorkouts) "entrenamientos" else "bloques"
    canvas.drawText(bigNumber.toString(), 78f, 750f, paint(280f, CREAM, sansBlack))
    canvas.drawText(bigLabel, 88f, 850f, paint(70f, CREAM, sansBlack))
    canvas.drawText("en vertical.", 88f, 940f, paint(64f, CREAM, serifItalic))

    val flashes = session.ascents.count { it.status == AscentStatus.FLASH }
    val sends = session.ascents.count {
        it.status == AscentStatus.FLASH ||
            it.status == AscentStatus.SEND ||
            it.status == AscentStatus.REPEAT
    }
    val maxGrade = session.ascents
        .filter { it.status != AscentStatus.PROJECT }
        .mapNotNull { ascent -> grades.firstOrNull { it.id == ascent.gradeId } }
        .maxByOrNull { it.relativeDifficulty }
        ?.label ?: "—"

    val labels: List<Pair<String, String>> = if (isWorkout) {
        val totalSets = session.exercises.sumOf { it.completedSets ?: 0 }
        val totalReps = session.exercises.sumOf { it.completedReps ?: 0 }
        val totalWork = session.exercises.sumOf { it.actualWorkSeconds ?: 0 }
        listOf(
            "BLOQUES" to blocks.toString(),
            "SERIES" to totalSets.toString(),
            "REPS" to totalReps.toString(),
            "TRABAJO" to formatWorkSeconds(totalWork),
        )
    } else {
        listOf(
            "BLOQUES" to blocks.toString(),
            "FLASHES" to flashes.toString(),
            "ENCADENADOS" to sends.toString(),
            "MÁX." to maxGrade,
        )
    }
    var x = 88f
    labels.forEach { (label, value) ->
        canvas.drawText(value, x, 1090f, paint(52f, CREAM, sansBlack))
        tracked(label, x, 1130f, 3f, paint(20f, MUTED, sansBold))
        x += 226f
    }

    canvas.drawLine(88f, 1190f, 992f, 1190f, line)
    tracked(
        when {
            multipleWorkouts -> "ENTRENAMIENTOS"
            isWorkout -> "BLOQUES DEL ENTRENAMIENTO"
            else -> "BLOQUES POR GRADO"
        },
        88f,
        1250f,
        4f,
        paint(22f, TEAL, sansBold),
    )

    var y = 1300f
    if (multipleWorkouts) {
        val entries = workoutGroups.entries.toList()
        val shown = if (entries.size > 6) entries.take(5) else entries.take(6)
        shown.forEach { (name, groupExercises) ->
            val namePaint = paint(26f, CREAM, sansBold)
            canvas.drawText(fitText(name, 800f, namePaint), 88f, y, namePaint)
            val work = groupExercises.sumOf { it.actualWorkSeconds ?: 0 }
            val summary = "${groupExercises.size} bloques · ${formatWorkSeconds(work)}"
            val summaryPaint = paint(20f, MUTED, sansBold)
            canvas.drawText(fitText(summary, 800f, summaryPaint), 88f, y + 26f, summaryPaint)
            y += 70f
        }
        if (entries.size > shown.size) {
            canvas.drawText(
                "+${entries.size - shown.size} entrenamientos más",
                88f,
                y,
                paint(22f, MUTED, sansBold),
            )
        }
    } else if (isWorkout) {
        val labelPaint = paint(24f, CREAM, sansBold)
        session.exercises.take(6).forEach { exercise ->
            val totalReps = (exercise.sets ?: 1) *
                (exercise.reps?.toIntOrNull() ?: 1)
            val doneReps = exercise.completedReps ?: 0
            val ratio = if (totalReps > 0) {
                doneReps.toFloat() / totalReps
            } else {
                0f
            }
            val label = fitText(exerciseShareLabel(exercise), 180f, labelPaint)
            canvas.drawText(label, 88f, y, labelPaint)
            canvas.drawRoundRect(280f, y - 18f, 900f, y, 8f, 8f, paint(0f, 0x22F6F1E7))
            if (ratio > 0f) {
                canvas.drawRoundRect(
                    280f,
                    y - 18f,
                    280f + 620f * ratio.coerceIn(0f, 1f),
                    y,
                    8f,
                    8f,
                    paint(0f, TEAL),
                )
            }
            canvas.drawText("$doneReps/$totalReps", 930f, y, paint(24f, MUTED, sansBold))
            y += 48f
        }
    } else {
        val grouped = session.ascents
            .groupBy { it.gradeId }
            .mapNotNull { (gradeId, ascents) ->
                grades.firstOrNull { it.id == gradeId }?.let { it to ascents.size }
            }
            .sortedByDescending { it.second }
            .take(6)
        val max = grouped.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
        grouped.forEach { (grade, count) ->
            val color = runCatching { Color.parseColor(grade.colorHex) }.getOrDefault(TEAL)
            canvas.drawText(grade.label, 88f, y, paint(26f, CREAM, sansBold))
            canvas.drawRoundRect(280f, y - 18f, 900f, y, 8f, 8f, paint(0f, 0x22F6F1E7))
            canvas.drawRoundRect(
                280f,
                y - 18f,
                280f + 620f * count / max,
                y,
                8f,
                8f,
                paint(0f, color),
            )
            canvas.drawText(count.toString(), 930f, y, paint(26f, MUTED, sansBold))
            y += 48f
        }
    }

    canvas.drawLine(88f, 1720f, 992f, 1720f, line)
    tracked("CHALKIN · ENTRENA EN VERTICAL", 88f, 1800f, 6f, paint(24f, MUTED, sansBold))
    return bitmap
}

private fun exerciseShareLabel(exercise: LocalExerciseEntity): String {
    exercise.notes?.trim()?.takeIf { it.isNotBlank() }?.let {
        return it.take(40)
    }
    val type = when (exercise.exerciseType) {
        "fingerboard" -> "Fingerboard"
        "pullups" -> "Dominadas"
        "campus" -> "Campus"
        "block" -> "Levantamiento"
        else -> exercise.exerciseType.replaceFirstChar { it.uppercase() }
    }
    val grip = when (exercise.grip) {
        "semi_arch" -> "semiarqueo"
        "extension" -> "extensión"
        "open" -> "abierta"
        "half_crimp" -> "semicrimp"
        "full_crimp" -> "crimp"
        "two_finger" -> "2 dedos"
        "pinch" -> "pinza"
        "mono" -> "mono"
        else -> null
    }
    return listOfNotNull(type, grip).joinToString(" · ")
}

private fun fitText(text: String, maxWidth: Float, paint: Paint): String {
    if (paint.measureText(text) <= maxWidth) return text
    var cut = text
    while (cut.isNotEmpty() && paint.measureText("$cut…") > maxWidth) {
        cut = cut.dropLast(1)
    }
    return "$cut…"
}
