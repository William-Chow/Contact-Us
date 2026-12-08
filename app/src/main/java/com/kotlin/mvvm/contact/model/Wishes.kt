package com.kotlin.mvvm.contact.model

import com.kotlin.mvvm.contact.R

/**
 * Ready-made birthday messages. A reminder is most useful when acting on it takes one tap, and on
 * the day most people send a short message rather than call. Each template takes the person's
 * name as %1$s and is written per language, not translated word for word.
 */
object Wishes {

    val templates: List<Int> = listOf(
        R.string.wish_1,
        R.string.wish_2,
        R.string.wish_3,
        R.string.wish_4,
        R.string.wish_5,
        R.string.wish_6
    )

    /**
     * The template offered first for [contact]. Stable per person, so the notification and the
     * dialog agree, and spread across people, so friends in one group chat don't all get the
     * same words from the user on the same day.
     */
    fun firstIndex(contact: Contact): Int = Math.floorMod(contact.id.hashCode(), templates.size)

    fun next(index: Int): Int = (index + 1) % templates.size

    /** The name to greet: the first name, or the last name when that is all there is. */
    fun greetingName(contact: Contact): String =
        contact.firstName.trim().ifEmpty { contact.lastName.trim() }
}
