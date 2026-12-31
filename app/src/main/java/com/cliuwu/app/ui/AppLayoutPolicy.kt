package com.cliuwu.app.ui

import android.content.pm.ActivityInfo
import android.view.KeyEvent

const val WIDE_LAYOUT_MIN_WIDTH_DP = 600

enum class NavigationLayout {
    BOTTOM_BAR,
    RAIL,
}

fun navigationLayout(isTelevision: Boolean, screenWidthDp: Int): NavigationLayout =
    if (isTelevision || screenWidthDp >= WIDE_LAYOUT_MIN_WIDTH_DP) {
        NavigationLayout.RAIL
    } else {
        NavigationLayout.BOTTOM_BAR
    }

fun playerOrientation(isTelevision: Boolean, fullscreen: Boolean): Int = when {
    isTelevision -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    fullscreen -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    else -> ActivityInfo.SCREEN_ORIENTATION_FULL_USER
}

enum class PlayerKeyCommand {
    TOGGLE_PLAY,
    PLAY,
    PAUSE,
    SEEK_BACK,
    SEEK_FORWARD,
    NONE,
}

fun playerKeyCommand(
    keyCode: Int,
    playerRootFocused: Boolean = true,
): PlayerKeyCommand = when (keyCode) {
    // Media keys are global transport controls even when a child control has focus.
    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> PlayerKeyCommand.TOGGLE_PLAY
    KeyEvent.KEYCODE_MEDIA_PLAY -> PlayerKeyCommand.PLAY
    KeyEvent.KEYCODE_MEDIA_PAUSE -> PlayerKeyCommand.PAUSE
    KeyEvent.KEYCODE_MEDIA_REWIND -> PlayerKeyCommand.SEEK_BACK
    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> PlayerKeyCommand.SEEK_FORWARD
    // D-pad/Enter/gamepad A stay with the focused child unless the player root has focus.
    KeyEvent.KEYCODE_DPAD_CENTER,
    KeyEvent.KEYCODE_ENTER,
    KeyEvent.KEYCODE_NUMPAD_ENTER,
    KeyEvent.KEYCODE_BUTTON_A,
    -> if (playerRootFocused) PlayerKeyCommand.TOGGLE_PLAY else PlayerKeyCommand.NONE
    KeyEvent.KEYCODE_DPAD_LEFT ->
        if (playerRootFocused) PlayerKeyCommand.SEEK_BACK else PlayerKeyCommand.NONE
    KeyEvent.KEYCODE_DPAD_RIGHT ->
        if (playerRootFocused) PlayerKeyCommand.SEEK_FORWARD else PlayerKeyCommand.NONE
    else -> PlayerKeyCommand.NONE
}
