package es.chalkin.app.sense

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import dagger.hilt.android.AndroidEntryPoint
import es.chalkin.app.MainActivity
import es.chalkin.app.R
import es.chalkin.app.notifications.LocalNotifications
import es.chalkin.app.sense.ble.SenseConnectionState
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SenseForegroundService : Service() {
    @Inject lateinit var manager: SenseConnectionManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observer: Job? = null

    override fun onCreate() {
        super.onCreate()
        LocalNotifications.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_DISCONNECT) {
            manager.disconnect()
            stopSelf()
            return START_NOT_STICKY
        }
        startForegroundCompat(notification("Conectando con Chalkin Sense…"))
        if (observer == null) {
            observer = scope.launch {
                manager.state.collectLatest { state ->
                    when (state) {
                        is SenseConnectionState.Connected -> {
                            val name = state.name ?: "Chalkin Sense"
                            notify(notification("Conectado a $name"))
                        }
                        is SenseConnectionState.Scanning,
                        is SenseConnectionState.Connecting,
                        -> notify(notification("Conectando con Chalkin Sense…"))
                        is SenseConnectionState.Failed -> stopSelf()
                        SenseConnectionState.Disconnected -> stopSelf()
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun notification(text: String): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val disconnectIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, SenseForegroundService::class.java).setAction(ACTION_DISCONNECT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, LocalNotifications.SENSE_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_sense)
            .setContentTitle("Chalkin Sense")
            .setContentText(text)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Desconectar", disconnectIntent)
            .build()
    }

    private fun notify(notification: Notification) {
        val manager = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        manager.notify(NOTIFICATION_ID, notification)
    }

    override fun onDestroy() {
        observer?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_DISCONNECT = "es.chalkin.app.sense.DISCONNECT"
        private const val NOTIFICATION_ID = 2002
    }
}
