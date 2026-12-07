package com.example.weather

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeatherApiJsonParsingTest {
    @Test
    fun finiteDoubleAtRejectsMissingNullAndMalformedValues() {
        val values = JSONArray().put(12.5).put(0).put(JSONObject.NULL).put("not-a-number")
        assertEquals(12.5, values.finiteDoubleAt(0)!!, 0.0)
        assertEquals(0.0, values.finiteDoubleAt(1)!!, 0.0)
        assertNull(values.finiteDoubleAt(2))
        assertNull(values.finiteDoubleAt(3))
        assertNull(values.finiteDoubleAt(4))
        assertNull(values.finiteDoubleAt(-1))
    }

    @Test
    fun finiteDoubleAtRejectsNonFiniteValues() {
        val values = JSONArray().put(Double.NaN).put(Double.POSITIVE_INFINITY)
        assertNull(values.finiteDoubleAt(0))
        assertNull(values.finiteDoubleAt(1))
    }
}
