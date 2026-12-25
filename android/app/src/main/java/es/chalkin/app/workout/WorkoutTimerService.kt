package es.chalkin.app.workout

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import es.chalkin.app.MainActivity
import es.chalkin.app.R
import es.chalkin.app.notifications.LocalNotifications
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@AndroidEntryPoint
class WorkoutTimerService : Service() {
    @Inject lateinit var manager: WorkoutTimerManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observer: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        LocalNotifications.ensureChannels(this)
        val power = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = power.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "Chalkin:WorkoutTimer",
        ).apply {
            setReferenceCounted(false)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> manager.toggle()
            ACTION_SKIP -> manager.skip()
            ACTION_STOP -> {
                manager.finish(aborted = true)
                stopSelf()
                return START_NOT_STICKY
            }
        }

        startForegroundCompat(notification(manager.state.value))
        if (observer == null) {
            observer = scope.launch {
                while (isActive) {
                    val state = manager.state.value
                    if (state.finished || state.workout == null) {
                        releaseWakeLock()
                        stopSelf()
                        break
                    }
                    syncWakeLock(state.running)
                    notify(notification(state))
                    delay(1000)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun syncWakeLock(running: Boolean) {
        val lock = wakeLock ?: return
        if (running) {
            if (!lock.isHeld) lock.acquire(2 * 60 * 60 * 1000L)
        } else {
            if (lock.isHeld) lock.release()
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun notification(state: WorkoutTimerState): Notification {
        val step = state.currentStep
        val clock = formatTimerClock(state.remainingMs)
        val title = state.workout?.name ?: "Entrenamiento"
        val text = if (step == null) {
            "Preparando…"
        } else {
            "${step.phaseLabel()} · ${clock.first}${clock.second}"
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val toggleIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, WorkoutTimerService::class.java).setAction(ACTION_PLAY_PAUSE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val skipIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, WorkoutTimerService::class.java).setAction(ACTION_SKIP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, WorkoutTimerService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, LocalNotifications.WORKOUT_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_sense)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, if (state.running) "Pausar" else "Reanudar", toggleIntent)
            .addAction(0, "Saltar", skipIntent)
            .addAction(0, "Terminar", stopIntent)
            .build()
    }

    private fun notify(notification: Notification) {
        val manager = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        manager.notify(NOTIFICATION_ID, notification)
    }

    override fun onDestroy() {
        observer?.cancel()
        scope.cancel()
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_PLAY_PAUSE = "es.chalkin.app.workout.PLAY_PAUSE"
        const val ACTION_SKIP = "es.chalkin.app.workout.SKIP"
        const val ACTION_STOP = "es.chalkin.app.workout.STOP"
        private const val NOTIFICATION_ID = 2003

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, WorkoutTimerService::class.java),
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WorkoutTimerService::class.java))
        }
    }
}
