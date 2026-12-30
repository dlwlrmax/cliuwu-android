package com.cliuwu.app.data.repository

import kotlinx.coroutines.CancellationException

class DefaultAddonSeeder(
    private val install: suspend (String) -> Unit,
    private val isSeeded: suspend () -> Boolean,
    private val markSeeded: suspend () -> Unit,
    private val hasExistingAddons: suspend () -> Boolean = { false },
    private val hasPriorSeedState: suspend () -> Boolean = { false },
    private val processed: suspend () -> Set<String> = { emptySet() },
    private val markProcessed: suspend (String) -> Unit = {},
    private val getAttempts: suspend (String) -> Int = { 0 },
    private val setAttempts: suspend (String, Int) -> Unit = { _, _ -> },
    private val onFailure: (String, Exception) -> Unit = { _, _ -> },
    private val maxAttempts: Int = 3,
) {
    suspend fun seed(urls: List<String>): Boolean {
        if (isSeeded()) return false
        if (urls.isEmpty()) {
            markSeeded()
            return false
        }
        if (hasExistingAddons() && !hasPriorSeedState()) {
            markSeeded()
            return false
        }
        val handled = processed().toMutableSet()
        var allInstalled = true
        for (url in urls) {
            if (url in handled) continue
            var installed = false
            try {
                install(url)
                installed = true
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Exception) {
                allInstalled = false
                onFailure(url, failure)
                val attempts = getAttempts(url) + 1
                safelyIgnoreFailure { setAttempts(url, attempts) }
                if (attempts >= maxAttempts) {
                    safelyIgnoreFailure { markProcessed(url) }
                    handled += url
                }
                continue
            }
            if (installed) {
                try {
                    markProcessed(url)
                    if (getAttempts(url) > 0) setAttempts(url, 0)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (failure: Exception) {
                    onFailure(url, failure)
                }
                handled += url
            }
        }
        if (urls.all { it in handled }) {
            safelyIgnoreFailure { markSeeded() }
        }
        return allInstalled
    }

    private suspend fun safelyIgnoreFailure(block: suspend () -> Unit) {
        try {
            block()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            // Seeding bookkeeping must not turn a finished install into a retry.
        }
    }
}
