package com.kotlin.mvvm.contact.analytics

import org.junit.Assert.assertTrue
import org.junit.Test

class EventsTest {

    private val snakeCase = Regex("^[a-z][a-z0-9_]{0,39}$")

    @Test
    fun eventNamesFollowAnalyticsRules() {
        assertTrue("at most 8 custom events", Events.all.size <= 8)
        assertTrue("names are unique", Events.all.toSet().size == Events.all.size)
        Events.all.forEach { name ->
            assertTrue("$name is snake_case, 40 chars max", snakeCase.matches(name))
            assertTrue("$name avoids reserved prefixes", listOf("firebase_", "google_", "ga_").none { name.startsWith(it) })
        }
    }

    @Test
    fun parameterNamesAreSnakeCase() {
        listOf(Events.P_GRANTED, Events.P_METHOD, Events.P_DESIGN, Events.P_VIA, Events.P_WIDGET).forEach {
            assertTrue(it, snakeCase.matches(it))
        }
    }
}
