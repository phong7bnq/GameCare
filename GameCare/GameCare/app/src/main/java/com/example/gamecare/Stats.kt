package com.example.gamecare

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import java.io.File
import java.util.Locale

data class BatteryInfo(val level: Int, val tempC: Float, val charging: Boolean)

object Stats {

    fun totalRamMb(ctx: Context): Long {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return mi.totalMem / 1048576
    }

    fun freeRamMb(ctx: Context): Long {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return mi.availMem / 1048576
    }

    fun battery(ctx: Context): BatteryInfo {
        val i: Intent? = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val temp = (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
        val pct = if (level >= 0 && scale > 0) level * 100 / scale else -1
        return BatteryInfo(pct, temp, charging)
    }

    fun freeStorageGb(): Double {
        val st = StatFs(Environment.getDataDirectory().path)
        return st.availableBytes / 1073741824.0
    }

    fun logDir(ctx: Context): File {
        val d = File(ctx.getExternalFilesDir(null), "logs")
        d.mkdirs()
        return d
    }

    /** Doc file log moi nhat va tom tat: dinh nhiet, RAM thap nhat, thoi diem. */
    fun summarizeLatestLog(ctx: Context): String {
        val f = logDir(ctx).listFiles()?.filter { it.extension == "csv" }
            ?.maxByOrNull { it.lastModified() } ?: return "Chưa có log nào."
        val rows = f.readLines().drop(1).mapNotNull { line ->
            val p = line.split(",")
            if (p.size < 5) null else try {
                listOf(p[0].toDouble(), p[1].toDouble(), p[2].toDouble(), p[3].toDouble())
            } catch (e: Exception) { null }
        }
        if (rows.isEmpty()) return "Log ${f.name} chưa có dữ liệu."
        val hot = rows.maxByOrNull { it[2] }!!
        val low = rows.minByOrNull { it[1] }!!
        val first = rows.first()
        val last = rows.last()
        fun mmss(s: Double) = String.format(Locale.US, "%d:%02d", (s / 60).toInt(), (s % 60).toInt())
        return buildString {
            appendLine("File: ${f.name}")
            appendLine("Thời lượng: ${mmss(last[0])}  (${rows.size} mẫu)")
            appendLine("Nhiệt độ: ${first[2]}°C → ${last[2]}°C, đỉnh ${hot[2]}°C lúc ${mmss(hot[0])}")
            appendLine("RAM trống: bắt đầu ${first[1].toInt()} MB, thấp nhất ${low[1].toInt()} MB lúc ${mmss(low[0])}")
            appendLine("Vị trí: ${f.parent}")
            append(
                when {
                    hot[2] >= 42 -> "→ Máy nóng ≥42°C, nhiều khả năng chip hạ xung nhịp gây giật."
                    low[1] < 800 -> "→ RAM trống xuống dưới 800 MB, hệ thống có thể đang dọn game."
                    else -> "→ Nhiệt và RAM ổn, nguyên nhân nhiều khả năng ở mạng hoặc game."
                }
            )
        }
    }
}
