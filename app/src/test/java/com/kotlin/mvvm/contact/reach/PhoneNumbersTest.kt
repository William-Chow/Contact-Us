package com.kotlin.mvvm.contact.reach

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// Robolectric for Android's own phone number library.
@RunWith(RobolectricTestRunner::class)
class PhoneNumbersTest {

    @Test
    fun localNumbersGetTheDefaultCountryCode() {
        assertEquals("60123456789", PhoneNumbers.internationalDigits("012-345 6789", "MY"))
        assertEquals("919876543210", PhoneNumbers.internationalDigits("098765 43210", "IN"))
        assertEquals("5511987654321", PhoneNumbers.internationalDigits("(11) 98765-4321", "BR"))
    }

    @Test
    fun internationalNumbersKeepTheirOwnCountry() {
        assertEquals("60123456789", PhoneNumbers.internationalDigits("+60 12-345 6789", "US"))
        assertEquals("2348031234567", PhoneNumbers.internationalDigits("00234 803 123 4567", "MY"))
    }

    @Test
    fun refusesWhatCannotBeAFullNumber() {
        assertNull(PhoneNumbers.internationalDigits("", "MY"))
        assertNull(PhoneNumbers.internationalDigits("+12", "MY"))
        assertNull(PhoneNumbers.internationalDigits("hello", "MY"))
    }
}
