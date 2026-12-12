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

class MascotMoodTest {
    @Test
    fun happyNearTarget() {
        assertEquals(com.kianabites.app.ui.mascot.MascotMood.Happy, Mascot.moodForCalories(2000.0, 2000.0))
    }

    @Test
    fun sadWhenWellOver() {
        assertEquals(com.kianabites.app.ui.mascot.MascotMood.Sad, Mascot.moodForCalories(2600.0, 2000.0))
    }

    @Test
    fun thumbsUpOtherwise() {
        assertEquals(com.kianabites.app.ui.mascot.MascotMood.ThumbsUp, Mascot.moodForCalories(1200.0, 2000.0))
        assertEquals(com.kianabites.app.ui.mascot.MascotMood.ThumbsUp, Mascot.moodForCalories(500.0, 0.0))
    }
}

class MascotHourTest {
    @Test
    fun sleepyLateAtNight() {
        assertEquals(com.kianabites.app.ui.mascot.MascotMood.Sleepy, Mascot.moodForHour(23))
        assertEquals(com.kianabites.app.ui.mascot.MascotMood.Sleepy, Mascot.moodForHour(3))
    }

    @Test
    fun daytimeMoodOtherwise() {
        assertEquals(com.kianabites.app.ui.mascot.MascotMood.ThumbsUp, Mascot.moodForHour(12))
        assertEquals(com.kianabites.app.ui.mascot.MascotMood.FiredUp, Mascot.moodForHour(5, com.kianabites.app.ui.mascot.MascotMood.FiredUp))
    }
}
