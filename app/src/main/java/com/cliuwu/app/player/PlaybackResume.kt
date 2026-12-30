package com.cliuwu.app.player

object PlaybackResume {
    private const val MIN_SAVE_MS = 5_000L
    private const val START_THRESHOLD_MS = 10_000L
    private const val END_MARGIN_MS = 30_000L

    fun positionKey(videoId: String): String = "resume_ms:$videoId"

    fun startSeconds(positionMs: Long): Double? =
        if (positionMs >= START_THRESHOLD_MS) positionMs / 1000.0 else null

    fun shouldSave(positionMs: Long, durationMs: Long): Boolean {
        if (positionMs < MIN_SAVE_MS) return false
        if (durationMs > 0L && positionMs >= durationMs - END_MARGIN_MS) return false
        return true
    }

    fun shouldClear(positionMs: Long, durationMs: Long): Boolean =
        durationMs > 0L && positionMs >= durationMs - END_MARGIN_MS

    fun isBelowResumeThreshold(positionMs: Long): Boolean = positionMs < MIN_SAVE_MS
}
