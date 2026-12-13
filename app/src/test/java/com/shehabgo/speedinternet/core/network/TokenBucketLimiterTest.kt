package com.shehabgo.speedinternet.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TokenBucketLimiterTest {

    @Test
    fun unlimitedRateGrantsFullRequestedBytesImmediately() {
        var fakeNowNs = 1_000_000_000L
        val limiter = TokenBucketLimiter(
            rateBytesPerSec = 0L,
            nanoClock = { fakeNowNs },
        )

        assertEquals(65_536, limiter.tryConsume(65_536))
        assertEquals(0L, limiter.nanosUntilAvailable(1024))
    }

    @Test
    fun throttledRateConsumesBurstThenRefillsProportionallyWithTime() {
        var fakeNowNs = 0L
        // 100 KB/s (100_000 B/s) with 200ms burst -> 20_000 B initial capacity
        val limiter = TokenBucketLimiter(
            rateBytesPerSec = 100_000L,
            burstFactorMs = 200L,
            nanoClock = { fakeNowNs },
        )

        assertEquals(20_000, limiter.tryConsume(30_000))
        assertEquals(0, limiter.tryConsume(1024))
        assertTrue(limiter.nanosUntilAvailable(1) > 0L)

        // Advance 50ms -> refills 5_000 bytes
        fakeNowNs += 50_000_000L
        assertEquals(5_000, limiter.tryConsume(10_000))
        assertEquals(0, limiter.tryConsume(1))

        // Advance 1 second -> capped at burst capacity (20_000 bytes)
        fakeNowNs += 1_000_000_000L
        assertEquals(20_000, limiter.tryConsume(50_000))
    }

    @Test
    fun dynamicRateUpdateAppliesImmediately() {
        var fakeNowNs = 0L
        val limiter = TokenBucketLimiter(
            rateBytesPerSec = 1_000_000L,
            burstFactorMs = 200L,
            nanoClock = { fakeNowNs },
        )

        // Drain initial 200_000 B burst
        assertEquals(200_000, limiter.tryConsume(200_000))
        assertEquals(0, limiter.tryConsume(100))

        // Switch to unlimited -> immediate grant
        limiter.updateRate(0L)
        assertEquals(4096, limiter.tryConsume(4096))

        // Switch back to 200_000 B/s -> capped burst (40_000 B)
        limiter.updateRate(200_000L)
        assertEquals(40_000, limiter.tryConsume(100_000))
    }

    @Test
    fun outOfOrderClockNeverRewindsOrDoubleMintsTokens() {
        var fakeNowNs = 1_000_000_000L
        val rate = 37_500L // 300 Kbps
        val limiter = TokenBucketLimiter(
            rateBytesPerSec = rate,
            burstFactorMs = 100L,
            nanoClock = { fakeNowNs },
        )

        // Drain initial burst completely
        limiter.tryConsume(100_000)
        assertEquals(0, limiter.tryConsume(1))

        // Simulate 100ms elapsed with repeated stale/out-of-order clock reads interleaved
        var totalGranted = 0L
        for (i in 1..100) {
            val baseT = 1_000_000_000L + (i - 1) * 1_000_000L
            val freshT = 1_000_000_000L + i * 1_000_000L
            fakeNowNs = freshT
            totalGranted += limiter.tryConsume(10_000)
            // Interleave stale timestamps (simulating parallel sockets passing loop-start T0)
            fakeNowNs = baseT
            totalGranted += limiter.tryConsume(10_000)
            limiter.nanosUntilAvailable(1)
        }

        // In 100ms at 37_500 B/s, maximum legal tokens = 3_750 B (never double-minted!)
        assertTrue(
            "Expected <= 3750 B in 100ms, got $totalGranted B",
            totalGranted in 3_700L..3_750L,
        )
    }
}
