package com.kotlin.mvvm.contact.analytics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EventsTest {

    private val snakeCase = Regex("^[a-z][a-z0-9_]{0,39}$")

    @Test
    fun eventNamesFollowAnalyticsRules() {
        // A short list on purpose (Analytics allows 500): each one answers a question we act on.
        assertTrue("at most 12 custom events", Events.all.size <= 12)
        assertTrue("names are unique", Events.all.toSet().size == Events.all.size)
        Events.all.forEach { name ->
            assertTrue("$name is snake_case, 40 chars max", snakeCase.matches(name))
            assertTrue("$name avoids reserved prefixes", listOf("firebase_", "google_", "ga_").none { name.startsWith(it) })
        }
    }

    @Test
    fun parameterNamesAreSnakeCase() {
        Events.allParams.forEach { assertTrue(it, snakeCase.matches(it)) }
        assertEquals("names are unique", Events.allParams.size, Events.allParams.toSet().size)
    }

    @Test
    fun countsAreSentAsRangesOnly() {
        assertEquals("0", Events.bucket(0))
        assertEquals("0", Events.bucket(-3))
        assertEquals("1-9", Events.bucket(1))
        assertEquals("1-9", Events.bucket(9))
        assertEquals("10-49", Events.bucket(10))
        assertEquals("50-199", Events.bucket(199))
        assertEquals("200+", Events.bucket(200))
        assertEquals("200+", Events.bucket(5000))
    }
}
