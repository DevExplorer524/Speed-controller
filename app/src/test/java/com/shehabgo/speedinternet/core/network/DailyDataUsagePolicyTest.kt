package com.shehabgo.speedinternet.core.network

import com.shehabgo.speedinternet.core.model.DailyLimitAction
import com.shehabgo.speedinternet.core.model.NetworkTransport
import com.shehabgo.speedinternet.core.model.SpeedLimitConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class DailyDataUsagePolicyTest {

    private val normalLimit = SpeedLimitConfig(
        downloadBytesPerSec = 500_000L,
        uploadBytesPerSec = 250_000L,
        presetId = "data_saver",
    )

    @Test
    fun wifiUnderLimit_usesNormalSpeed() {
        val usedBytes = 500L * 1024L * 1024L
        val resolved = DailyDataUsagePolicy.resolveLimitWithDailyCap(
            normalLimit = normalLimit,
            transport = NetworkTransport.WIFI,
            todayWifiUsedBytes = usedBytes,
            dailyLimitMb = 1024L,
        )
        assertEquals(normalLimit, resolved)
    }

    @Test
    fun wifiAtOrOverLimit_applies900Kbps() {
        val usedBytes = 1024L * 1024L * 1024L
        val resolved = DailyDataUsagePolicy.resolveLimitWithDailyCap(
            normalLimit = normalLimit,
            transport = NetworkTransport.WIFI,
            todayWifiUsedBytes = usedBytes,
            dailyLimitMb = 1024L,
        )
        assertEquals(DailyDataUsagePolicy.THROTTLE_900_KBPS_BYTES_PER_SEC, resolved.downloadBytesPerSec)
        assertEquals(DailyDataUsagePolicy.THROTTLE_900_KBPS_BYTES_PER_SEC, resolved.uploadBytesPerSec)
        assertEquals(DailyDataUsagePolicy.PRESET_DAILY_LIMIT_THROTTLE_ID, resolved.presetId)
    }

    @Test
    fun mobileDataOverLimit_usesNormalSpeed() {
        val usedBytes = 2048L * 1024L * 1024L
        val resolved = DailyDataUsagePolicy.resolveLimitWithDailyCap(
            normalLimit = normalLimit,
            transport = NetworkTransport.CELLULAR,
            todayWifiUsedBytes = usedBytes,
            dailyLimitMb = 1024L,
        )
        assertEquals(normalLimit, resolved)
    }

    @Test
    fun newDayAtLocalMidnight_resetsToNormalSpeed() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 13, 23, 59, 59)
            set(Calendar.MILLISECOND, 0)
        }
        val beforeMidnight = DailyDataUsageRepository.localMidnightMillis(cal.timeInMillis)
        cal.add(Calendar.SECOND, 2) // 00:00:01 next day
        val afterMidnight = DailyDataUsageRepository.localMidnightMillis(cal.timeInMillis)

        assertTrue(afterMidnight > beforeMidnight)
        assertFalse(
            DailyDataUsagePolicy.shouldThrottleWifi(
                transport = NetworkTransport.WIFI,
                todayWifiUsedBytes = 0L,
                dailyLimitMb = 1024L,
            ),
        )
    }

    @Test
    fun blockMode_wifiUnderLimit_usesNormalSpeed() {
        val usedBytes = 500L * 1024L * 1024L
        val resolved = DailyDataUsagePolicy.resolveLimitWithDailyCap(
            normalLimit = normalLimit,
            transport = NetworkTransport.WIFI,
            todayWifiUsedBytes = usedBytes,
            dailyLimitMb = 1024L,
            action = DailyLimitAction.BLOCK_WIFI,
        )
        assertEquals(normalLimit, resolved)
    }

    @Test
    fun blockMode_wifiOverLimit_blocksTraffic() {
        val usedBytes = 1024L * 1024L * 1024L
        val resolved = DailyDataUsagePolicy.resolveLimitWithDailyCap(
            normalLimit = normalLimit,
            transport = NetworkTransport.WIFI,
            todayWifiUsedBytes = usedBytes,
            dailyLimitMb = 1024L,
            action = DailyLimitAction.BLOCK_WIFI,
        )
        assertEquals(DailyDataUsagePolicy.BLOCK_BYTES_PER_SEC, resolved.downloadBytesPerSec)
        assertEquals(DailyDataUsagePolicy.BLOCK_BYTES_PER_SEC, resolved.uploadBytesPerSec)
        assertEquals(DailyDataUsagePolicy.PRESET_DAILY_LIMIT_BLOCK_ID, resolved.presetId)
    }

    @Test
    fun blockMode_mobileDataOverLimit_usesNormalSpeed() {
        val usedBytes = 2048L * 1024L * 1024L
        val resolved = DailyDataUsagePolicy.resolveLimitWithDailyCap(
            normalLimit = normalLimit,
            transport = NetworkTransport.CELLULAR,
            todayWifiUsedBytes = usedBytes,
            dailyLimitMb = 1024L,
            action = DailyLimitAction.BLOCK_WIFI,
        )
        assertEquals(normalLimit, resolved)
    }

    @Test
    fun blockMode_newDayAtLocalMidnight_unblocksToNormalSpeed() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 14, 23, 59, 59)
            set(Calendar.MILLISECOND, 0)
        }
        val beforeMidnight = DailyDataUsageRepository.localMidnightMillis(cal.timeInMillis)
        cal.add(Calendar.SECOND, 2)
        val afterMidnight = DailyDataUsageRepository.localMidnightMillis(cal.timeInMillis)

        assertTrue(afterMidnight > beforeMidnight)
        assertFalse(
            DailyDataUsagePolicy.shouldBlockWifi(
                transport = NetworkTransport.WIFI,
                todayWifiUsedBytes = 0L,
                dailyLimitMb = 1024L,
                action = DailyLimitAction.BLOCK_WIFI,
            ),
        )
    }
}
