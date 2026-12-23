package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsNumberLabelTest {
    @Test
    fun numberStyleOptionsKeepTheirOwnDigitsForBothSelections() {
        val previous = NumberDisplay.usePersianDigits
        try {
            NumberDisplay.usePersianDigits = true
            assertEquals("فارسی ۱۲۳", formatSettingsOptionLabel("فارسی ۱۲۳", preserveDigits = true))
            assertEquals("لاتین 123", formatSettingsOptionLabel("لاتین 123", preserveDigits = true))

            NumberDisplay.usePersianDigits = false
            assertEquals("فارسی ۱۲۳", formatSettingsOptionLabel("فارسی ۱۲۳", preserveDigits = true))
            assertEquals("لاتین 123", formatSettingsOptionLabel("لاتین 123", preserveDigits = true))
        } finally {
            NumberDisplay.usePersianDigits = previous
        }
    }

    @Test
    fun otherSettingsLabelsStillFollowTheSelectedDigitPreference() {
        val previous = NumberDisplay.usePersianDigits
        try {
            NumberDisplay.usePersianDigits = true
            assertEquals("۵ دقیقه", formatSettingsOptionLabel("5 دقیقه", preserveDigits = false))

            NumberDisplay.usePersianDigits = false
            assertEquals("5 دقیقه", formatSettingsOptionLabel("5 دقیقه", preserveDigits = false))
        } finally {
            NumberDisplay.usePersianDigits = previous
        }
    }
}
