package com.cliuwu.app.data.local

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ResumePositionStoreTest {

    @Test
    fun queuedWritesRunInCallOrderAndLoadWaitsForPriorWrites() = runTest {
        val stored = mutableMapOf<String, Long>()
        val writes = mutableListOf<String>()
        val store = PreferenceResumeStore(
            loadPosition = { key -> stored[key] ?: 0L },
            savePosition = { key, position ->
                writes += "save:$position"
                stored[key] = position
            },
            clearPosition = { key ->
                writes += "clear"
                stored.remove(key)
            },
            scope = backgroundScope,
        )

        store.saveAsync("k", 10L)
        store.clearAsync("k")
        store.saveAsync("k", 30L)

        assertEquals(30L, store.load("k"))
        assertEquals(listOf("save:10", "clear", "save:30"), writes)
    }

    @Test
    fun clearAfterPendingSaveLeavesNoResume() = runTest {
        val stored = mutableMapOf("k" to 120L)
        val store = PreferenceResumeStore(
            loadPosition = { key -> stored[key] ?: 0L },
            savePosition = { key, position -> stored[key] = position },
            clearPosition = { key ->
                stored.remove(key)
            },
            scope = backgroundScope,
        )

        store.saveAsync("k", 45L)
        store.clearAsync("k")
        store.saveAsync("k", 60L)
        store.clearAsync("k")

        assertEquals(0L, store.load("k"))
    }
}
