package com.cliuwu.app.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsPreferencesInstrumentedTest {
    @Test
    fun settingsTogglesAndStyleAdjustmentsPersistAtomically() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferences = AppPreferences(context)
        val originalAutoPlay = preferences.autoPlayNext.first()
        val originalStyle = preferences.subtitleStyle.first()

        try {
            preferences.setAutoPlayNext(false)
            assertFalse(preferences.autoPlayNext.first())
            coroutineScope {
                repeat(10) {
                    launch(Dispatchers.Default) { preferences.toggleAutoPlayNext() }
                }
            }
            assertFalse(preferences.autoPlayNext.first())
            preferences.toggleAutoPlayNext()
            assertTrue(preferences.autoPlayNext.first())

            preferences.setSubtitleFontSize(50)
            coroutineScope {
                repeat(10) {
                    launch(Dispatchers.Default) { preferences.adjustSubtitleFontSize(5) }
                }
            }
            assertEquals(80, preferences.subtitleStyle.first().fontSize)
            preferences.setSubtitleFontSize(35)
            coroutineScope {
                repeat(10) {
                    launch(Dispatchers.Default) { preferences.adjustSubtitleFontSize(-5) }
                }
            }
            assertEquals(30, preferences.subtitleStyle.first().fontSize)

            preferences.setSubtitleOutlineSize(7.5)
            preferences.adjustSubtitleOutlineSize(1.0)
            assertEquals(8.0, preferences.subtitleStyle.first().outlineSize, 0.001)
            preferences.setSubtitleOutlineSize(0.5)
            preferences.adjustSubtitleOutlineSize(-1.0)
            assertEquals(0.0, preferences.subtitleStyle.first().outlineSize, 0.001)

            preferences.setSubtitlePosition(95)
            preferences.adjustSubtitlePosition(10)
            assertEquals(100, preferences.subtitleStyle.first().position)
            preferences.setSubtitlePosition(15)
            preferences.adjustSubtitlePosition(-10)
            assertEquals(10, preferences.subtitleStyle.first().position)

            preferences.setSubtitleBold(false)
            coroutineScope {
                repeat(7) {
                    launch(Dispatchers.Default) { preferences.toggleSubtitleBold() }
                }
            }
            assertTrue(preferences.subtitleStyle.first().bold)
            preferences.setSubtitleItalic(false)
            preferences.toggleSubtitleItalic()
            assertTrue(preferences.subtitleStyle.first().italic)

            preferences.setSubtitleFont("invalid-font")
            preferences.setSubtitleColor("not-a-color")
            val normalized = preferences.subtitleStyle.first()
            assertEquals("sans-serif", normalized.fontFamily)
            assertEquals("#FFFFFF", normalized.color)
        } finally {
            preferences.setAutoPlayNext(originalAutoPlay)
            preferences.setSubtitleFontSize(originalStyle.fontSize)
            preferences.setSubtitleFont(originalStyle.fontFamily)
            preferences.setSubtitleColor(originalStyle.color)
            preferences.setSubtitleOutlineSize(originalStyle.outlineSize)
            preferences.setSubtitlePosition(originalStyle.position)
            preferences.setSubtitleBold(originalStyle.bold)
            preferences.setSubtitleItalic(originalStyle.italic)
        }
    }
}
