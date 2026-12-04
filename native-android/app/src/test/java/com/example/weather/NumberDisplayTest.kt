package com.example.weather

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class NumberDisplayTest {
    @After
    fun restoreDefaultDigitStyle() {
        NumberDisplay.usePersianDigits = true
    }

    @Test
    fun convertsLatinAndPersianDigitsAcrossWholeStrings() {
        NumberDisplay.usePersianDigits = true
        assertEquals("نسخه ۳.۷.۵ · ساعت ۲۱:۰۵", appDisplayText("نسخه 3.7.5 · ساعت 21:05"))
        assertEquals("دمای ۱۲ درجه", appDisplayText("دمای ۱۲ درجه"))

        NumberDisplay.usePersianDigits = false
        assertEquals("نسخه 3.7.5 · ساعت 21:05", appDisplayText("نسخه ۳.۷.۵ · ساعت ۲۱:۰۵"))
        assertEquals("دمای 12 درجه", appDisplayText("دمای ۱۲ درجه"))
    }

    @Test
    fun normalizesArabicIndicDigitsToo() {
        NumberDisplay.usePersianDigits = false
        assertEquals("الساعة 21:05", appDisplayText("الساعة ٢١:٠٥"))
        NumberDisplay.usePersianDigits = true
        assertEquals("الساعة ۲۱:۰۵", appDisplayText("الساعة ٢١:٠٥"))
    }
}
