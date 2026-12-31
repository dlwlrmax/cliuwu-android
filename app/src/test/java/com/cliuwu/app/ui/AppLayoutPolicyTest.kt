package com.cliuwu.app.ui

import android.content.pm.ActivityInfo
import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLayoutPolicyTest {
    @Test
    fun phonePortraitUsesBottomBar() {
        assertEquals(NavigationLayout.BOTTOM_BAR, navigationLayout(isTelevision = false, screenWidthDp = 411))
    }

    @Test
    fun televisionAlwaysUsesNavigationRail() {
        assertEquals(NavigationLayout.RAIL, navigationLayout(isTelevision = true, screenWidthDp = 320))
    }

    @Test
    fun wideScreenUsesNavigationRail() {
        assertEquals(NavigationLayout.RAIL, navigationLayout(isTelevision = false, screenWidthDp = 600))
        assertEquals(NavigationLayout.RAIL, navigationLayout(isTelevision = false, screenWidthDp = 840))
        assertEquals(NavigationLayout.BOTTOM_BAR, navigationLayout(isTelevision = false, screenWidthDp = 599))
    }

    @Test
    fun playerAutoRotatesOnPhonesAndLocksLandscapeInFullscreen() {
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_FULL_USER,
            playerOrientation(isTelevision = false, fullscreen = false),
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            playerOrientation(isTelevision = false, fullscreen = true),
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
            playerOrientation(isTelevision = true, fullscreen = false),
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
            playerOrientation(isTelevision = true, fullscreen = true),
        )
    }

    @Test
    fun dpadAndMediaKeysMapToPlayerCommands() {
        assertEquals(PlayerKeyCommand.TOGGLE_PLAY, playerKeyCommand(KeyEvent.KEYCODE_DPAD_CENTER))
        assertEquals(PlayerKeyCommand.TOGGLE_PLAY, playerKeyCommand(KeyEvent.KEYCODE_ENTER))
        assertEquals(PlayerKeyCommand.TOGGLE_PLAY, playerKeyCommand(KeyEvent.KEYCODE_BUTTON_A))
        assertEquals(PlayerKeyCommand.TOGGLE_PLAY, playerKeyCommand(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
        assertEquals(PlayerKeyCommand.PLAY, playerKeyCommand(KeyEvent.KEYCODE_MEDIA_PLAY))
        assertEquals(PlayerKeyCommand.PAUSE, playerKeyCommand(KeyEvent.KEYCODE_MEDIA_PAUSE))
        assertEquals(PlayerKeyCommand.SEEK_BACK, playerKeyCommand(KeyEvent.KEYCODE_DPAD_LEFT))
        assertEquals(PlayerKeyCommand.SEEK_BACK, playerKeyCommand(KeyEvent.KEYCODE_MEDIA_REWIND))
        assertEquals(PlayerKeyCommand.SEEK_FORWARD, playerKeyCommand(KeyEvent.KEYCODE_DPAD_RIGHT))
        assertEquals(PlayerKeyCommand.SEEK_FORWARD, playerKeyCommand(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD))
        assertEquals(PlayerKeyCommand.NONE, playerKeyCommand(KeyEvent.KEYCODE_DPAD_UP))
    }

    @Test
    fun playerDpadKeysRequireFocusedPlayerRootButMediaKeysStayGlobal() {
        assertEquals(
            PlayerKeyCommand.NONE,
            playerKeyCommand(KeyEvent.KEYCODE_DPAD_CENTER, playerRootFocused = false),
        )
        assertEquals(
            PlayerKeyCommand.NONE,
            playerKeyCommand(KeyEvent.KEYCODE_DPAD_LEFT, playerRootFocused = false),
        )
        assertEquals(
            PlayerKeyCommand.NONE,
            playerKeyCommand(KeyEvent.KEYCODE_DPAD_RIGHT, playerRootFocused = false),
        )
        assertEquals(
            PlayerKeyCommand.NONE,
            playerKeyCommand(KeyEvent.KEYCODE_BUTTON_A, playerRootFocused = false),
        )
        assertEquals(
            PlayerKeyCommand.TOGGLE_PLAY,
            playerKeyCommand(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, playerRootFocused = false),
        )
        assertEquals(
            PlayerKeyCommand.PLAY,
            playerKeyCommand(KeyEvent.KEYCODE_MEDIA_PLAY, playerRootFocused = false),
        )
        assertEquals(
            PlayerKeyCommand.PAUSE,
            playerKeyCommand(KeyEvent.KEYCODE_MEDIA_PAUSE, playerRootFocused = false),
        )
        assertEquals(
            PlayerKeyCommand.SEEK_BACK,
            playerKeyCommand(KeyEvent.KEYCODE_MEDIA_REWIND, playerRootFocused = false),
        )
        assertEquals(
            PlayerKeyCommand.TOGGLE_PLAY,
            playerKeyCommand(KeyEvent.KEYCODE_DPAD_CENTER, playerRootFocused = true),
        )
    }
}
