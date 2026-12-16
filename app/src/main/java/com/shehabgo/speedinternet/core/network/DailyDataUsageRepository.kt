package com.shehabgo.speedinternet.core.network

import android.app.AppOpsManager
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.os.Process
import java.util.Calendar

/**
 * Reads daily Wi-Fi data usage from local midnight until now using [NetworkStatsManager].
 * Queries [ConnectivityManager.TYPE_WIFI] only so VPN traffic is never counted twice.
 */
object DailyDataUsageRepository {
    const val DAILY_LIMIT_BYTES: Long = 1024L * 1024L * 1024L // 1 GB

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun getTodayWifiUsedBytes(context: Context): Long {
        if (!hasUsageAccess(context)) return 0L
        val networkStatsManager =
            context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
                ?: return 0L

        val startTime = localMidnightMillis()
        val endTime = System.currentTimeMillis()
        if (endTime <= startTime) return 0L

        return runCatching {
            @Suppress("DEPRECATION")
            val bucket = networkStatsManager.querySummaryForDevice(
                ConnectivityManager.TYPE_WIFI,
                null,
                startTime,
                endTime,
            )
            (bucket?.rxBytes ?: 0L) + (bucket?.txBytes ?: 0L)
        }.getOrDefault(0L)
    }

    internal fun localMidnightMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return calendar.timeInMillis
    }

    fun localDateString(nowMillis: Long = System.currentTimeMillis()): String {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = nowMillis
        }
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        return "%04d-%02d-%02d".format(year, month, day)
    }

    fun adjustedTodayWifiUsedBytes(
        systemWifiBytesToday: Long,
        baselineBytes: Long,
        baselineDate: String,
        todayDate: String,
    ): Long {
        if (baselineDate != todayDate) return 0L
        return (systemWifiBytesToday - baselineBytes).coerceAtLeast(0L)
    }
}
