package io.github.fabiannxt.scrollno.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class LimitsTest {
    private val berlin = ZoneId.of("Europe/Berlin")
    private fun at(h: Int, m: Int, day: Int = 16) =
        ZonedDateTime.of(2026, 12, day, h, m, 0, 0, berlin).toInstant().toEpochMilli()

    @Test
    fun dayChangesAtResetHour() {
        assertEquals("2026-12-15", dayKey(at(2, 30), berlin, 4))
        assertEquals("2026-12-16", dayKey(at(4, 0), berlin, 4))
        assertEquals("2026-12-16", dayKey(at(23, 59), berlin, 4))
        assertEquals("2026-12-16", dayKey(at(0, 0), berlin, 0))
    }

    @Test
    fun nextResetIsTodayOrTomorrow() {
        assertEquals(at(4, 0), nextResetAt(at(2, 0), berlin, 4))
        assertEquals(at(4, 0, day = 17), nextResetAt(at(4, 0), berlin, 4))
        assertEquals(at(4, 0, day = 17), nextResetAt(at(20, 0), berlin, 4))
    }

    @Test
    fun underLimitIsAllowed() {
        val s = Settings(instagram = AppRules(dailyLimitMinutes = 30))
        assertEquals(Access.Allowed, accessFor(TargetApp.INSTAGRAM, s, 29 * 60L, 0, 0))
    }

    @Test
    fun overLimitNeedsHurdleUnlessGranted() {
        val s = Settings(instagram = AppRules(dailyLimitMinutes = 30), hurdle = HurdleMode.WAIT)
        assertEquals(Access.NeedsHurdle(HurdleMode.WAIT), accessFor(TargetApp.INSTAGRAM, s, 30 * 60L, 0, 1_000))
        assertEquals(Access.Allowed, accessFor(TargetApp.INSTAGRAM, s, 30 * 60L, 2_000, 1_000))
        assertEquals(Access.NeedsHurdle(HurdleMode.WAIT), accessFor(TargetApp.INSTAGRAM, s, 30 * 60L, 1_000, 1_000))
    }

    @Test
    fun lockModeIgnoresGrants() {
        val s = Settings(hurdle = HurdleMode.LOCK)
        assertEquals(Access.LockedForToday, accessFor(TargetApp.INSTAGRAM, s, 99_999L, Long.MAX_VALUE, 0))
    }

    @Test
    fun disabledLimitAlwaysAllowed() {
        val s = Settings(youtube = AppRules(limitEnabled = false))
        assertEquals(Access.Allowed, accessFor(TargetApp.YOUTUBE, s, 99_999L, 0, 0))
    }

    @Test
    fun sentenceComparison() {
        assertTrue(sentenceMatches("Ich will  das.", " Ich will das. "))
        assertFalse(sentenceMatches("Ich will das.", "ich will das."))
        assertTrue(looksPasted("Ich", "Ich will das jetzt wirklich so machen."))
        assertFalse(looksPasted("Ich", "Ich w"))
        // Wortvorschlag der Tastatur setzt ein ganzes Wort ein – das ist kein Einfügen
        assertFalse(looksPasted("Ich ", "Ich entscheide "))
    }

    @Test
    fun settingsRoundTrip() {
        val s = Settings(
            instagram = AppRules(blockShortVideos = false, limitEnabled = true, dailyLimitMinutes = 20),
            youtube = AppRules(blockShortVideos = true, limitEnabled = false, dailyLimitMinutes = 60),
            hurdle = HurdleMode.SENTENCE,
            waitSeconds = 300,
            grantMinutes = 10,
            sentence = "Ein Satz mit Umlauten: äöü ß = ok",
            resetHour = 5,
            lockRules = true,
            instagramFollowingFeed = false,
        )
        assertEquals(s, SettingsCodec.decode(SettingsCodec.encode(s)))
    }

    @Test
    fun rulesLockCanBeSwitchedOff() {
        val grace = 15 * 60_000L
        val first = 1_000_000L
        val later = first + grace + 1
        // Sperre an, Einrichtung vorbei, nicht entsperrt → gesperrt
        assertFalse(rulesEditable(true, first, 0, later, grace))
        // Sperre aus → immer frei
        assertTrue(rulesEditable(false, first, 0, later, grace))
        // Einrichtung läuft noch bzw. Dienst nie gelaufen → frei
        assertTrue(rulesEditable(true, first, 0, first + 60_000, grace))
        assertTrue(rulesEditable(true, 0, 0, later, grace))
        // gerade entsperrt → frei
        assertTrue(rulesEditable(true, first, later + 1, later, grace))
    }

    @Test
    fun lockIsOffByDefaultAndFollowingFeedOn() {
        val s = SettingsCodec.decode("format=scrollno-settings-1")!!
        assertFalse(s.lockRules)
        assertTrue(s.instagramFollowingFeed)
        assertFalse(Settings().lockRules)
    }

    @Test
    fun brokenBackupIsRejectedOrSanitized() {
        assertNull(SettingsCodec.decode("hallo welt"))
        val s = SettingsCodec.decode("format=scrollno-settings-1\nwaitSeconds=5\nhurdle=QUATSCH\nresetHour=99")!!
        assertEquals(Settings.WAIT_MIN, s.waitSeconds)
        assertEquals(HurdleMode.WAIT, s.hurdle)
        assertEquals(23, s.resetHour)
    }
}
