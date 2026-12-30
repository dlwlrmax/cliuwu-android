package com.cliuwu.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.cliuwu.app.data.repository.PlaybackSelection

class PlaybackViewModel : ViewModel() {
    var selection by mutableStateOf<PlaybackSelection?>(null)
}
