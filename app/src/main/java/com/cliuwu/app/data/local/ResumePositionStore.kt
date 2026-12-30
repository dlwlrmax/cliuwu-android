package com.cliuwu.app.data.local

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

interface ResumePositionStore {
    suspend fun load(key: String): Long
    fun saveAsync(key: String, positionMs: Long)
    fun clearAsync(key: String)
}

class PreferenceResumeStore(
    private val loadPosition: suspend (String) -> Long,
    private val savePosition: suspend (String, Long) -> Unit,
    private val clearPosition: suspend (String) -> Unit,
    scope: CoroutineScope,
) : ResumePositionStore {
    constructor(preferences: AppPreferences, scope: CoroutineScope) : this(
        loadPosition = preferences::resumePositionMs,
        savePosition = preferences::setResumePositionMs,
        clearPosition = preferences::clearResumePosition,
        scope = scope,
    )

    private sealed interface Operation {
        data class Load(val key: String, val result: CompletableDeferred<Long>) : Operation
        data class Save(val key: String, val positionMs: Long) : Operation
        data class Clear(val key: String) : Operation
    }

    private val queue = Channel<Operation>(Channel.UNLIMITED)

    init {
        scope.launch {
            for (operation in queue) {
                when (operation) {
                    is Operation.Load -> operation.result.complete(
                        runCatching { loadPosition(operation.key) }.getOrDefault(0L),
                    )
                    is Operation.Save -> runCatching {
                        savePosition(operation.key, operation.positionMs)
                    }
                    is Operation.Clear -> runCatching {
                        clearPosition(operation.key)
                    }
                }
            }
        }
    }

    override suspend fun load(key: String): Long {
        val result = CompletableDeferred<Long>()
        if (!queue.trySend(Operation.Load(key, result)).isSuccess) return 0L
        return result.await()
    }

    override fun saveAsync(key: String, positionMs: Long) {
        queue.trySend(Operation.Save(key, positionMs))
    }

    override fun clearAsync(key: String) {
        queue.trySend(Operation.Clear(key))
    }
}
