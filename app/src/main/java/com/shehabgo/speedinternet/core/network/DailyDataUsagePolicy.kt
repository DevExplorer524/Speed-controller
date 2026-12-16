package com.shehabgo.speedinternet.core.network

import com.shehabgo.speedinternet.core.model.NetworkTransport
import com.shehabgo.speedinternet.core.model.SpeedLimitConfig

/**
 * Pure decision logic for automatic daily Wi-Fi data blocking.
 */
object DailyDataUsagePolicy {
    const val DEFAULT_DAILY_LIMIT_MB: Long = 1000L
    const val BLOCK_BYTES_PER_SEC: Long = 1L // 1 B/s effectively drops all traffic (0L means unlimited)
    const val PRESET_DAILY_LIMIT_BLOCK_ID: String = "daily_limit_block"

    fun shouldBlockWifi(
        transport: NetworkTransport,
        todayWifiUsedBytes: Long,
        dailyLimitMb: Long,
    ): Boolean {
        if (transport != NetworkTransport.WIFI) return false
        if (dailyLimitMb <= 0L) return false
        val limitBytes = dailyLimitMb * 1024L * 1024L
        return todayWifiUsedBytes >= limitBytes
    }

    fun resolveLimitWithDailyCap(
        normalLimit: SpeedLimitConfig,
        transport: NetworkTransport,
        todayWifiUsedBytes: Long,
        dailyLimitMb: Long,
    ): SpeedLimitConfig {
        if (!shouldBlockWifi(transport, todayWifiUsedBytes, dailyLimitMb)) {
            return normalLimit
        }
        return SpeedLimitConfig(
            downloadBytesPerSec = BLOCK_BYTES_PER_SEC,
            uploadBytesPerSec = BLOCK_BYTES_PER_SEC,
            presetId = PRESET_DAILY_LIMIT_BLOCK_ID,
        )
    }

    fun resolveDailyUsedBytes(
        savedBytes: Long,
        savedDate: String,
        todayDate: String,
    ): Long {
        if (savedDate != todayDate) return 0L
        return savedBytes.coerceAtLeast(0L)
    }
}
