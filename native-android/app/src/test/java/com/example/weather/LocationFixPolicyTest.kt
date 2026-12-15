package com.example.weather

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationFixPolicyTest {
    @Test
    fun rejectsCachedFixEvenWhenItIsOnlySecondsOld() {
        val requestStarted = 20_000_000_000L
        assertFalse(
            isFreshLocationFix(
                locationElapsedRealtimeNanos = requestStarted - 2_000_000_000L,
                requestStartedElapsedRealtimeNanos = requestStarted,
                nowElapsedRealtimeNanos = requestStarted + 100_000_000L
            )
        )
    }

    @Test
    fun acceptsFreshFixAcquiredAfterTheRequest() {
        val requestStarted = 20_000_000_000L
        assertTrue(
            isFreshLocationFix(
                locationElapsedRealtimeNanos = requestStarted + 1_000_000_000L,
                requestStartedElapsedRealtimeNanos = requestStarted,
                nowElapsedRealtimeNanos = requestStarted + 3_000_000_000L
            )
        )
    }

    @Test
    fun rejectsFixThatAgedOutWhileWaitingForCallback() {
        val requestStarted = 20_000_000_000L
        assertFalse(
            isFreshLocationFix(
                locationElapsedRealtimeNanos = requestStarted + 1_000_000_000L,
                requestStartedElapsedRealtimeNanos = requestStarted,
                nowElapsedRealtimeNanos = requestStarted + LIVE_LOCATION_MAX_AGE_NANOS + 2_000_000_000L
            )
        )
    }

    @Test
    fun rejectsInvalidOrFutureTimestamps() {
        assertFalse(isFreshLocationFix(0L, 10L, 20L))
        assertFalse(isFreshLocationFix(30L, 10L, 20L))
    }
}
