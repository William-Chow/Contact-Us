package com.kotlin.mvvm.contact.reach

import androidx.annotation.StringRes
import com.kotlin.mvvm.contact.R

/**
 * The looks a birthday card can have. The first six are the free colours 6.2 picked from the
 * message template; the premium ones have their own artwork and fonts and unlock for a day after
 * a rewarded ad.
 */
enum class CardDesign(val premium: Boolean, @StringRes val label: Int) {
    ORANGE(false, R.string.card_design_orange),
    ROSE(false, R.string.card_design_rose),
    VIOLET(false, R.string.card_design_violet),
    TEAL(false, R.string.card_design_teal),
    BLUE(false, R.string.card_design_blue),
    AMBER(false, R.string.card_design_amber),
    GOLD(true, R.string.card_design_gold),
    BALLOONS(true, R.string.card_design_balloons),
    STARRY_NIGHT(true, R.string.card_design_night),
    BLOSSOM(true, R.string.card_design_blossom),
    NEON(true, R.string.card_design_neon),
    PARTY(true, R.string.card_design_party);

    companion object {
        val free: List<CardDesign> = entries.filter { !it.premium }
        val premiumDesigns: List<CardDesign> = entries.filter { it.premium }

        /** The free design for message template [index], so "Another message" still recolours the card. */
        fun forTemplate(index: Int): CardDesign = free[Math.floorMod(index, free.size)]

        fun byName(name: String?): CardDesign? = entries.firstOrNull { it.name == name }
    }
}
