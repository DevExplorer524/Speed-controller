package com.shehabgo.speedinternet.core.network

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
            action = com.shehabgo.speedinternet.core.model.DailyLimitAction.BLOCK_WIFI,
        )
        assertEquals(normalLimit, resolved)
    }

    @Test
    fun blockMode_wifiOverLimit_applies1BytePerSec() {
        val usedBytes = 1024L * 1024L * 1024L
        val resolved = DailyDataUsagePolicy.resolveLimitWithDailyCap(
            normalLimit = normalLimit,
            transport = NetworkTransport.WIFI,
            todayWifiUsedBytes = usedBytes,
            dailyLimitMb = 1024L,
            action = com.shehabgo.speedinternet.core.model.DailyLimitAction.BLOCK_WIFI,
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
            action = com.shehabgo.speedinternet.core.model.DailyLimitAction.BLOCK_WIFI,
        )
        assertEquals(normalLimit, resolved)
    }

    @Test
    fun blockMode_newDay_resetsToNormalSpeed() {
        assertFalse(
            DailyDataUsagePolicy.shouldBlockWifi(
                transport = NetworkTransport.WIFI,
                todayWifiUsedBytes = 0L,
                dailyLimitMb = 1024L,
                action = com.shehabgo.speedinternet.core.model.DailyLimitAction.BLOCK_WIFI,
            ),
        )
    }

    @Test
    fun resolveDailyUsedBytes_firstStartOfDay_startsAtZero() {
        assertEquals(
            0L,
            DailyDataUsagePolicy.resolveDailyUsedBytes(
                savedBytes = 500L * 1024L * 1024L,
                savedDate = "",
                todayDate = "2026-12-16",
            ),
        )
    }

    @Test
    fun resolveDailyUsedBytes_restartSameDay_keepsSavedBytes() {
        val saved = 250L * 1024L * 1024L
        assertEquals(
            saved,
            DailyDataUsagePolicy.resolveDailyUsedBytes(
                savedBytes = saved,
                savedDate = "2026-12-16",
                todayDate = "2026-12-16",
            ),
        )
    }

    @Test
    fun resolveDailyUsedBytes_newDay_resetsToZero() {
        assertEquals(
            0L,
            DailyDataUsagePolicy.resolveDailyUsedBytes(
                savedBytes = 900L * 1024L * 1024L,
                savedDate = "2026-12-16",
                todayDate = "2026-12-17",
            ),
        )
    }
}
