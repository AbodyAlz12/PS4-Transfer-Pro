package com.abody.ps4transfer

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.net.wifi.WifiManager

object TransferRuntime {
    @Volatile var paused: Boolean = false
    @Volatile var cancelRequested: Boolean = false
    @Volatile var currentName: String = ""
    @Volatile var progressPercent: Int = 0
    @Volatile var progressText: String = "Ready"
}

class TransferKeepAliveService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private lateinit var manager: NotificationManager

    override fun onCreate() {
        super.onCreate()
        // Notification channel is created by PS4TransferApplication before service startup.
        // This must remain the first service operation after super.onCreate().
        startForegroundCompat(buildMinimalNotification())
        manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
    }

    private fun acquireTransferLocks() {
        if (wakeLock?.isHeld == true) return
        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$packageName:Transfer").apply {
            setReferenceCounted(false)
            acquire(6L * 60L * 60L * 1000L)
        }
        try { acquireWifiLock() } catch (caughtError: Exception) { ErrorLogManager.record(this, "transfer-wifi-lock-acquire", caughtError) }
    }

    @Suppress("DEPRECATION")
    private fun acquireWifiLock() {
        val wifiManager = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
        wifiLock = wifiManager.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "$packageName:TransferWifi").apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_BOOTSTRAP -> updateNotification()
            ACTION_START -> {
                acquireTransferLocks()
                updateNotification()
            }
            ACTION_PAUSE -> {
                TransferRuntime.paused = true
                TransferRuntime.progressText = "Paused"
                sendCommand(ACTION_PAUSE)
                updateNotification()
            }
            ACTION_RESUME -> {
                TransferRuntime.paused = false
                TransferRuntime.cancelRequested = false
                TransferRuntime.progressText = "Resuming"
                sendCommand(ACTION_RESUME)
                updateNotification()
            }
            ACTION_CANCEL -> {
                TransferRuntime.cancelRequested = true
                TransferRuntime.paused = false
                TransferRuntime.progressText = "Cancelling"
                sendCommand(ACTION_CANCEL)
                updateNotification()
            }
            ACTION_UPDATE -> {
                TransferRuntime.currentName = intent.getStringExtra(EXTRA_NAME) ?: TransferRuntime.currentName
                TransferRuntime.progressPercent = intent.getIntExtra(EXTRA_PERCENT, TransferRuntime.progressPercent).coerceIn(0, 100)
                TransferRuntime.progressText = intent.getStringExtra(EXTRA_TEXT) ?: TransferRuntime.progressText
                updateNotification()
            }
        }
        return START_NOT_STICKY
    }

    private fun sendCommand(action: String) {
        sendBroadcast(Intent(ACTION_COMMAND).setPackage(packageName).putExtra(EXTRA_COMMAND, action))
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildMinimalNotification(): Notification {
        val builder = createNotificationBuilder()
        builder.setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("PS4 Transfer Pro")
            .setContentText("خدمة النقل تعمل")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_PROGRESS)
        return builder.build()
    }

    private fun buildNotification(): Notification {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val launchPending = launchIntent?.let {
            PendingIntent.getActivity(this, 1, it, PendingIntent.FLAG_UPDATE_CURRENT or immutableFlag())
        }
        val builder = createNotificationBuilder()
        builder.setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle(TransferRuntime.currentName.ifBlank { "PS4 Transfer Pro" })
            .setContentText("${TransferRuntime.progressText} • ${TransferRuntime.progressPercent}%")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setProgress(100, TransferRuntime.progressPercent, false)
            .setContentIntent(launchPending)
        val prefs = getSharedPreferences("ps4", MODE_PRIVATE)
        val controlsEnabled = prefs.getBoolean("notification_controls", true)
        val english = prefs.getString("language", "ar") == "en"
        if (controlsEnabled) {
            if (TransferRuntime.paused) {
                builder.addAction(Notification.Action.Builder(null, if (english) "Resume" else "استئناف", actionPending(ACTION_RESUME, 3)).build())
            } else {
                builder.addAction(Notification.Action.Builder(null, if (english) "Pause" else "إيقاف مؤقت", actionPending(ACTION_PAUSE, 2)).build())
            }
            builder.addAction(Notification.Action.Builder(null, if (english) "Cancel" else "إلغاء", actionPending(ACTION_CANCEL, 4)).build())
        }
        return builder.build()
    }

    private fun createNotificationBuilder(): Notification.Builder {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) return Notification.Builder(this, CHANNEL_ID)
        @Suppress("DEPRECATION")
        return Notification.Builder(this)
    }

    private fun actionPending(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, TransferKeepAliveService::class.java).setAction(action)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or immutableFlag()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            PendingIntent.getForegroundService(this, requestCode, intent, flags)
        else PendingIntent.getService(this, requestCode, intent, flags)
    }

    private fun immutableFlag(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0

    private fun updateNotification() {
        if (::manager.isInitialized) manager.notify(NOTIFICATION_ID, buildNotification())
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        try { if (wakeLock?.isHeld == true) wakeLock?.release() } catch (caughtError: Exception) { ErrorLogManager.record(this, "transfer-wake-lock-release", caughtError) }
        try { if (wifiLock?.isHeld == true) wifiLock?.release() } catch (caughtError: Exception) { ErrorLogManager.record(this, "transfer-wifi-lock-release", caughtError) }
        wakeLock = null
        wifiLock = null
        TransferRuntime.paused = false
        super.onDestroy()
    }

    companion object {
        const val ACTION_BOOTSTRAP = "com.abody.ps4transfer.BOOTSTRAP"
        const val ACTION_START = "com.abody.ps4transfer.START"
        const val ACTION_PAUSE = "com.abody.ps4transfer.PAUSE"
        const val ACTION_RESUME = "com.abody.ps4transfer.RESUME"
        const val ACTION_CANCEL = "com.abody.ps4transfer.CANCEL"
        const val ACTION_UPDATE = "com.abody.ps4transfer.UPDATE"
        const val ACTION_COMMAND = "com.abody.ps4transfer.COMMAND"
        const val EXTRA_COMMAND = "command"
        const val EXTRA_NAME = "name"
        const val EXTRA_PERCENT = "percent"
        const val EXTRA_TEXT = "text"
        private const val CHANNEL_ID = "ps4_transfer_active"
        private const val NOTIFICATION_ID = 4201
    }
}
