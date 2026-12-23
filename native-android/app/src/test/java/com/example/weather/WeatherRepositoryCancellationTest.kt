package com.example.weather

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Test

class WeatherRepositoryCancellationTest {
    @Test
    fun fallsBackToCacheOnlyForOrdinaryFailures() = runBlocking {
        val result = loadWithCacheFallback("cached snapshot") {
            throw IllegalStateException("offline")
        }
        assertEquals("cached snapshot", result)
    }

    @Test
    fun propagatesCancellationInsteadOfReturningCachedWeather() = runBlocking {
        val cancellation = CancellationException("city changed")
        try {
            loadWithCacheFallback("cached snapshot") { throw cancellation }
            fail("Expected cancellation to propagate")
        } catch (actual: CancellationException) {
            assertSame(cancellation, actual)
        }
    }
}
