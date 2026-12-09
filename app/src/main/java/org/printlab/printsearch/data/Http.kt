package org.printlab.printsearch.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** HTTP error. The message never contains the URL (it can carry an API key). */
class HttpException(val code: Int) : IOException(
    when (code) {
        401, 403 -> "HTTP $code (check your key or token)"
        429 -> "HTTP 429 (rate limited, try again later)"
        else -> "HTTP $code"
    }
)

/** GraphQL-level error (the request reached the server but the query was refused). */
class ApiException(message: String) : IOException(message)

object Http {
    private const val MAX_BYTES = 5L * 1024 * 1024

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .followSslRedirects(false) // never follow an https -> http downgrade
        .addInterceptor { chain ->
            chain.proceed(chain.request().newBuilder().header("User-Agent", "PrintSearch-Android/0.1").build())
        }
        .build()

    /** Cancellable: cancelling the coroutine cancels the network call. Response size is capped. */
    private suspend fun send(req: Request): String = suspendCancellableCoroutine { cont ->
        val call = client.newCall(req)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { r ->
                    try {
                        if (!r.isSuccessful) throw HttpException(r.code)
                        val bytes = r.peekBody(MAX_BYTES + 1).bytes()
                        if (bytes.size > MAX_BYTES) throw IOException("Response too large")
                        if (cont.isActive) cont.resume(String(bytes, Charsets.UTF_8))
                    } catch (e: Exception) {
                        if (cont.isActive) cont.resumeWithException(e)
                    }
                }
            }
        })
    }

    suspend fun get(url: HttpUrl, headers: Map<String, String> = emptyMap()): String =
        send(Request.Builder().url(url).apply { headers.forEach { (k, v) -> header(k, v) } }.build())

    suspend fun postJson(url: String, json: JSONObject, headers: Map<String, String> = emptyMap()): String =
        send(
            Request.Builder().url(url)
                .apply { headers.forEach { (k, v) -> header(k, v) } }
                .post(json.toString().toRequestBody("application/json".toMediaType()))
                .build()
        )
}

internal fun JSONObject.str(k: String): String? =
    if (has(k) && !isNull(k)) optString(k, "").takeIf { it.isNotBlank() } else null

internal fun JSONObject.int(k: String): Int? = if (has(k) && !isNull(k)) optInt(k) else null

internal fun JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }

internal suspend fun graphql(url: String, query: String, vars: JSONObject, headers: Map<String, String> = emptyMap()): JSONObject {
    val body = JSONObject().put("query", query).put("variables", vars)
    val res = JSONObject(Http.postJson(url, body, headers))
    val errs = res.optJSONArray("errors")
    if (errs != null && errs.length() > 0) {
        throw ApiException("GraphQL: " + (errs.optJSONObject(0)?.optString("message") ?: "error"))
    }
    return res.optJSONObject("data") ?: throw ApiException("GraphQL: empty response")
}

/**
 * Tries each query variant in order (rich first, then safer ones). Only "the query was refused"
 * failures trigger the next variant; network errors, timeouts, auth and rate limits fail at once.
 */
internal suspend fun <T> firstThatWorks(attempts: List<suspend () -> T>): T {
    var last: Exception? = null
    for (a in attempts) {
        try {
            return a()
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            last = e
        } catch (e: JSONException) {
            last = e
        } catch (e: HttpException) {
            if (e.code == 400 || e.code == 404 || e.code == 422) last = e else throw e
        }
    }
    throw last ?: IOException("failed")
}
