package com.kotlin.mvvm.contact.model

import androidx.annotation.StringRes
import com.kotlin.mvvm.contact.R

data class Contact(
    val id: String,
    val firstName: String,
    val lastName: String,
    val email: String? = null,
    val phone: String? = null,
    val birthday: Birthday? = null,
    val notes: String? = null,
    val circle: Circle? = null,
    /** How often the user wants to be in touch with this person; null means no reminder. */
    val keepInTouchDays: Int? = null,
    /** When that reminder was turned on: the count starts here until they are first contacted. */
    val keepInTouchFrom: Long? = null,
    /** The last time the user called, messaged or marked this person as contacted. */
    val lastContactedAt: Long? = null,
    /** Set for a temporary contact: it is deleted at this time unless the user keeps it. */
    val expiresAt: Long? = null
)

/** The one group a person is in, used to filter the list. */
enum class Circle(@param:StringRes val label: Int) {
    FAMILY(R.string.circle_family),
    FRIENDS(R.string.circle_friends),
    WORK(R.string.circle_work),
    OTHER(R.string.circle_other);

    companion object {
        fun fromStorage(name: String?): Circle? = entries.firstOrNull { it.name == name }
    }
}

/** The keep-in-touch intervals offered in the editor. Stored as a number of days. */
enum class KeepInTouch(val days: Int, @param:StringRes val label: Int) {
    WEEKLY(7, R.string.keep_in_touch_weekly),
    FORTNIGHTLY(14, R.string.keep_in_touch_fortnightly),
    MONTHLY(30, R.string.keep_in_touch_monthly),
    QUARTERLY(90, R.string.keep_in_touch_quarterly),
    TWICE_A_YEAR(182, R.string.keep_in_touch_twice_a_year),
    YEARLY(365, R.string.keep_in_touch_yearly);

    companion object {
        fun ofDays(days: Int?): KeepInTouch? = entries.firstOrNull { it.days == days }
    }
}
