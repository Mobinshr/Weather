package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ManagedCityListTest {
    private fun city(name: String, latitude: Double, longitude: Double = 45.0) =
        CityPlace(name, "Region", "Country", latitude, longitude)

    @Test
    fun doesNotEvictAnySavedCityWhenActiveGpsCityIsSelectedAtCapacity() {
        val saved = (0 until 12).map { index -> city("Saved $index", 30.0 + index) }
        val activeGpsCity = city("GPS city", 55.0)

        val result = reconcileManagedCities(saved, activeGpsCity)

        assertEquals(saved.map { it.cacheKey }, result.map { it.cacheKey })
        assertFalse(result.any { it.cacheKey == activeGpsCity.cacheKey })
    }

    @Test
    fun addsActiveCityWhenThereIsRoom() {
        val saved = (0 until 11).map { index -> city("Saved $index", 30.0 + index) }
        val active = city("GPS city", 55.0)

        val result = reconcileManagedCities(saved, active)

        assertEquals(12, result.size)
        assertEquals(active.cacheKey, result.first().cacheKey)
    }

    @Test
    fun doesNotDuplicateAnActiveCityAlreadyInTheSavedList() {
        val active = city("Current", 42.0)
        val saved = listOf(active, city("Other", 43.0), active)

        val result = reconcileManagedCities(saved, active)

        assertEquals(2, result.size)
        assertEquals(active.cacheKey, result.first().cacheKey)
    }
}
