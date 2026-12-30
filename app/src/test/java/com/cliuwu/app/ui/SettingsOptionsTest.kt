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

    @Test
    fun subtitlePreviewPositionMovesDownwardAsMpvPositionIncreases() {
        val top = SettingsOptions.subtitlePreviewTopInsetDp(10)
        val middle = SettingsOptions.subtitlePreviewTopInsetDp(55)
        val bottom = SettingsOptions.subtitlePreviewTopInsetDp(100)

        assertEquals(0f, top, 0.001f)
        assertEquals(50f, middle, 0.001f)
        assertEquals(100f, bottom, 0.001f)
        assertTrue(top < middle && middle < bottom)
        assertEquals(bottom, SettingsOptions.subtitlePreviewTopInsetDp(150), 0.001f)
        assertEquals(top, SettingsOptions.subtitlePreviewTopInsetDp(0), 0.001f)
    }
}

class SettingsStyleOptionsTest {
    @org.junit.Test
    fun stylePresetsProvideSafeKnownChoices() {
        org.junit.Assert.assertTrue(SettingsOptions.subtitleFonts.any { it.value == "sans-serif" })
        org.junit.Assert.assertTrue(SettingsOptions.subtitleFonts.any { it.value == "serif" })
        org.junit.Assert.assertTrue(SettingsOptions.subtitleFonts.any { it.value == "monospace" })
        org.junit.Assert.assertTrue(SettingsOptions.subtitleColors.any { it.value == "#FFFFFF" })
        org.junit.Assert.assertTrue(SettingsOptions.subtitleColors.all { Regex("^#[0-9A-F]{6}$").matches(it.value) })
    }
}
