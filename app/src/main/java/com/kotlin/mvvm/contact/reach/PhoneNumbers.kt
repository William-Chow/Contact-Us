package com.kotlin.mvvm.contact.reach

import android.content.Context
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import java.util.Locale

/**
 * Turns what people type or have saved ("012-345 6789", "+60 12 345 6789", "0060123456789") into
 * the international digits WhatsApp links need. Android's own number library does the work, so
 * no country table ships with the app.
 */
object PhoneNumbers {

    // E.164 numbers are at most 15 digits; anything under 7 can't be a full international number.
    private val INTERNATIONAL_DIGITS = 7..15

    /**
     * The number as international digits without the plus ("60123456789"), or null when it can't
     * be worked out: a local number for [defaultCountryIso] is read as one, anything else needs
     * its country code.
     */
    fun internationalDigits(number: String, defaultCountryIso: String): String? {
        val trimmed = number.trim()
        if (trimmed.isEmpty()) return null
        val digitsOnly = trimmed.filter { it.isDigit() }
        if (trimmed.startsWith("+") || trimmed.startsWith("00")) {
            val digits = if (trimmed.startsWith("+")) digitsOnly else digitsOnly.removePrefix("00")
            return digits.takeIf { it.length in INTERNATIONAL_DIGITS }
        }
        val e164 = try {
            PhoneNumberUtils.formatNumberToE164(trimmed, defaultCountryIso.uppercase(Locale.ROOT))
        } catch (e: RuntimeException) {
            null
        }
        return e164?.removePrefix("+")?.takeIf { it.length in INTERNATIONAL_DIGITS }
    }

    /** "+60 12-345 6789" for showing the number back to the user before opening the chat. */
    fun display(digits: String, defaultCountryIso: String): String =
        PhoneNumberUtils.formatNumber("+$digits", defaultCountryIso.uppercase(Locale.ROOT)) ?: "+$digits"

    /**
     * The country local numbers belong to: the SIM's, then the network's, then the phone's
     * language region. Upper-case ISO code such as "MY"; empty if none is known.
     */
    fun defaultCountryIso(context: Context): String {
        val telephony = context.getSystemService(TelephonyManager::class.java)
        return listOfNotNull(
            telephony?.simCountryIso,
            telephony?.networkCountryIso,
            Locale.getDefault().country
        ).firstOrNull { it.length == 2 }?.uppercase(Locale.ROOT).orEmpty()
    }

    /** "Malaysia" for "MY", in the phone's language. */
    fun countryName(iso: String): String =
        if (iso.isEmpty()) "" else Locale("", iso).displayCountry
}
