package com.example.gamecare

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    // Ten goi Lien Quan Mobile Viet Nam. Neu ban choi ban khac, doi o day.
    private val gamePackage = "com.garena.game.kgvn"

    private lateinit var tvStats: TextView
    private lateinit var tvSummary: TextView
    private lateinit var btnLog: Button
    private val handler = Handler(Looper.getMainLooper())

    private val refresh = object : Runnable {
        override fun run() {
            updateStats()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "GameCare"
        val pad = (16 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        tvStats = TextView(this).apply { textSize = 18f; typeface = Typeface.MONOSPACE }
        root.addView(tvStats)

        fun button(text: String, onClick: () -> Unit): Button {
            val b = Button(this).apply {
                this.text = text
                isAllCaps = false
                setOnClickListener { onClick() }
            }
            root.addView(b, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            return b
        }

        button("1. Bật Không làm phiền") { enableDnd() }
        button("2. Không giới hạn pin cho game (mở cài đặt)") {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        btnLog = button("3. Bắt đầu ghi log") { toggleLog() }
        button("4. Mở Liên Quân") { launchGame() }
        button("Xem tóm tắt log gần nhất") { tvSummary.text = Stats.summarizeLatestLog(this) }

        tvSummary = TextView(this).apply {
            textSize = 15f
            gravity = Gravity.START
            setPadding(0, pad, 0, 0)
        }
        root.addView(tvSummary)

        setContentView(ScrollView(this).apply { addView(root) })

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        handler.post(refresh)
    }

    override fun onPause() {
        handler.removeCallbacks(refresh)
        super.onPause()
    }

    private fun updateStats() {
        val b = Stats.battery(this)
        val hot = if (b.tempC >= 42f) "  ⚠ NÓNG" else ""
        tvStats.text = buildString {
            appendLine("RAM trống : ${Stats.freeRamMb(this@MainActivity)} / ${Stats.totalRamMb(this@MainActivity)} MB")
            appendLine("Nhiệt pin : ${b.tempC}°C$hot")
            appendLine("Pin       : ${b.level}%${if (b.charging) " (đang sạc)" else ""}")
            append("Bộ nhớ    : trống ${"%.1f".format(Stats.freeStorageGb())} GB")
        }
        btnLog.text = if (LogService.running) "3. Dừng ghi log" else "3. Bắt đầu ghi log"
    }

    private fun enableDnd() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            Toast.makeText(this, "Hãy cấp quyền cho GameCare rồi bấm lại", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            return
        }
        val on = nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL
        nm.setInterruptionFilter(
            if (on) NotificationManager.INTERRUPTION_FILTER_PRIORITY
            else NotificationManager.INTERRUPTION_FILTER_ALL
        )
        Toast.makeText(this, if (on) "Đã bật Không làm phiền" else "Đã tắt Không làm phiền", Toast.LENGTH_SHORT).show()
    }

    private fun toggleLog() {
        val i = Intent(this, LogService::class.java)
        if (LogService.running) {
            stopService(i)
        } else {
            startForegroundService(i)
        }
        handler.postDelayed({ updateStats() }, 300)
    }

    private fun launchGame() {
        val i = packageManager.getLaunchIntentForPackage(gamePackage)
        if (i == null) {
            Toast.makeText(this, "Không tìm thấy game ($gamePackage)", Toast.LENGTH_LONG).show()
        } else {
            startActivity(i)
        }
    }
}
