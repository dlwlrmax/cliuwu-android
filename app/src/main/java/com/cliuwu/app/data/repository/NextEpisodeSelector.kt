package com.cliuwu.app.data.repository

import com.cliuwu.app.data.catalog.StreamOption

object NextEpisodeSelector {
    fun select(options: List<StreamOption>, currentBingeGroup: String?): StreamOption? {
        val playable = options.filter { it.isPlayable }
        if (playable.isEmpty()) return null
        val group = currentBingeGroup?.trim()?.takeIf { it.isNotEmpty() }
        if (group != null) {
            playable.firstOrNull { it.stream.behaviorHints.bingeGroup?.trim() == group }
                ?.let { return it }
        }
        return playable.first()
    }
}
