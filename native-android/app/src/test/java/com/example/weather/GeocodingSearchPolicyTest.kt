package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class GeocodingSearchPolicyTest {
    @Test
    fun usesPreferredLanguageAndAtMostOneFallback() {
        assertEquals(listOf("fa", "en"), geocodingSearchLanguages("fa"))
        assertEquals(listOf("en", "fa"), geocodingSearchLanguages("en"))
        assertEquals(listOf("ar", "en"), geocodingSearchLanguages("ar"))
    }

    @Test
    fun soraniUsesPersianApiLanguageWithoutExtraRequests() {
        assertEquals(listOf("fa", "en"), geocodingSearchLanguages("ckb"))
    }
}
