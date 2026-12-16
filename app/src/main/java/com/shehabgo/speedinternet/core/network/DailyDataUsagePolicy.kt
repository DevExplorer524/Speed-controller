package com.shehabgo.speedinternet.core.network

import com.shehabgo.speedinternet.core.model.DailyLimitAction
import com.shehabgo.speedinternet.core.model.NetworkTransport
import com.shehabgo.speedinternet.core.model.SpeedLimitConfig

/**
 * Pure decision logic for automatic daily Wi-Fi data throttling or blocking.
 */
object DailyDataUsagePolicy {
    const val DEFAULT_DAILY_LIMIT_MB: Long = 1024L
    const val THROTTLE_900_KBPS_BYTES_PER_SEC: Long = 900_000L / 8L // 112,500 B/s
    const val BLOCK_BYTES_PER_SEC: Long = 1L // 1 B/s effectively drops all traffic (0L means unlimited)
    const val PRESET_DAILY_LIMIT_THROTTLE_ID: String = "daily_limit_throttle"
    const val PRESET_DAILY_LIMIT_BLOCK_ID: String = "daily_limit_block"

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

    fun shouldBlockWifi(
        transport: NetworkTransport,
        todayWifiUsedBytes: Long,
        dailyLimitMb: Long,
        action: DailyLimitAction,
    ): Boolean {
        return action == DailyLimitAction.BLOCK_WIFI &&
            shouldThrottleWifi(transport, todayWifiUsedBytes, dailyLimitMb)
    }

    fun resolveLimitWithDailyCap(
        normalLimit: SpeedLimitConfig,
        transport: NetworkTransport,
        todayWifiUsedBytes: Long,
        dailyLimitMb: Long,
        action: DailyLimitAction = DailyLimitAction.SLOW_DOWN,
    ): SpeedLimitConfig {
        if (!shouldThrottleWifi(transport, todayWifiUsedBytes, dailyLimitMb)) {
            return normalLimit
        }
        return when (action) {
            DailyLimitAction.SLOW_DOWN -> SpeedLimitConfig(
                downloadBytesPerSec = THROTTLE_900_KBPS_BYTES_PER_SEC,
                uploadBytesPerSec = THROTTLE_900_KBPS_BYTES_PER_SEC,
                presetId = PRESET_DAILY_LIMIT_THROTTLE_ID,
            )

            DailyLimitAction.BLOCK_WIFI -> SpeedLimitConfig(
                downloadBytesPerSec = BLOCK_BYTES_PER_SEC,
                uploadBytesPerSec = BLOCK_BYTES_PER_SEC,
                presetId = PRESET_DAILY_LIMIT_BLOCK_ID,
            )
        }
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
