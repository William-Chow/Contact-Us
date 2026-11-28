package com.kotlin.mvvm.contact.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.kotlin.mvvm.contact.model.Birthday
import com.kotlin.mvvm.contact.model.Circle
import com.kotlin.mvvm.contact.model.Contact

/**
 * One row per person. The columns after phone arrived in v3 (6.0) and are all nullable, so the
 * 2 → 3 migration only adds columns and every existing contact keeps its details.
 */
@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey
    val id: String,
    val firstName: String,
    val lastName: String,
    val email: String?,
    val phone: String?,
    /** [Birthday.toStorage] text: 1990-03-14 or --03-14. */
    val birthday: String? = null,
    val notes: String? = null,
    /** A [Circle] name. */
    val circle: String? = null,
    val keepInTouchDays: Int? = null,
    val keepInTouchFrom: Long? = null,
    val lastContactedAt: Long? = null,
    val expiresAt: Long? = null
) {
    fun toContact(): Contact = Contact(
        id = id,
        firstName = firstName,
        lastName = lastName,
        email = email,
        phone = phone,
        birthday = Birthday.parse(birthday),
        notes = notes,
        circle = Circle.fromStorage(circle),
        keepInTouchDays = keepInTouchDays,
        keepInTouchFrom = keepInTouchFrom,
        lastContactedAt = lastContactedAt,
        expiresAt = expiresAt
    )

    companion object {
        fun from(contact: Contact): ContactEntity = ContactEntity(
            id = contact.id,
            firstName = contact.firstName,
            lastName = contact.lastName,
            email = contact.email,
            phone = contact.phone,
            birthday = contact.birthday?.toStorage(),
            notes = contact.notes,
            circle = contact.circle?.name,
            keepInTouchDays = contact.keepInTouchDays,
            keepInTouchFrom = contact.keepInTouchFrom,
            lastContactedAt = contact.lastContactedAt,
            expiresAt = contact.expiresAt
        )
    }
}
