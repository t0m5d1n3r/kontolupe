package io.github.t0m5d1n3r.kontolupe.data

import io.github.t0m5d1n3r.kontolupe.core.bank.HttpRequest
import io.github.t0m5d1n3r.kontolupe.core.bank.HttpResponse
import io.github.t0m5d1n3r.kontolupe.core.bank.HttpTransport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** HTTP über OkHttp. Lässt ausschließlich HTTPS-Verbindungen zu api.comdirect.de zu. */
class OkHttpTransport : HttpTransport {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false) // keine stillen Wiederholungen bei TAN-Anfragen
        .build()

    override suspend fun execute(request: HttpRequest): HttpResponse {
        val url = request.url.toHttpUrl()
        require(url.isHttps && url.host == ALLOWED_HOST) { "Nur Verbindungen zu $ALLOWED_HOST erlaubt" }

        val mediaType = request.contentType?.toMediaTypeOrNull()
        val body = when {
            request.body != null -> request.body!!.toRequestBody(mediaType)
            request.method in setOf("POST", "PUT", "PATCH") -> "".toRequestBody(mediaType)
            else -> null
        }
        val builder = Request.Builder().url(url).method(request.method, body)
        request.headers.forEach { (k, v) -> builder.header(k, v) }
        if (body == null && request.contentType != null) builder.header("Content-Type", request.contentType!!)

        return withContext(Dispatchers.IO) {
            val call = client.newCall(builder.build())
            suspendCancellableCoroutine { cont ->
                cont.invokeOnCancellation { call.cancel() }
                call.enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (cont.isActive) cont.resumeWithException(e)
                    }

                    override fun onResponse(call: Call, response: Response) {
                        val result = try {
                            response.use { r ->
                                HttpResponse(
                                    status = r.code,
                                    headers = r.headers.names().associate { it.lowercase() to (r.headers[it] ?: "") },
                                    body = r.body.string(),
                                )
                            }
                        } catch (e: IOException) {
                            if (cont.isActive) cont.resumeWithException(e)
                            return
                        }
                        if (cont.isActive) cont.resume(result)
                    }
                })
            }
        }
    }

    companion object {
        const val ALLOWED_HOST = "api.comdirect.de"
    }
}
