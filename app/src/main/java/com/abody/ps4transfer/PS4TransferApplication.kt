package com.abody.ps4transfer

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.os.Build

class PS4TransferApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel("ps4_transfer_active", "PS4 Transfer", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Transfer status and controls"
                    setShowBadge(false)
                }
            )
        }
        try {
            val intent = Intent(this, TransferKeepAliveService::class.java)
                .setAction(TransferKeepAliveService.ACTION_BOOTSTRAP)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent)
            else startService(intent)
        } catch (error: Exception) {
            ErrorLogManager.record(this, "transfer-service-bootstrap", error)
        }
    }
}
