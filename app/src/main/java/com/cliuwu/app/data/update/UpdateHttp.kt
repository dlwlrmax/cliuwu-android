package com.cliuwu.app.data.update

import java.io.ByteArrayOutputStream
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

internal const val MAX_RELEASE_JSON_BYTES = 512 * 1024
internal const val MAX_CHECKSUM_BYTES = 4096
private const val MAX_UPDATE_REDIRECTS = 3
private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)

internal data class BoundedHttpResponse(val code: Int, val body: ByteArray)

internal suspend fun executeBoundedGet(
    client: OkHttpClient,
    request: Request,
    redirectValidator: (String) -> String,
    maxBodyBytes: Int,
    tooLargeMessage: String,
): BoundedHttpResponse = withValidatedGet(client, request, redirectValidator) { response ->
    if (!response.isSuccessful) {
        return@withValidatedGet BoundedHttpResponse(response.code, ByteArray(0))
    }
    val body = response.body ?: return@withValidatedGet BoundedHttpResponse(response.code, ByteArray(0))
    if (body.contentLength() > maxBodyBytes) throw UpdateException(tooLargeMessage)
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    body.byteStream().use { input ->
        while (true) {
            coroutineContext.ensureActive()
            val read = input.read(buffer)
            if (read < 0) break
            if (output.size() + read > maxBodyBytes) throw UpdateException(tooLargeMessage)
            output.write(buffer, 0, read)
        }
    }
    BoundedHttpResponse(response.code, output.toByteArray())
}

internal suspend fun <T> withValidatedGet(
    client: OkHttpClient,
    initialRequest: Request,
    redirectValidator: (String) -> String,
    block: suspend (Response) -> T,
): T {
    val noRedirectClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()
    var currentRequest = initialRequest
    var redirectCount = 0
    while (true) {
        val call = noRedirectClient.newCall(currentRequest)
        val response = call.await()
        val completed = AtomicBoolean(false)
        val cancellationWatcher = CoroutineScope(coroutineContext + Dispatchers.Unconfined).launch(
            start = CoroutineStart.UNDISPATCHED,
        ) {
            try {
                awaitCancellation()
            } finally {
                if (!completed.get()) call.cancel()
            }
        }
        try {
            if (response.code in REDIRECT_CODES) {
                val location = response.header("Location")
                    ?: throw UpdateException("Thiếu địa chỉ chuyển hướng cập nhật")
                val resolved = response.request.url.resolve(location)
                    ?: throw UpdateException("Địa chỉ chuyển hướng cập nhật không hợp lệ")
                val nextUrl = redirectValidator(resolved.toString())
                currentRequest = response.request.newBuilder().url(nextUrl).build()
            } else {
                return block(response)
            }
        } finally {
            completed.set(true)
            cancellationWatcher.cancel()
            response.close()
        }
        redirectCount++
        if (redirectCount > MAX_UPDATE_REDIRECTS) {
            throw UpdateException("Quá nhiều chuyển hướng cập nhật")
        }
    }
}

private suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: java.io.IOException) {
            if (continuation.isActive) continuation.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            if (continuation.isActive) {
                continuation.resume(response)
            } else {
                response.close()
            }
        }
    })
}
