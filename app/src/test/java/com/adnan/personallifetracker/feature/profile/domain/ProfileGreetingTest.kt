package com.adnan.personallifetracker.feature.profile.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileGreetingTest {

    @Test
    fun profile_name_configuration_status_detects_first_launch_vs_existing_name() {
        assertFalse(UserProfile(null).hasConfiguredName)
        assertFalse(UserProfile("   ").hasConfiguredName)
        assertTrue(UserProfile("Adnan").hasConfiguredName)
    }

    @Test
    fun greeting_formatter_covers_all_local_time_periods() {
        assertEquals("Good morning, Adnan!", GreetingFormatter.formatGreeting(5, "Adnan"))
        assertEquals("Good morning, Adnan!", GreetingFormatter.formatGreeting(11, "  Adnan  "))
        assertEquals("Good afternoon, Adnan!", GreetingFormatter.formatGreeting(12, "Adnan"))
        assertEquals("Good afternoon, Adnan!", GreetingFormatter.formatGreeting(16, "Adnan"))
        assertEquals("Good evening, Adnan!", GreetingFormatter.formatGreeting(17, "Adnan"))
        assertEquals("Good evening, Adnan!", GreetingFormatter.formatGreeting(20, "Adnan"))
        assertEquals("Good night, Adnan!", GreetingFormatter.formatGreeting(21, "Adnan"))
        assertEquals("Good night, Adnan!", GreetingFormatter.formatGreeting(2, "Adnan"))
    }

    @Test
    fun greeting_formatter_handles_missing_name_gracefully() {
        assertEquals("Good morning!", GreetingFormatter.formatGreeting(8, null))
        assertEquals("Good night!", GreetingFormatter.formatGreeting(23, " "))
    }
}
