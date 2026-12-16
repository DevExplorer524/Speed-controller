package com.shehabgo.speedinternet.core.network

import com.shehabgo.speedinternet.core.model.NetworkTransport
import com.shehabgo.speedinternet.core.model.SpeedLimitConfig

/**
 * Pure decision logic for automatic daily Wi-Fi data throttling.
 */
object DailyDataUsagePolicy {
    const val DEFAULT_DAILY_LIMIT_MB: Long = 1024L
    const val THROTTLE_900_KBPS_BYTES_PER_SEC: Long = 900_000L / 8L // 112,500 B/s
    const val PRESET_DAILY_LIMIT_THROTTLE_ID: String = "daily_limit_throttle"

    fun shouldThrottleWifi(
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
        if (!shouldThrottleWifi(transport, todayWifiUsedBytes, dailyLimitMb)) {
            return normalLimit
        }
        return SpeedLimitConfig(
            downloadBytesPerSec = THROTTLE_900_KBPS_BYTES_PER_SEC,
            uploadBytesPerSec = THROTTLE_900_KBPS_BYTES_PER_SEC,
            presetId = PRESET_DAILY_LIMIT_THROTTLE_ID,
        )
    }
}
