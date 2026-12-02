package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class KnownCitySearchTest {
    @Test
    fun resolvesOshnaviehInPersianWithoutNetwork() {
        val city = KnownCitySearch.findExact("اشنویه")

        assertNotNull(city)
        assertEquals("اشنویه", city!!.name)
        assertEquals("آذربایجان غربی", city.region)
        assertEquals("ایران", city.country)
        assertEquals(37.0397, city.latitude, 0.0001)
        assertEquals(45.0983, city.longitude, 0.0001)
    }

    @Test
    fun acceptsArabicPersianAndLatinSpellingVariants() {
        listOf(
            "اشنویه",
            "اشنويە",
            "اوشنویه",
            "Oshnavieh",
            "Oshnaviyeh",
            "Oshnavīyeh",
            "Oshnavīeh",
            "Shino",
            "Şino",
            "شنۆ",
            "شینو"
        ).forEach { spelling ->
            assertNotNull("Expected alias to resolve: $spelling", KnownCitySearch.findExact(spelling))
        }
    }

    @Test
    fun offersOshnaviehForPartialQueries() {
        assertEquals("اشنویه", KnownCitySearch.find("اشن")?.name)
        assertEquals("اشنویه", KnownCitySearch.find("Osh")?.name)
    }

    @Test
    fun doesNotMatchUnrelatedCityNames() {
        assertNull(KnownCitySearch.findExact("مهاباد"))
        assertNull(KnownCitySearch.find("xyz-not-a-city"))
    }
}
