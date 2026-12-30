package com.cliuwu.app.ui

/**
 * Writes library progress on every Nth non-forced savable periodic tick,
 * while forced saves (pause, seek, next, back) flush immediately. Reset per
 * engine load/secondary selection change.
 */
internal class ProgressWriteCoalescer(private val everyTicks: Int = 3) {
    private var ticksSinceWrite = 0

    fun shouldWrite(force: Boolean): Boolean {
        if (force) {
            ticksSinceWrite = 0
            return true
        }
        ticksSinceWrite++
        if (ticksSinceWrite >= everyTicks) {
            ticksSinceWrite = 0
            return true
        }
        return false
    }

    fun reset() {
        ticksSinceWrite = 0
    }
}
