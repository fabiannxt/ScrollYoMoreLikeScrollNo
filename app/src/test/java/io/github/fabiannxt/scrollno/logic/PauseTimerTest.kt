package io.github.fabiannxt.scrollno.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PauseTimerTest {
    private fun PauseTimer.run(seconds: Int, inApp: Boolean = true, enabled: Boolean = true, every: Int = 300): Boolean {
        var last = false
        repeat(seconds) { last = onSecond(inApp, enabled, every) }
        return last
    }

    @Test
    fun pauseAfterFiveMinutesInInstagram() {
        val t = PauseTimer()
        assertFalse(t.run(299))
        assertTrue(t.run(1))
    }

    @Test
    fun timeOutsideInstagramDoesNotCount() {
        val t = PauseTimer()
        t.run(200)
        assertFalse(t.run(1_000, inApp = false))
        assertFalse(t.run(99))
        assertTrue(t.run(1))
    }

    @Test
    fun leavingDuringPauseKeepsItDue() {
        val t = PauseTimer()
        t.run(300)
        assertFalse(t.run(30, inApp = false)) // weg aus Instagram: Pause nicht zu sehen …
        assertTrue(t.due) // … aber weiter fällig
        assertTrue(t.run(1)) // zurück → Pause wieder da
    }

    @Test
    fun completedStartsOver() {
        val t = PauseTimer()
        t.run(300)
        t.completed()
        assertFalse(t.run(299))
        assertTrue(t.run(1))
    }

    @Test
    fun disabledNeverPauses() {
        val t = PauseTimer()
        assertFalse(t.run(10_000, enabled = false))
        assertFalse(t.due)
    }

    @Test
    fun pauseSettingsRoundTripAndLimits() {
        val s = Settings(instagramPause = false, pauseEveryMinutes = 12, pauseSeconds = 30, pauseText = "Wirklich?")
        assertEquals(s, SettingsCodec.decode(SettingsCodec.encode(s)))
        val d = Settings()
        assertTrue(d.instagramPause)
        assertEquals(5, d.pauseEveryMinutes)
        assertEquals(10, d.pauseSeconds)
        assertEquals("Muss das sein?", d.pauseText)
        val wild = Settings(pauseEveryMinutes = 0, pauseSeconds = 999, pauseText = "  ").sanitized()
        assertEquals(Settings.PAUSE_EVERY_MIN, wild.pauseEveryMinutes)
        assertEquals(Settings.PAUSE_SECONDS_MAX, wild.pauseSeconds)
        assertEquals(Settings.DEFAULT_PAUSE_TEXT, wild.pauseText)
    }
}
