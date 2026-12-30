package com.cliuwu.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsOptionsTest {
    @Test
    fun subtitleLanguageOptionsAreUniqueAndContainDefaults() {
        val codes = SettingsOptions.subtitleLanguages.map { it.code }

        assertEquals(codes.size, codes.toSet().size)
        assertTrue("vie" in codes)
        assertTrue("eng" in codes)
    }

    @Test
    fun labelForMatchesCaseInsensitivelyAndFallsBackToCode() {
        assertEquals("Tiếng Việt", SettingsOptions.labelFor("vie"))
        assertEquals("English", SettingsOptions.labelFor("ENG"))
        assertEquals("custom", SettingsOptions.labelFor(" custom "))
    }
}
