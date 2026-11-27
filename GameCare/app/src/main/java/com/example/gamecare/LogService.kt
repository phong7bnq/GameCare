package com.example.gamecare

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LogService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var writer: FileWriter? = null
    private var startMs = 0L

    private val tick = object : Runnable {
        override fun run() {
            sample()
            handler.postDelayed(this, INTERVAL_MS)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (running) return START_STICKY
        createChannel()
        val n = buildNotification("Đang ghi log...")
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTI_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTI_ID, n)
        }
        val name = "session_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".csv"
        writer = FileWriter(java.io.File(Stats.logDir(this), name)).also {
            it.write("sec,free_ram_mb,temp_c,battery_pct,charging\n")
        }
        startMs = System.currentTimeMillis()
        running = true
        handler.post(tick)
        return START_STICKY
    }

    private fun sample() {
        val sec = (System.currentTimeMillis() - startMs) / 1000
        val ram = Stats.freeRamMb(this)
        val b = Stats.battery(this)
        writer?.apply {
            write("$sec,$ram,${b.tempC},${b.level},${if (b.charging) 1 else 0}\n")
            flush()
        }
        val warn = if (b.tempC >= 42f) "  ⚠ MÁY NÓNG" else ""
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTI_ID, buildNotification("RAM trống ${ram} MB • ${b.tempC}°C • pin ${b.level}%$warn"))
    }

    private fun buildNotification(text: String): Notification {
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle("GameCare")
            .setContentText(text)
            .setContentIntent(pi)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .build()
    }

    private fun createChannel() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Ghi log khi chơi", NotificationManager.IMPORTANCE_LOW)
        )
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        try { writer?.close() } catch (_: Exception) {}
        writer = null
        running = false
        super.onDestroy()
    }

    companion object {
        const val CHANNEL = "gamecare_log"
        const val NOTI_ID = 1
        const val INTERVAL_MS = 2000L
        @Volatile var running = false
    }
}
