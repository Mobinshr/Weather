package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TopStatusIndicatorTest {
    @Test
    fun freshOnlineDataUsesGreenStateWithinConfiguredAgeWindow() {
        val mode = resolveTopStatusIndicatorMode(
            updateAvailable = false,
            networkAvailable = true,
            fetchedAtMs = 1_000_000L,
            nowMs = 1_300_000L,
            maxAgeMs = 300_000L
        )

        assertEquals(TopStatusIndicatorMode.DATA_CURRENT, mode)
    }

    @Test
    fun staleStateIsUsedForOfflineMissingOrExpiredData() {
        val offline = resolveTopStatusIndicatorMode(
            updateAvailable = false,
            networkAvailable = false,
            fetchedAtMs = 1_000_000L,
            nowMs = 1_010_000L,
            maxAgeMs = 300_000L
        )
        val missing = resolveTopStatusIndicatorMode(
            updateAvailable = false,
            networkAvailable = true,
            fetchedAtMs = 0L,
            nowMs = 1_010_000L,
            maxAgeMs = 300_000L
        )
        val expired = resolveTopStatusIndicatorMode(
            updateAvailable = false,
            networkAvailable = true,
            fetchedAtMs = 1_000_000L,
            nowMs = 1_300_001L,
            maxAgeMs = 300_000L
        )

        assertEquals(TopStatusIndicatorMode.DATA_STALE, offline)
        assertEquals(TopStatusIndicatorMode.DATA_STALE, missing)
        assertEquals(TopStatusIndicatorMode.DATA_STALE, expired)
    }

    @Test
    fun availableAppUpdateTakesPriorityAndUsesYellowState() {
        val mode = resolveTopStatusIndicatorMode(
            updateAvailable = true,
            networkAvailable = false,
            fetchedAtMs = 0L,
            nowMs = 1_010_000L,
            maxAgeMs = 300_000L
        )

        assertEquals(TopStatusIndicatorMode.UPDATE_AVAILABLE, mode)
    }

    @Test
    fun indicatorIsVisibleForLessThanTwoMinutes() {
        assertTrue(isTopStatusIndicatorVisible(119_999L, 0L))
        assertFalse(isTopStatusIndicatorVisible(120_000L, 0L))
        assertFalse(isTopStatusIndicatorVisible(121_000L, 1_000L))
        assertFalse(isTopStatusIndicatorVisible(10L, 20L))
    }
    @Test
    fun cityManagementStatusUsesTheSameRealDataFreshnessRule() {
        assertTrue(isWeatherDataCurrent(
            networkAvailable = true,
            fetchedAtMs = 1_000_000L,
            nowMs = 1_300_000L,
            maxAgeMs = 300_000L
        ))
        assertFalse(isWeatherDataCurrent(
            networkAvailable = true,
            fetchedAtMs = 1_000_000L,
            nowMs = 1_300_001L,
            maxAgeMs = 300_000L
        ))
        assertFalse(isWeatherDataCurrent(
            networkAvailable = false,
            fetchedAtMs = 1_000_000L,
            nowMs = 1_010_000L,
            maxAgeMs = 300_000L
        ))
    }

}
