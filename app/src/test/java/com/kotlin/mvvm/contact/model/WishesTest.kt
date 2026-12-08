package com.kotlin.mvvm.contact.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WishesTest {

    private fun contact(id: String, first: String = "Ada", last: String = "Lovelace") =
        Contact(id = id, firstName = first, lastName = last)

    @Test
    fun firstIndexIsStableAndInRange() {
        listOf("", "1", "phone:abc", "e3b0c442-98fc-1c14", "-").forEach { id ->
            val index = Wishes.firstIndex(contact(id))
            assertTrue("$id → $index", index in Wishes.templates.indices)
            assertEquals(index, Wishes.firstIndex(contact(id)))
        }
    }

    @Test
    fun differentPeopleDoNotAllGetTheSameFirstMessage() {
        val indices = (1..50).map { Wishes.firstIndex(contact("phone:$it")) }.toSet()
        assertTrue(indices.size > 1)
    }

    @Test
    fun nextCyclesThroughEveryTemplate() {
        var index = 0
        val seen = mutableSetOf<Int>()
        repeat(Wishes.templates.size) {
            seen += index
            index = Wishes.next(index)
        }
        assertEquals(Wishes.templates.indices.toSet(), seen)
        assertEquals(0, index)
    }

    @Test
    fun greetsByFirstNameOrFallsBackToLastName() {
        assertEquals("Ada", Wishes.greetingName(contact("1", " Ada ", "Lovelace")))
        assertEquals("Hopper", Wishes.greetingName(contact("1", "", "Hopper")))
    }
}
