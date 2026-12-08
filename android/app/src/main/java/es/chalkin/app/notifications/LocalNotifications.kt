package es.chalkin.app.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import es.chalkin.app.MainActivity
import es.chalkin.app.R

object LocalNotifications {
    const val SYNC_CHANNEL = "chalkin_sync"
    const val SENSE_CHANNEL = "chalkin_sense"
    const val WORKOUT_CHANNEL = "chalkin_workout"
    const val SYNC_ERROR_ID = 2001

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(
                SYNC_CHANNEL,
                "Sincronización",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Avisos cuando una sesión no se puede subir"
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                SENSE_CHANNEL,
                "Chalkin Sense",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Estado de la conexión con el sensor"
                setShowBadge(false)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                WORKOUT_CHANNEL,
                "Entrenamientos",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Temporizador de entrenamientos de fingerboard"
                setShowBadge(false)
            }
        )
    }

    @SuppressLint("MissingPermission")
    fun notifySyncError(context: Context, failed: Int) {
        if (!canNotify(context)) return
        ensureChannels(context)
        val intent = Intent(context, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, SYNC_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_sense)
            .setContentTitle("No se pudieron sincronizar tus sesiones")
            .setContentText(
                if (failed == 1) "1 sesión sigue pendiente. Ábrela para reintentar."
                else "$failed sesiones siguen pendientes. Ábrelas para reintentar."
            )
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(SYNC_ERROR_ID, notification)
        }
    }

    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }
}
