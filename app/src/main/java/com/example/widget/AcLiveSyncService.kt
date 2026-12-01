package com.example.widget

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.prefs.CachedAcSnapshot
import com.example.data.repository.AcRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Lightweight screen-aware Foreground Service that keeps the Android home screen widget
 * synced in near real-time (every 2.5s) with the ESP32 controller whenever the device
 * screen is ON — immediately reflecting changes made from the Web Dashboard, Physical
 * Remote, or Home Assistant.
 *
 * Battery protection:
 * - Completely pauses polling when the screen turns OFF (ACTION_SCREEN_OFF).
 * - Immediately fetches fresh state on screen wake / unlock (ACTION_SCREEN_ON / ACTION_USER_PRESENT).
 * - Skips polling while MainActivity is in the foreground (ViewModel already polls directly).
 */
class AcLiveSyncService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var repository: AcRepository
    private var pollingJob: Job? = null
    private var lastNotificationSummary: String = ""

    @Volatile
    private var isScreenInteractive: Boolean = true

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenInteractive = false
                    stopPollingLoop()
                }

                Intent.ACTION_SCREEN_ON,
                Intent.ACTION_USER_PRESENT -> {
                    isScreenInteractive = true
                    startPollingLoop(immediate = true)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        repository = AcRepository.getInstance(applicationContext)
        createNotificationChannel()

        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        isScreenInteractive = powerManager?.isInteractive ?: true

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            serviceScope.launch {
                repository.setLiveSyncEnabled(false)
            }
            stopPollingLoop()
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }

        val summaryText = lastNotificationSummary.ifEmpty { "Syncing with ESP32 controller…" }
        val initialNotification = buildNotification(summaryText)
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, initialNotification, fgsType)
        isRunning = true

        if (isScreenInteractive && pollingJob?.isActive != true) {
            startPollingLoop(immediate = true)
        }
        return START_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        isRunning = false
        stopPollingLoop()
        stopSelf()
    }

    override fun onDestroy() {
        isRunning = false
        runCatching { unregisterReceiver(screenReceiver) }
        stopPollingLoop()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startPollingLoop(immediate: Boolean) {
        pollingJob?.cancel()
        pollingJob = serviceScope.launch {
            if (!immediate) {
                delay(LIVE_POLL_INTERVAL_MS)
            }
            while (isActive && isScreenInteractive) {
                val snapshot = repository.getSnapshot()
                if (!snapshot.liveSyncEnabled) {
                    stopForegroundCompat()
                    stopSelf()
                    return@launch
                }

                // Skip duplicate LAN calls while MainActivity is actively polling in foreground
                if (!repository.isAppInForeground.get()) {
                    repository.refreshStatus(syncWidget = true, forceWidgetUpdate = false)
                }

                val updated = repository.getSnapshot()
                updateNotificationIfChanged(updated)
                delay(LIVE_POLL_INTERVAL_MS)
            }
        }
    }

    private fun stopPollingLoop() {
        pollingJob?.cancel()
        pollingJob = null
    }

    private fun stopForegroundCompat() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    private fun updateNotificationIfChanged(snapshot: CachedAcSnapshot) {
        val status = snapshot.status
        val summary = if (!snapshot.isOnline) {
            "Offline • Last known: ${if (status.power) "${status.temp}°C" else "OFF"}"
        } else if (status.power) {
            "${status.modeDisplayName()} ${status.temp}°C • ${status.formattedWatts()}"
        } else {
            "OFF • Standby ${status.formattedWatts()}"
        }
        if (summary == lastNotificationSummary) return
        lastNotificationSummary = summary
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.notify(NOTIFICATION_ID, buildNotification(summary))
    }

    private fun buildNotification(contentText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, AcLiveSyncService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_widget_refresh)
            .setContentTitle("Croma AC Live Sync")
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPending)
            .addAction(0, "Stop", stopPending)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Live Widget Sync",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Keeps the Croma AC home screen widget synced in real time while screen is active."
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "croma_ac_live_sync_channel"
        private const val NOTIFICATION_ID = 41501
        private const val LIVE_POLL_INTERVAL_MS = 2500L
        private const val ACTION_START = "com.example.action.START_LIVE_SYNC"
        private const val ACTION_STOP = "com.example.action.STOP_LIVE_SYNC"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            if (isRunning) return
            val intent = Intent(context.applicationContext, AcLiveSyncService::class.java).apply {
                action = ACTION_START
            }
            runCatching {
                ContextCompat.startForegroundService(context.applicationContext, intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context.applicationContext, AcLiveSyncService::class.java)
            runCatching {
                context.applicationContext.stopService(intent)
            }
        }
    }
}
