package com.kianabites.app

import com.kianabites.app.ui.mascot.Mascot
import org.junit.Assert.assertEquals
import org.junit.Test

class MascotTest {
    @Test
    fun greetingUsesEmailName() {
        assertEquals("Hi lance! Ready to reach for the moon today?", Mascot.greeting("lance@example.com"))
    }

    @Test
    fun greetingFallsBackWithoutEmail() {
        assertEquals("Hi there! Ready to reach for the moon today?", Mascot.greeting(null))
    }
}
