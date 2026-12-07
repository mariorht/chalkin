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
import es.chalkin.app.data.local.AscentStatus
import es.chalkin.app.data.local.GradeEntity
import es.chalkin.app.data.local.SessionWithAscents
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val W = 1080
private const val H = 1920
private const val CREAM = 0xFFF6F1E7.toInt()
private const val ORANGE = 0xFFFF6B35.toInt()
private const val TEAL = 0xFF2EC4B6.toInt()
private const val MUTED = 0x8CF6F1E7.toInt()

fun shareSessionCard(
    context: Context,
    session: SessionWithAscents,
    gymName: String,
    grades: List<GradeEntity>,
) {
    val bitmap = buildSessionCard(session, gymName, grades)
    val dir = File(context.cacheDir, "shared").apply { mkdirs() }
    val file = File(dir, "chalkin-sesion-${session.session.localId}.png")
    FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Compartir actividad"))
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

    canvas.drawText(
        (session.session.localId % 100).toString(),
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

    tracked("SESIÓN · $gymName", 88f, 260f, 5f, paint(26f, ORANGE, sansBold))

    val title = session.session.title?.takeIf { it.isNotBlank() } ?: gymName
    val titleSize = if (title.length > 18) 52f else 68f
    canvas.drawText(title, 78f, 380f, paint(titleSize, CREAM, sansBlack))
    session.session.subtitle?.takeIf { it.isNotBlank() }?.let {
        canvas.drawText(it, 88f, 440f, paint(28f, MUTED))
    }

    val blocks = session.ascents.size
    canvas.drawText(blocks.toString(), 78f, 750f, paint(280f, CREAM, sansBlack))
    canvas.drawText("bloques", 88f, 850f, paint(70f, CREAM, sansBlack))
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

    val labels = listOf("BLOQUES" to blocks, "FLASHES" to flashes, "SENDS" to sends, "MÁX." to maxGrade)
    var x = 88f
    labels.forEach { (label, value) ->
        canvas.drawText(value.toString(), x, 1090f, paint(52f, CREAM, sansBlack))
        tracked(label, x, 1130f, 3f, paint(20f, MUTED, sansBold))
        x += 226f
    }

    canvas.drawLine(88f, 1190f, 992f, 1190f, line)
    tracked("BLOQUES POR GRADO", 88f, 1250f, 4f, paint(22f, TEAL, sansBold))

    val grouped = session.ascents
        .groupBy { it.gradeId }
        .mapNotNull { (gradeId, ascents) ->
            grades.firstOrNull { it.id == gradeId }?.let { it to ascents.size }
        }
        .sortedByDescending { it.second }
        .take(6)
    val max = grouped.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
    var y = 1300f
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

    canvas.drawLine(88f, 1720f, 992f, 1720f, line)
    tracked("CHALKIN · ENTRENA EN VERTICAL", 88f, 1800f, 6f, paint(24f, MUTED, sansBold))
    return bitmap
}
