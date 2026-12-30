package com.cliuwu.app.player

import kotlin.math.abs

/**
 * Limits UI-facing time-pos emissions while preserving immediate feedback on seeks.
 */
internal class TimePosGate(
    private val minIntervalMillis: Long = 250L,
    private val jumpSeconds: Double = 1.5,
) {
    private var lastEmittedAt: Long? = null
    private var lastValue = Double.NaN

    fun reset(startSeconds: Double = 0.0) {
        lastEmittedAt = null
        lastValue = startSeconds
    }

    fun shouldEmit(positionSeconds: Double, nowMillis: Long): Boolean {
        if (!positionSeconds.isFinite()) return false
        val value = positionSeconds.coerceAtLeast(0.0)
        val jumped = lastValue.isNaN() || abs(value - lastValue) >= jumpSeconds
        val due = lastEmittedAt?.let { nowMillis - it >= minIntervalMillis } ?: true
        if (!jumped && !due) return false
        lastEmittedAt = nowMillis
        lastValue = value
        return true
    }
}
