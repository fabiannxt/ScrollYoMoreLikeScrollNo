package io.github.fabiannxt.scrollno.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupTest {
    @Test
    fun freshInstallShowsAllOpen() {
        val items = setupItems(SetupState(false, false, false, false))
        assertEquals(listOf(SetupStep.ALLOW_RESTRICTED, SetupStep.ENABLE_SERVICE, SetupStep.BATTERY_UNRESTRICTED), items.map { it.step })
        assertTrue(items.none { it.done })
    }

    @Test
    fun enabledServiceImpliesRestrictedAllowed() {
        val items = setupItems(SetupState(true, null, false, false))
        assertTrue(items.first { it.step == SetupStep.ALLOW_RESTRICTED }.done)
        assertFalse(setupComplete(SetupState(true, null, false, false)))
        assertTrue(setupComplete(SetupState(true, null, true, false)))
    }

    @Test
    fun warnsWhenBothVariantsActive() {
        val s = SetupState(true, true, true, otherVariantActive = true)
        assertFalse(setupComplete(s))
        assertEquals(SetupStep.OTHER_VARIANT_ACTIVE, setupItems(s).last().step)
    }

    @Test
    fun otherVariantNames() {
        assertEquals("io.github.fabiannxt.scrollno.test", otherVariantPackage("io.github.fabiannxt.scrollno"))
        assertEquals("io.github.fabiannxt.scrollno", otherVariantPackage("io.github.fabiannxt.scrollno.test"))
    }
}
