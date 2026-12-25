package es.chalkin.app.ui.wrapped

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
import es.chalkin.app.data.remote.WrappedDto
import es.chalkin.app.ui.session.pruneSharedCache
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val W = 1080
private const val H = 1920
private const val CREAM = 0xFFF6F1E7.toInt()
private const val ORANGE = 0xFFFF6B35.toInt()
private const val TEAL = 0xFF2EC4B6.toInt()
private const val AMBER = 0xFFF5B301.toInt()
private const val MUTED = 0x8CF6F1E7.toInt()

suspend fun shareWrappedCard(context: Context, data: WrappedDto) {
    val file = withContext(Dispatchers.Default) {
        val bitmap = buildWrappedCard(data)
        try {
            withContext(Dispatchers.IO) {
                val dir = File(context.cacheDir, "shared").apply { mkdirs() }
                val target = File(dir, "chalkin-wrapped-${data.year}.png")
                FileOutputStream(target).use { output ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
                }
                pruneSharedCache(dir, keepName = target.name)
                target
            }
        } finally {
            bitmap.recycle()
        }
    }
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file,
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(
            Intent.EXTRA_TEXT,
            "${data.totals.blocks} bloques después. ${data.totals.sessions} sesiones y " +
                "${data.totals.hours} horas en Chalkin.",
        )
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    withContext(Dispatchers.Main) {
        context.startActivity(Intent.createChooser(intent, "Compartir mi año"))
    }
}

private fun buildWrappedCard(data: WrappedDto): Bitmap {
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
    glow(1000f, 80f, 760f, ORANGE, 82)
    glow(40f, 1840f, 860f, TEAL, 48)

    val sans = Typeface.create("sans-serif", Typeface.NORMAL)
    val sansBold = Typeface.create("sans-serif", Typeface.BOLD)
    val sansBlack = Typeface.create("sans-serif-black", Typeface.NORMAL)
    val serifItalic = Typeface.create("serif", Typeface.ITALIC)

    fun paint(size: Float, color: Int, typeface: Typeface = sans): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            this.typeface = typeface
        }

    fun tracked(text: String, x: Float, y: Float, spacing: Float, p: Paint) {
        var cx = x
        text.forEach { char ->
            canvas.drawText(char.toString(), cx, y, p)
            cx += p.measureText(char.toString()) + spacing
        }
    }

    // Ghost year outline.
    val ghost = paint(620f, Color.TRANSPARENT, sansBlack).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        this.color = 0x14F6F1E7
    }
    canvas.drawText((data.year % 100).toString(), 700f, 2070f, ghost)

    // Header.
    canvas.drawCircle(92f, 100f, 11f, paint(11f, ORANGE).apply { style = Paint.Style.FILL })
    tracked("CHALKIN", 126f, 116f, 6f, paint(34f, CREAM, sansBold))
    val yearPaint = paint(26f, MUTED, sansBold)
    canvas.drawText(data.year.toString(), 992f - yearPaint.measureText(data.year.toString()), 116f, yearPaint)
    val line = paint(2f, 0x1FF6F1E7).apply { strokeWidth = 2f }
    canvas.drawLine(88f, 168f, 992f, 168f, line)

    // Kicker.
    tracked(
        "CHALKIN WRAPPED · ${data.year}",
        88f,
        260f,
        5f,
        paint(26f, ORANGE, sansBold),
    )

    // Hero number.
    val blocks = data.totals.blocks.toString()
    canvas.drawText(blocks, 78f, 700f, paint(320f, CREAM, sansBlack))
    canvas.drawText("bloques", 88f, 820f, paint(84f, CREAM, sansBlack))
    canvas.drawText("después.", 88f, 920f, paint(84f, CREAM, serifItalic))

    // Lead.
    val lead = paint(38f, 0xC7F6F1E7.toInt())
    canvas.drawText(
        "${data.totals.sessions} sesiones · ${data.totals.gyms} gimnasios · ${data.totals.hours} horas",
        88f,
        1040f,
        lead,
    )

    canvas.drawLine(88f, 1100f, 992f, 1100f, line)

    // Months.
    tracked("TU AÑO, MES A MES", 88f, 1165f, 5f, paint(24f, TEAL, sansBold))
    val maxMonth = data.months.maxOfOrNull { it.blocks }?.coerceAtLeast(1) ?: 1
    val barWidth = 56f
    val gap = (904f - barWidth * 12) / 11f
    val baseY = 1360f
    data.months.take(12).forEachIndexed { index, month ->
        val height = if (month.blocks > 0) {
            (month.blocks.toFloat() / maxMonth * 130f).coerceAtLeast(8f)
        } else {
            4f
        }
        val x = 88f + index * (barWidth + gap)
        val best = month.month == data.bestMonth?.month
        canvas.drawRoundRect(
            x,
            baseY - height,
            x + barWidth,
            baseY,
            7f,
            7f,
            paint(0f, if (best) TEAL else 0x38F6F1E7.toInt()),
        )
        val labelPaint = paint(20f, if (best) TEAL else MUTED, sansBold)
        val label = month.short.take(1)
        canvas.drawText(
            label,
            x + barWidth / 2 - labelPaint.measureText(label) / 2,
            baseY + 28f,
            labelPaint,
        )
    }

    val status = data.status
    canvas.drawText(
        "${status.flashPct}% flash · ${data.totals.weeksActive} semanas activas · " +
            "racha ${data.totals.longestStreak}",
        88f,
        1435f,
        paint(29f, 0xBFF6F1E7.toInt()),
    )

    // Grade and gym.
    tracked("TU ZONA DE CONFORT", 88f, 1505f, 5f, paint(24f, AMBER, sansBold))
    val grade = data.topGrade?.label ?: "—"
    canvas.drawText(grade, 88f, 1605f, paint(66f, CREAM, sansBlack))
    data.hardestGrade?.let {
        canvas.drawText("Tu techo: ${it.label}", 88f, 1658f, paint(28f, MUTED))
    }
    data.topGym?.let {
        canvas.drawText("Tu segunda casa: ${it.name}", 88f, 1705f, paint(28f, MUTED))
    }

    // Bottom stats.
    val footerLine = paint(2f, 0x1FF6F1E7)
    canvas.drawLine(88f, 1750f, 992f, 1750f, footerLine)
    tracked("CHALKIN · ${data.year}", 88f, 1828f, 7f, paint(26f, MUTED, sansBold))
    val user = data.user?.username?.uppercase().orEmpty()
    canvas.drawText(
        user,
        992f - paint(24f, MUTED, sansBold).measureText(user),
        1828f,
        paint(24f, MUTED, sansBold),
    )

    return bitmap
}
