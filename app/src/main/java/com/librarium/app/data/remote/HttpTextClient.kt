package com.librarium.app.data.remote

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal data class HttpResult(
    val code: Int,
    val body: String?,
) {
    val isSuccessful: Boolean get() = code in 200..299
}

/** Small OkHttp JSON helper with cooperative coroutine cancellation. */
internal class HttpTextClient(private val client: OkHttpClient) {

    suspend fun get(url: HttpUrl, userAgent: String, accept: String = "application/json"): HttpResult {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", accept)
            .build()
        val call = client.newCall(request)
        return try {
            call.await().use { response ->
                HttpResult(code = response.code, body = response.body?.string())
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: IOException) {
            throw exception
        }
    }

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
        enqueue(object : Callback {
            override fun onFailure(call: Call, exception: IOException) {
                if (continuation.isActive) continuation.resumeWithException(exception)
            }

            override fun onResponse(call: Call, response: Response) {
                if (continuation.isActive) {
                    continuation.resume(response)
                } else {
                    response.close()
                }
            }
        })
        continuation.invokeOnCancellation { runCatching { cancel() } }
    }
}
