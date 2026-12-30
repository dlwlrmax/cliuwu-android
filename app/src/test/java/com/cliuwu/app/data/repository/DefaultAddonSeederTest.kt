package com.cliuwu.app.data.repository

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultAddonSeederTest {

    @Test
    fun installsAllDefaultsOnceAndMarksSeeded() = runBlocking {
        var seeded = false
        val installed = mutableListOf<String>()
        val seeder = DefaultAddonSeeder(
            install = { installed += it },
            isSeeded = { seeded },
            markSeeded = { seeded = true },
        )

        val result = seeder.seed(listOf("https://one.example", "https://two.example"))

        assertTrue(result)
        assertEquals(listOf("https://one.example", "https://two.example"), installed)
        assertTrue(seeded)

        assertFalse(seeder.seed(listOf("https://three.example")))
        assertEquals(2, installed.size)
    }

    @Test
    fun continuesAfterFailureAndRetriesNextLaunch() = runBlocking {
        var seeded = false
        val installed = mutableListOf<String>()
        val processed = mutableSetOf<String>()
        val attempts = mutableMapOf<String, Int>()
        var failTwo = true
        val seeder = DefaultAddonSeeder(
            install = { url ->
                if (url.endsWith("two.example") && failTwo) {
                    throw IllegalStateException("offline")
                }
                installed += url
            },
            isSeeded = { seeded },
            markSeeded = { seeded = true },
            hasExistingAddons = { installed.isNotEmpty() },
            hasPriorSeedState = {
                processed.isNotEmpty() || attempts.isNotEmpty()
            },
            processed = { processed.toSet() },
            markProcessed = { processed += it },
            getAttempts = { attempts[it] ?: 0 },
            setAttempts = { url, count -> attempts[url] = count },
        )

        assertFalse(seeder.seed(listOf("https://one.example", "https://two.example")))
        assertEquals(listOf("https://one.example"), installed)
        assertFalse(seeded)

        failTwo = false
        assertTrue(seeder.seed(listOf("https://one.example", "https://two.example")))
        assertEquals(listOf("https://one.example", "https://two.example"), installed)
        assertTrue(seeded)
    }

    @Test
    fun emptyListMarksSeeded() = runBlocking {
        var seeded = false
        val seeder = DefaultAddonSeeder(
            install = {},
            isSeeded = { seeded },
            markSeeded = { seeded = true },
        )

        assertFalse(seeder.seed(emptyList()))
        assertTrue(seeded)
    }

    @Test
    fun existingAddonsMarkSeededWithoutInstallingDefaults() = runBlocking {
        var seeded = false
        var installs = 0
        val seeder = DefaultAddonSeeder(
            install = { installs++ },
            isSeeded = { seeded },
            markSeeded = { seeded = true },
            hasExistingAddons = { true },
        )

        assertFalse(seeder.seed(listOf("https://one.example")))
        assertEquals(0, installs)
        assertTrue(seeded)
    }

    @Test
    fun cancellationPropagatesAndDoesNotMarkSeeded() = runBlocking {
        var seeded = false
        val seeder = DefaultAddonSeeder(
            install = { throw kotlinx.coroutines.CancellationException("cancelled") },
            isSeeded = { seeded },
            markSeeded = { seeded = true },
        )

        val failure = runCatching { seeder.seed(listOf("https://one.example")) }
            .exceptionOrNull()

        assertTrue(failure is kotlinx.coroutines.CancellationException)
        assertFalse(seeded)
    }

    @Test
    fun processedUrlsAreSkippedAndPermanentFailureBecomesTerminal() = runBlocking {
        var seeded = false
        val processed = mutableSetOf<String>()
        val attempts = mutableMapOf<String, Int>()
        val installs = mutableListOf<String>()
        val failures = mutableListOf<String>()
        val urls = listOf("https://one.example", "https://two.example")
        val seeder = DefaultAddonSeeder(
            install = { url ->
                installs += url
                if (url == "https://two.example") throw IllegalStateException("offline")
            },
            isSeeded = { seeded },
            markSeeded = { seeded = true },
            processed = { processed.toSet() },
            markProcessed = { processed += it },
            getAttempts = { attempts[it] ?: 0 },
            setAttempts = { url, count -> attempts[url] = count },
            onFailure = { url, _ -> failures += url },
            maxAttempts = 2,
        )

        assertFalse(seeder.seed(urls))
        assertEquals(listOf("https://one.example", "https://two.example"), installs)
        assertEquals(1, attempts["https://two.example"])
        assertFalse(seeded)

        assertFalse(seeder.seed(urls))
        assertEquals(
            listOf("https://one.example", "https://two.example", "https://two.example"),
            installs,
        )
        assertEquals(2, attempts["https://two.example"])
        assertEquals(listOf("https://two.example", "https://two.example"), failures)
        assertTrue(processed.containsAll(urls))
        assertTrue(seeded)
    }

    @Test
    fun bookkeepingFailureAfterInstallDoesNotCauseRetryLoop() = runBlocking {
        var seeded = false
        val installed = mutableListOf<String>()
        val failures = mutableListOf<String>()
        val seeder = DefaultAddonSeeder(
            install = { installed += it },
            isSeeded = { seeded },
            markSeeded = { seeded = true },
            markProcessed = { throw IllegalStateException("datastore") },
            onFailure = { url, _ -> failures += url },
        )

        assertTrue(seeder.seed(listOf("https://one.example")))
        assertEquals(listOf("https://one.example"), installed)
        assertEquals(listOf("https://one.example"), failures)
        assertTrue(seeded)
    }
}
