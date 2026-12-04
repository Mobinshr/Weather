package com.example.weather

import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLanguageTest {
    @Test
    fun providesTranslationsForAllFourLanguages() {
        val source = "ظاهر و نمایش"
        assertEquals(source, AppLanguage.text(source, "fa"))
        assertEquals("Appearance & display", AppLanguage.text(source, "en"))
        assertEquals("المظهر والعرض", AppLanguage.text(source, "ar"))
        assertEquals("ڕووکار و پیشاندان", AppLanguage.text(source, "ckb"))
    }

    @Test
    fun selectsTheCorrectWritingDirection() {
        assertEquals(LayoutDirection.Ltr, AppLanguage.layoutDirection("en"))
        assertEquals(LayoutDirection.Rtl, AppLanguage.layoutDirection("fa"))
        assertEquals(LayoutDirection.Rtl, AppLanguage.layoutDirection("ckb"))
        assertEquals(LayoutDirection.Rtl, AppLanguage.layoutDirection("ar"))
    }

    @Test
    fun translatesWeatherConditionsAndDynamicPrefixes() {
        assertEquals("Clear sky", AppLanguage.weatherDescription(0, "en"))
        assertEquals("سماء صافية", AppLanguage.weatherDescription(0, "ar"))
        assertEquals("ئاسمانی ڕوون", AppLanguage.weatherDescription(0, "ckb"))

        val alert = AppLanguage.text("بارش پیش‌بینی‌شده · احتمال 50٪ تا ساعت 16:00", "en")
        assertTrue(alert.startsWith("Forecast rain"))
        assertTrue(alert.contains("50%"))
    }

    @Test
    fun resolvesAppLocaleForDayNamesAndGeocoding() {
        assertEquals("en", AppLanguage.locale("en").language)
        assertEquals("ar", AppLanguage.locale("ar").language)
        assertEquals("ckb", AppLanguage.locale("ckb").language)
        assertEquals("fa", AppLanguage.apiLanguage("ckb"))
        assertEquals("ar", AppLanguage.apiLanguage("ar"))
    }
}
